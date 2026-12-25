# =============================================================================
#
#   KETE │ Mutation Tests
#
#   Injects small faults into the compiled classes and checks that the unit
#   tests notice them (pitest). Unit tests only: integration and end-to-end
#   tests are never run. Writes mutation-badge.json (shields.io endpoint format).
#
#   Usage: .\run-mutation-tests.ps1 [-Classes TlsMaterial*[,...]] [-Threads 4] [-Enforce] [-BadgePath mutation-badge.json]
#
# =============================================================================

param(
    [string[]]$Classes = @(),
    [int]$Threads = [Environment]::ProcessorCount,
    [switch]$Enforce,
    [string]$BadgePath = "mutation-badge.json"
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

$start = Get-Date

Write-Host ""
Write-Host ("=" * 80) -ForegroundColor DarkGray
Write-Host "  MUTATION TESTS (unit tests only)" -ForegroundColor Cyan
Write-Host ("=" * 80) -ForegroundColor DarkGray
Write-Host ""

# `pwsh -File` hands "a,b,c" over as one string
$Classes = @($Classes | ForEach-Object { $_ -split "," } | ForEach-Object { $_.Trim() } | Where-Object { $_ })

$arguments = @("-B", "-q", "test-compile", "org.pitest:pitest-maven:mutationCoverage", "-Dthreads=$Threads")

if ($Classes.Count -gt 0) {
    $arguments += "-DtargetClasses=" + (($Classes | ForEach-Object { "io.github.fortunen.kete.*$_" }) -join ",")
}

$report = "target/pit-reports/mutations.xml"

Remove-Item $report -ErrorAction SilentlyContinue

mvn @arguments

if ($LASTEXITCODE -ne 0 -or -not (Test-Path $report)) {
    Write-Host "  ✗ pitest failed" -ForegroundColor Red
    exit 1
}

# result

$mutations = @(([xml](Get-Content -Raw $report)).mutations.mutation)
$detected = @($mutations | Where-Object { $_.detected -eq "true" }).Count
$notCovered = @($mutations | Where-Object { $_.status -eq "NO_COVERAGE" }).Count
$survived = $mutations.Count - $detected - $notCovered
$score = if ($mutations.Count -gt 0) { [math]::Round(($detected / $mutations.Count) * 100, 1) } else { 0 }
$duration = [math]::Round(((Get-Date) - $start).TotalSeconds, 1)

Write-Host "  Injected faults:                    $($mutations.Count)"
Write-Host "  Noticed by the unit tests:          $detected"
Write-Host "  In tested code, but not noticed:    $survived"
Write-Host "  In code no unit test runs:          $notCovered"
Write-Host "  Report:                             target/pit-reports/index.html"
Write-Host ""

if ($env:GITHUB_STEP_SUMMARY) {
    @(
        "### Mutation coverage of the unit tests: $score%"
        ""
        "| Injected faults | Noticed | Not noticed | In code no unit test runs |"
        "|---:|---:|---:|---:|"
        "| $($mutations.Count) | $detected | $survived | $notCovered |"
    ) | Add-Content -Path $env:GITHUB_STEP_SUMMARY -Encoding UTF8
}

# a run for selected classes says nothing about the whole

if ($Classes.Count -gt 0) {
    Write-Host "  ✓ Mutation coverage of the selected classes: $score% (${duration}s)" -ForegroundColor Green
    exit 0
}

$color = if ($score -ge 80) { "brightgreen" } elseif ($score -ge 60) { "green" } elseif ($score -ge 40) { "yellow" } else { "red" }

[ordered]@{ schemaVersion = 1; label = "Mutation Coverage (unit)"; message = "$score%"; color = $color } | ConvertTo-Json | Set-Content -Path $BadgePath -Encoding UTF8

$minimum = [double]([xml](Get-Content -Raw "pom.xml")).project.properties."mutation.minimum"

if ($Enforce -and $score -lt $minimum) {
    Write-Host "  ✗ Mutation coverage $score% is below the minimum of $minimum% (mutation.minimum in pom.xml)" -ForegroundColor Red
    exit 1
}

Write-Host "  ✓ Mutation coverage: $score% (${duration}s) → $BadgePath" -ForegroundColor Green
exit 0
