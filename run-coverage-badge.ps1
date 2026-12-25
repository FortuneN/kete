# =============================================================================
#
#   KETE │ Coverage Badge
#
#   Merges one or more JaCoCo execution files, generates the report under
#   target/site/jacoco and writes coverage-badge.json (shields.io endpoint
#   format) with the overall line coverage.
#
#   Usage: .\run-coverage-badge.ps1 [-ExecFiles target/jacoco.exec[,...]] [-Enforce] [-BadgePath coverage-badge.json]
#
# =============================================================================

param(
    [string[]]$ExecFiles = @("target/jacoco.exec", "target/jacoco-keycloak.exec"),
    [switch]$Enforce,
    [string]$BadgePath = "coverage-badge.json",
    [string]$JacocoVersion = ""
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

# the JaCoCo command-line tool must match the jacoco-maven-plugin that recorded the execution data

if (-not $JacocoVersion) {
    $JacocoVersion = ([xml](Get-Content -Raw (Join-Path $PSScriptRoot "pom.xml"))).project.properties."jacoco.version"
}

# `pwsh -File` hands "a,b,c" over as one string
$ExecFiles = @($ExecFiles | ForEach-Object { $_ -split "," } | ForEach-Object { $_.Trim() } | Where-Object { $_ })

$existing = @($ExecFiles | Where-Object { Test-Path $_ })

$missing = @($ExecFiles | Where-Object { $_ -notin $existing })

foreach ($file in $missing) {
    Write-Host "  ! Not found, so not counted: $file" -ForegroundColor Yellow
}

if ($Enforce -and $missing.Count -gt 0) {
    Write-Host "  ✗ The coverage is incomplete" -ForegroundColor Red
    exit 1
}

if ($existing.Count -eq 0) {
    Write-Host "  ✗ No JaCoCo execution file found ($($ExecFiles -join ', '))" -ForegroundColor Red
    exit 1
}

# JaCoCo command-line tool (merge + report without a POM execution)

$cliDirectory = "target/jacoco-cli"
$cli = Get-ChildItem -Path $cliDirectory -Filter "org.jacoco.cli*.jar" -ErrorAction SilentlyContinue | Select-Object -First 1

if ($null -eq $cli) {
    New-Item -ItemType Directory -Force $cliDirectory | Out-Null
    $copyOutput = mvn -B org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy "-Dartifact=org.jacoco:org.jacoco.cli:${JacocoVersion}:jar:nodeps" "-DoutputDirectory=$cliDirectory" 2>&1
    $cli = Get-ChildItem -Path $cliDirectory -Filter "org.jacoco.cli*.jar" -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($LASTEXITCODE -ne 0 -or $null -eq $cli) {
        $copyOutput | Out-Host
        Write-Host "  ✗ Could not download the JaCoCo CLI" -ForegroundColor Red
        exit 1
    }
}

$cli = $cli.FullName

# the report needs the compiled classes

if (-not (Test-Path "target/classes/io/github/fortunen/kete")) {
    mvn -q compile 2>&1 | Out-Null
    if ($LASTEXITCODE -ne 0) {
        Write-Host "  ✗ mvn compile failed" -ForegroundColor Red
        exit 1
    }
}

# merge

$merged = $existing[0]

if ($existing.Count -gt 1) {
    $merged = "target/jacoco-merged.exec"
    java -jar $cli merge @existing --destfile $merged 2>&1 | Out-Null
    if ($LASTEXITCODE -ne 0) {
        Write-Host "  ✗ JaCoCo merge failed" -ForegroundColor Red
        exit 1
    }
}

# line coverage in percent of a JaCoCo CSV report

function Get-LineCoverage($Path) {
    $csv = Import-Csv $Path
    $covered = ($csv | Measure-Object -Property LINE_COVERED -Sum).Sum
    $total = $covered + ($csv | Measure-Object -Property LINE_MISSED -Sum).Sum
    if ($total -gt 0) { [math]::Round(($covered / $total) * 100, 1) } else { 0 }
}

# what each execution file covers by itself

$rows = foreach ($file in $existing) {
    java -jar $cli report $file --classfiles target/classes --csv target/jacoco-single.csv 2>&1 | Out-Null
    if ($LASTEXITCODE -ne 0) {
        Write-Host "  ✗ JaCoCo report of $file failed" -ForegroundColor Red
        exit 1
    }
    [pscustomobject]@{ File = $file; Coverage = Get-LineCoverage "target/jacoco-single.csv" }
}

# report

New-Item -ItemType Directory -Force "target/site/jacoco" | Out-Null

java -jar $cli report $merged --classfiles target/classes --sourcefiles src/main/java --csv target/site/jacoco/jacoco.csv --html target/site/jacoco --xml target/site/jacoco/jacoco.xml 2>&1 | Out-Null

if ($LASTEXITCODE -ne 0) {
    Write-Host "  ✗ JaCoCo report failed" -ForegroundColor Red
    exit 1
}

# badge

$coveragePercent = Get-LineCoverage "target/site/jacoco/jacoco.csv"
$color = if ($coveragePercent -ge 80) { "brightgreen" } elseif ($coveragePercent -ge 60) { "green" } elseif ($coveragePercent -ge 40) { "yellow" } else { "red" }
$badgeJson = @{ schemaVersion = 1; label = "Coverage"; message = "$coveragePercent%"; color = $color } | ConvertTo-Json

Set-Content -Path $BadgePath -Value $badgeJson -Encoding UTF8

$rows | ForEach-Object { Write-Host "    $($_.Coverage)%  $($_.File)" }

if ($env:GITHUB_STEP_SUMMARY) {
    @(
        "### Line coverage of all tests together: $coveragePercent%"
        ""
        "| Measured in | Line coverage by itself |"
        "|---|---:|"
        $rows | ForEach-Object { "| ``$($_.File)`` | $($_.Coverage)% |" }
    ) | Add-Content -Path $env:GITHUB_STEP_SUMMARY -Encoding UTF8
}

$minimum = [double]([xml](Get-Content -Raw (Join-Path $PSScriptRoot "pom.xml"))).project.properties."coverage.minimum"

if ($Enforce -and $coveragePercent -lt $minimum) {
    Write-Host "  ✗ Coverage $coveragePercent% is below the minimum of $minimum% (coverage.minimum in pom.xml)" -ForegroundColor Red
    exit 1
}

Write-Host "  ✓ Coverage: $coveragePercent% from $($existing.Count) execution file(s) → $BadgePath" -ForegroundColor Green
exit 0
