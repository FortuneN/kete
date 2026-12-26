#!/usr/bin/env pwsh
# Stress Test Monitor Script for KETE
# Monitors event generation rate and Redis connection pool statistics

param(
    [int]$StartupWaitSeconds = 45,
    [int]$CheckIntervalSeconds = 60
)

# Keycloak answers with a content type that PowerShell hands over as bytes

function Get-Metrics {
    try {
        $content = (Invoke-WebRequest -Uri http://localhost:9000/metrics -UseBasicParsing -TimeoutSec 5).Content
        if ($content -is [byte[]]) { [System.Text.Encoding]::UTF8.GetString($content) } else { $content }
    } catch {
        ""
    }
}

# small numbers come as 1.02E-4

function Get-MetricValue([string]$Metrics, [string]$Name) {
    if ($Metrics -match "(?m)^$Name(\{[^}]*\})?\s+([\d.]+(E[+-]?\d+)?)") { $Matches[2] } else { "?" }
}

Write-Host "=== KETE Stress Test Monitor ===" -ForegroundColor Cyan
Write-Host "Waiting ${StartupWaitSeconds}s for Keycloak startup...`n" -ForegroundColor Yellow

Start-Sleep -Seconds $StartupWaitSeconds

# Verify route is active (retry - metrics appear once routes initialize)
$route = "N/A"
for ($i = 0; $i -lt 24; $i++) {
    $value = Get-MetricValue (Get-Metrics) "kete_routes_active"
    $route = if ($value -eq "?") { "N/A" } else { $value }
    if ($route -eq "1.0") { break }
    Start-Sleep -Seconds 5
}

Write-Host "Route active: $route" -ForegroundColor $(if ($route -eq "1.0") { "Green" } else { "Red" })
Write-Host ""

if ($route -ne "1.0") {
    Write-Host "WARNING: Route is not active. Check Keycloak logs." -ForegroundColor Red
    Write-Host ""
}

# Monitoring loop
$global:eventCount = 0
$global:lastCount = 0

# Start Redis subscriber in background to count messages
$subscriberJob = Start-Job -ScriptBlock {
    param($CheckInterval)
    $count = 0
    $lineNum = 0
    docker exec stress-test-redis-1 redis-cli SUBSCRIBE keycloak-events-stress 2>$null | ForEach-Object {
        $lineNum++
        # Redis SUBSCRIBE output: line 1=type, line 2=channel, line 3=message (repeats)
        # Every 3rd line is the actual message
        if ($lineNum % 3 -eq 0) {
            $count++
            if ($count % 100 -eq 0) {
                Write-Output $count
            }
        }
    }
} -ArgumentList $CheckIntervalSeconds

while ($true) {
    $start = $global:lastCount
    Start-Sleep -Seconds $CheckIntervalSeconds

    # Get count from background job
    $jobOutput = Receive-Job -Job $subscriberJob -Keep | Select-Object -Last 1
    if ($jobOutput) {
        $global:eventCount = [int]$jobOutput
    }
    $end = $global:eventCount
    $global:lastCount = $end

    $ratePerSec = [math]::Round(($end - $start) / $CheckIntervalSeconds, 0)

    $metrics = Get-Metrics
    $active = Get-MetricValue $metrics "kete_pool_active"
    $idle = Get-MetricValue $metrics "kete_pool_idle"
    $total = Get-MetricValue $metrics "kete_pool_total"
    $forwardTimeMax = Get-MetricValue $metrics "kete_forward_duration_seconds_max"

    if ($forwardTimeMax -ne "?") {
        $forwardTimeMax = [math]::Round([double]$forwardTimeMax * 1000, 2)
    }

    $timestamp = Get-Date -Format "HH:mm:ss"
    $color = if ($ratePerSec -lt 1000) { "Red" } elseif ($ratePerSec -lt 2000) { "Yellow" } else { "Green" }

    Write-Host ("[{0}] Events: {1:N0} | Rate: {2:N0}/sec | Pool: {3} active, {4} idle, {5} total | Forward: {6}ms" -f $timestamp, $end, $ratePerSec, $active, $idle, $total, $forwardTimeMax) -ForegroundColor $color
}

