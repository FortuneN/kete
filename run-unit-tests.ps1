# =============================================================================
#
#   KETE │ Unit Tests
#
#   Usage: .\run-unit-tests.ps1 [-Locale tr-TR]
#
#   -Locale runs the tests as on a computer with that language. In Turkish "i" and
#   "I" are different letters, which breaks code that changes case carelessly.
#
# =============================================================================

param(
    [ValidatePattern('^([a-z]{2,3}-[A-Z]{2})?$')]
    [string]$Locale = ""
)

Set-Location $PSScriptRoot

$start = Get-Date
$title = $Locale ? "UNIT TESTS ($Locale)" : "UNIT TESTS"

Write-Host ""
Write-Host ("=" * 80) -ForegroundColor DarkGray
Write-Host "  $title" -ForegroundColor Cyan
Write-Host ("=" * 80) -ForegroundColor DarkGray
Write-Host ""

$arguments = @("clean", "test", "-Dtest=io.github.fortunen.kete.unittests.**", "-Dsurefire.skipAfterFailureCount=1", "-q")

if ($Locale) {
    $language, $country = $Locale -split "-"
    $arguments += "-Dtest.jvm.arguments=-Duser.language=$language -Duser.country=$country"
}

mvn @arguments
$exitCode = $LASTEXITCODE

# a language that never reached the tests would make every test pass and prove nothing

if ($exitCode -eq 0 -and $Locale) {

    $report = Get-ChildItem target/surefire-reports/TEST-*.xml | Select-Object -First 1
    $used = ([xml](Get-Content -Raw $report)).testsuite.properties.property | Where-Object { $_.name -eq "user.language" } | Select-Object -ExpandProperty value

    if ($used -ne $language) {
        Write-Host "  ✗ the tests ran with the language '$used', not '$language'" -ForegroundColor Red
        $exitCode = 1
    }
}

$duration = (Get-Date) - $start

Write-Host ""
Write-Host ("=" * 80) -ForegroundColor DarkGray

if ($exitCode -eq 0) {
    Write-Host "  ✓ Unit tests passed! ($([math]::Round($duration.TotalSeconds, 1))s)" -ForegroundColor Green
} else {
    Write-Host "  ✗ Unit tests failed! ($([math]::Round($duration.TotalSeconds, 1))s)" -ForegroundColor Red
}

Write-Host ("=" * 80) -ForegroundColor DarkGray
Write-Host ""

exit $exitCode
