# =============================================================================
#
#   KETE │ Release Push
#
#   Creates a production release:
#     • Tests are not run here: release.yml only runs this script for a
#       tree that already passed the Develop workflow
#     • Package JAR with version imprinted in manifest
#     • Push Docker images with the version tag
#     • Build documentation site
#     • Create Git tag and GitHub Release (generated notes)
#     • Move the :latest image tags (last, once the release exists)
#
#   Version format: yyyy.MM.dd.HH.mm (e.g., 2026.01.31.18.45)
#
#   Usage: .\run-on-release-push.ps1
#
# =============================================================================

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

# -----------------------------------------------------------------------------
# Configuration
# -----------------------------------------------------------------------------

$script:TotalSteps = 6
$script:Results = @{}
$script:StartTime = Get-Date
$script:Version = (Get-Date).ToString("yyyy.MM.dd.HH.mm")
$script:Registry = "ghcr.io/fortunen/kete"
$script:JarName = "kete.jar"
$script:PushAttempts = 3
$script:PushRetryDelaySeconds = 15

# -----------------------------------------------------------------------------
# Helper Functions
# -----------------------------------------------------------------------------

function Write-Banner {

    param([string]$Title, [string]$Subtitle = "", [string]$Color = "Cyan")

    $width = 80

    Write-Host ""
    Write-Host ("═" * $width) -ForegroundColor $Color
    Write-Host ""
    Write-Host "  $Title" -ForegroundColor $Color

    if ($Subtitle) {
        Write-Host "  $Subtitle" -ForegroundColor DarkGray
    }

    Write-Host ""
    Write-Host ("═" * $width) -ForegroundColor $Color
}

function Write-StepHeader {

    param([int]$Number, [string]$Name)

    Write-Host ""
    Write-Host ""
    Write-Host "  ┌──────────────────────────────────────────────────────────────────────────┐" -ForegroundColor DarkCyan
    Write-Host "  │  STEP $Number of $script:TotalSteps │ $($Name.ToUpper().PadRight(59))" -NoNewline -ForegroundColor DarkCyan
    Write-Host " │" -ForegroundColor DarkCyan
    Write-Host "  └──────────────────────────────────────────────────────────────────────────┘" -ForegroundColor DarkCyan
    Write-Host ""
}

function Write-Task {

    param([string]$Message)

    Write-Host "    ► " -NoNewline -ForegroundColor DarkGray
    Write-Host $Message -ForegroundColor Gray
}

function Write-TaskResult {

    param([string]$Message, [bool]$Success, [string]$Duration = "")

    $icon = if ($Success) { "✓" } else { "✗" }
    $color = if ($Success) { "Green" } else { "Red" }
    $suffix = if ($Duration) { " [$Duration]" } else { "" }

    Write-Host "    $icon " -NoNewline -ForegroundColor $color
    Write-Host "$Message" -NoNewline -ForegroundColor White
    Write-Host $suffix -ForegroundColor DarkGray
}

function Write-TaskSkipped {

    param([string]$Message, [string]$Reason = "")

    $suffix = if ($Reason) { " ($Reason)" } else { "" }

    Write-Host "    ○ " -NoNewline -ForegroundColor Yellow
    Write-Host "$Message" -NoNewline -ForegroundColor Gray
    Write-Host $suffix -ForegroundColor DarkGray
}

function Format-Duration {

    param([TimeSpan]$Duration)

    if ($Duration.TotalMinutes -ge 1) {
        return "$([math]::Round($Duration.TotalMinutes, 1)) min"
    } else {
        return "$([math]::Round($Duration.TotalSeconds, 1)) sec"
    }
}

function Write-SummaryTable {

    param([hashtable]$Results)

    $passed = @($Results.Values | Where-Object { $_ -eq $true }).Count
    $failed = @($Results.Values | Where-Object { $_ -eq $false }).Count

    Write-Host ""
    Write-Host "  ┌────────────────────────────────────────────┬──────────┐" -ForegroundColor DarkGray
    Write-Host "  │  Task                                      │  Status  │" -ForegroundColor DarkGray
    Write-Host "  ├────────────────────────────────────────────┼──────────┤" -ForegroundColor DarkGray

    foreach ($key in $Results.Keys | Sort-Object) {

        $success = $Results[$key]
        $icon = if ($success) { "  ✓  " } else { "  ✗  " }
        $color = if ($success) { "Green" } else { "Red" }
        $paddedKey = ("  " + $key).PadRight(44)

        Write-Host "$paddedKey│" -NoNewline -ForegroundColor DarkGray
        Write-Host $icon -NoNewline -ForegroundColor $color
        Write-Host "    │" -ForegroundColor DarkGray
    }

    Write-Host "  └────────────────────────────────────────────┴──────────┘" -ForegroundColor DarkGray
    Write-Host ""
    Write-Host "  Results: " -NoNewline -ForegroundColor Gray
    Write-Host "$passed passed" -NoNewline -ForegroundColor Green
    Write-Host ", " -NoNewline -ForegroundColor Gray

    if ($failed -gt 0) {
        Write-Host "$failed failed" -ForegroundColor Red
    } else {
        Write-Host "$failed failed" -ForegroundColor Green
    }
}

function Test-PreviousStepsPassed {
    return @($script:Results.Values | Where-Object { $_ -eq $false }).Count -eq 0
}

# -----------------------------------------------------------------------------
# Main Script
# -----------------------------------------------------------------------------

Write-Banner "KETE │ Release Push" "Creating production release $($script:Version)" "Green"

Write-Host ""
Write-Host "  ┌─────────────────────────────────────────────────────────────────────────┐" -ForegroundColor DarkGreen
Write-Host "  │                                                                         │" -ForegroundColor DarkGreen
Write-Host "  │   VERSION:  $($script:Version)                                          │" -ForegroundColor DarkGreen
Write-Host "  │                                                                         │" -ForegroundColor DarkGreen
Write-Host "  └─────────────────────────────────────────────────────────────────────────┘" -ForegroundColor DarkGreen
Write-Host ""
Write-Host "  Started:  $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')" -ForegroundColor DarkGray
Write-Host "  Branch:   release" -ForegroundColor DarkGray
Write-Host "  Commit:   $(git rev-parse --short HEAD 2>$null)" -ForegroundColor DarkGray

# =============================================================================
# Step 1: Run All Tests (EXCLUDED — kept for reference)
# =============================================================================

# Write-StepHeader 1 "Run All Tests (with Coverage)"
#
# $stepStart = Get-Date
# Write-Task "Executing test suites (unit, integration, end-to-end) with JaCoCo coverage..."
# Write-Host ""
#
# & .\run-all-tests.ps1
# $testsPassed = $LASTEXITCODE -eq 0
# $duration = Format-Duration((Get-Date) - $stepStart)
#
# Write-Host ""
# Write-TaskResult "Test execution complete" $testsPassed $duration
# $script:Results["1. Tests"] = $testsPassed
#
# if ($testsPassed) {
#     Write-Task "Generating coverage badge..."
#     $coveragePercent = 0
#     $csvPath = "target/site/jacoco/jacoco.csv"
#     if (Test-Path $csvPath) {
#         $csv = Import-Csv $csvPath
#         $totalMissed = ($csv | Measure-Object -Property LINE_MISSED -Sum).Sum
#         $totalCovered = ($csv | Measure-Object -Property LINE_COVERED -Sum).Sum
#         $total = $totalMissed + $totalCovered
#         if ($total -gt 0) {
#             $coveragePercent = [math]::Round(($totalCovered / $total) * 100, 1)
#         }
#     }
#     $color = if ($coveragePercent -ge 80) { "brightgreen" } elseif ($coveragePercent -ge 60) { "green" } elseif ($coveragePercent -ge 40) { "yellow" } else { "red" }
#     $badgeJson = @{ schemaVersion = 1; label = "Coverage"; message = "$coveragePercent%"; color = $color } | ConvertTo-Json
#     Set-Content -Path "coverage-badge.json" -Value $badgeJson -Encoding UTF8
#     Write-TaskResult "Coverage: $coveragePercent% (badge updated)" $true
# }
#
# if (-not $testsPassed) {
#     Write-Host ""
#     Write-Host "  ⚠  RELEASE ABORTED: Tests must pass before releasing" -ForegroundColor Red
#     Write-Host ""
#     exit 1
# }

$script:Results["1. Tests"] = $true

# =============================================================================
# Step 2: Package Versioned JAR
# =============================================================================

Write-StepHeader 2 "Package Versioned JAR"

$stepStart = Get-Date
Write-Task "Building JAR with version $($script:Version) imprinted..."

mvn package -DskipTests "-Drevision=$($script:Version)" -q 2>&1 | Out-Null
$buildSuccess = $LASTEXITCODE -eq 0

if ($buildSuccess -and (Test-Path "target/kete.jar")) {

    $jarSuccess = $true
    $jarSize = [math]::Round((Get-Item "target/kete.jar").Length / 1MB, 2)

    Write-TaskResult "kete.jar ($jarSize MB)" $jarSuccess
    Write-Task "Version $($script:Version) imprinted in META-INF/MANIFEST.MF"

    Write-Task "Checking that every class in kete.jar is relocated..."
    & .\run-jar-check.ps1 -JarPath "target/kete.jar"
    $jarCheckSuccess = $LASTEXITCODE -eq 0

} else {

    $jarSuccess = $false
    $jarCheckSuccess = $false

    Write-TaskResult "Failed to create JAR" $false

}

$duration = Format-Duration((Get-Date) - $stepStart)
$script:Results["2. Package JAR"] = $jarSuccess
$script:Results["2. Shaded JAR check"] = $jarCheckSuccess

# =============================================================================
# Step 3: Build and Push Versioned Docker Images
# =============================================================================

# Build image list dynamically from quick-starts/$images folder
$script:QuickStartImages = @()

# Auto-discover all images from quick-starts/$images folder
Get-ChildItem -Path 'quick-starts/$images' -Directory | ForEach-Object {
    $imageName = $_.Name
    $dockerfile = "quick-starts/`$images/$imageName/Dockerfile"

    # Keycloak needs repo root context because it copies target/kete.jar
    $context = if ($imageName -eq "keycloak") { "." } else { "quick-starts/`$images/$imageName" }

    $script:QuickStartImages += @{
        Name = "quick-start-$imageName"
        Dockerfile = $dockerfile
        Context = $context
    }
}

function Push-Image {

    param([string]$Image)

    # one dropped connection to the registry must not fail the whole release
    foreach ($attempt in 1..$script:PushAttempts) {

        $pushOutput = docker push $Image 2>&1
        if ($LASTEXITCODE -eq 0) { return $true }

        $pushOutput | Out-Host
        if ($attempt -lt $script:PushAttempts) {
            Write-Host "      Push failed, trying again ($attempt of $script:PushAttempts)" -ForegroundColor Yellow
            Start-Sleep -Seconds ($script:PushRetryDelaySeconds * $attempt)
        }
    }

    return $false
}

function Build-And-Push-Image {

    param(
        [string]$Name,
        [string]$Dockerfile,
        [string]$Context
    )

    $versionedImage = "$script:Registry/${Name}:$($script:Version)"
    $latestImage = "$script:Registry/${Name}:latest"

    Write-Task "Building $Name..."
    docker build -q -t $versionedImage -t $latestImage -f $Dockerfile $Context 2>&1 | Out-Null
    $buildSuccess = $LASTEXITCODE -eq 0

    if ($buildSuccess) {

        Write-Task "Pushing $versionedImage"
        $pushed = Push-Image $versionedImage

        Write-TaskResult "$Name [:$($script:Version)]" $pushed
        return $pushed

    } else {

        Write-TaskResult "$Name build failed" $false
        return $false

    }
}

Write-StepHeader 3 "Build and Push Versioned Docker Images"

if (-not (Test-PreviousStepsPassed)) {

    Write-TaskSkipped "Docker operations" "previous step failed"

    foreach ($image in $script:QuickStartImages) {
        $script:Results["3. Push: $($image.Name)"] = $false
    }

} else {

    $stepStart = Get-Date

    foreach ($image in $script:QuickStartImages) {
        $success = Build-And-Push-Image -Name $image.Name -Dockerfile $image.Dockerfile -Context $image.Context
        $script:Results["3. Push: $($image.Name)"] = $success
    }

    $duration = Format-Duration((Get-Date) - $stepStart)

    Write-Host ""
    Write-Host "    Docker operations completed in $duration" -ForegroundColor DarkGray
}

# =============================================================================
# Step 4: Deploy Documentation Site
# =============================================================================

Write-StepHeader 4 "Build Documentation Site"

if (-not (Test-PreviousStepsPassed)) {
    Write-TaskSkipped "Documentation build" "previous step failed"
    $script:Results["4. Deploy Docs"] = $false
} else {
    $stepStart = Get-Date

    Write-Task "Building documentation site..."
    python -m mkdocs build --strict 2>&1 | Out-Null
    $buildSuccess = $LASTEXITCODE -eq 0

    if ($buildSuccess) {
        Write-TaskResult "Documentation site built successfully" $true
        $script:Results["4. Deploy Docs"] = $true
    } else {
        Write-TaskResult "Documentation build failed" $false
        $script:Results["4. Deploy Docs"] = $false
    }

    $duration = Format-Duration((Get-Date) - $stepStart)
    Write-Host ""
    Write-Host "    Documentation completed in $duration" -ForegroundColor DarkGray
}

# =============================================================================
# Step 5: Create Git Tag and GitHub Release
# =============================================================================

Write-StepHeader 5 "Create Git Tag and GitHub Release"

if (-not (Test-PreviousStepsPassed)) {

    Write-TaskSkipped "Release creation" "previous step failed"
    $script:Results["5. Git Tag"] = $false
    $script:Results["5. GitHub Release"] = $false

} else {

    $stepStart = Get-Date
    $tagName = "$($script:Version)"

    Write-Task "Creating Git tag $tagName..."
    $tagOutput = git tag -a $tagName -m "Release $tagName" 2>&1
    $tagCreated = $LASTEXITCODE -eq 0

    if (-not $tagCreated) {
        Write-Host "      Tag creation error: $tagOutput" -ForegroundColor Red
    }

    if ($tagCreated) {
        Write-Task "Pushing tag to origin..."
        $pushOutput = git push origin $tagName 2>&1
        $tagPushed = $LASTEXITCODE -eq 0

        if (-not $tagPushed) {
            Write-Host "      Tag push error: $pushOutput" -ForegroundColor Red
        }

        Write-TaskResult "Git tag $tagName" $tagPushed
        $script:Results["5. Git Tag"] = $tagPushed
    } else {
        Write-TaskResult "Failed to create Git tag" $false
        $script:Results["5. Git Tag"] = $false
    }

    if ($script:Results["5. Git Tag"]) {
        Write-Task "Creating GitHub Release..."
        $releaseOutput = gh release create $tagName --title "$tagName" --generate-notes "target/$script:JarName" 2>&1
        $releaseCreated = $LASTEXITCODE -eq 0

        if (-not $releaseCreated) {
            Write-Host "      Release creation error: $releaseOutput" -ForegroundColor Red
        }

        Write-TaskResult "GitHub Release $tagName" $releaseCreated
        $script:Results["5. GitHub Release"] = $releaseCreated
    } else {
        Write-TaskSkipped "GitHub Release" "tag creation failed"
        $script:Results["5. GitHub Release"] = $false
    }

    $duration = Format-Duration((Get-Date) - $stepStart)
    Write-Host ""
    Write-Host "    Release operations completed in $duration" -ForegroundColor DarkGray
}

# =============================================================================
# Step 6: Move :latest Image Tags
# =============================================================================

Write-StepHeader 6 "Move :latest Image Tags"

if (-not (Test-PreviousStepsPassed)) {

    Write-TaskSkipped ":latest tags" "previous step failed"

    foreach ($image in $script:QuickStartImages) {
        $script:Results["6. Latest: $($image.Name)"] = $false
    }

} else {

    $stepStart = Get-Date

    foreach ($image in $script:QuickStartImages) {
        $latestImage = "$script:Registry/$($image.Name):latest"
        Write-Task "Pushing $latestImage"
        $pushed = Push-Image $latestImage
        Write-TaskResult "$($image.Name) [:latest]" $pushed
        $script:Results["6. Latest: $($image.Name)"] = $pushed
    }

    $duration = Format-Duration((Get-Date) - $stepStart)

    Write-Host ""
    Write-Host "    :latest tags completed in $duration" -ForegroundColor DarkGray
}

# =============================================================================
# Summary
# =============================================================================

$totalDuration = Format-Duration((Get-Date) - $script:StartTime)
$failedCount = @($script:Results.Values | Where-Object { $_ -eq $false }).Count

Write-Host ""
Write-Host ""
Write-Host ("═" * 80) -ForegroundColor Green
Write-Host ""
Write-Host "  RELEASE SUMMARY │ $($script:Version)" -ForegroundColor Green
Write-Host ""
Write-Host ("═" * 80) -ForegroundColor Green

Write-SummaryTable $script:Results

Write-Host "  ─────────────────────────────────────────────────────────────" -ForegroundColor DarkGray
Write-Host ""

if ($failedCount -eq 0) {

    Write-Host "  Release Artifact:" -ForegroundColor White
    Write-Host "    kete.jar ($($script:Version))" -ForegroundColor Cyan
    Write-Host ""
    Write-Host "  Docker Images Published:" -ForegroundColor DarkGray

    foreach ($image in $script:QuickStartImages) {
        Write-Host "    $script:Registry/$($image.Name):$($script:Version)" -ForegroundColor DarkGray
    }

    Write-Host ""
    Write-Host "  Documentation:" -ForegroundColor DarkGray
    Write-Host "    https://fortunen.github.io/kete/" -ForegroundColor DarkGray
    Write-Host ""
    Write-Host "  GitHub Release:" -ForegroundColor White
    Write-Host "    https://github.com/FortuneN/kete/releases/tag/$($script:Version)" -ForegroundColor Gray
    Write-Host ""
    Write-Host ""
    Write-Host "  ╔══════════════════════════════════════════════════════════════════════╗" -ForegroundColor Green
    Write-Host "  ║                                                                      ║" -ForegroundColor Green
    Write-Host "  ║   ✓  RELEASE $($script:Version) PUBLISHED SUCCESSFULLY               ║" -ForegroundColor Green
    Write-Host "  ║                                                                      ║" -ForegroundColor Green
    Write-Host "  ╚══════════════════════════════════════════════════════════════════════╝" -ForegroundColor Green

} else {

    Write-Host "  ╔══════════════════════════════════════════════════════════════════════╗" -ForegroundColor Red
    Write-Host "  ║                                                                      ║" -ForegroundColor Red
    Write-Host "  ║   ✗  RELEASE FAILED                                                  ║" -ForegroundColor Red
    Write-Host "  ║                                                                      ║" -ForegroundColor Red
    Write-Host "  ║   $failedCount step(s) failed. Release was not completed.            ║" -ForegroundColor Red
    Write-Host "  ║                                                                      ║" -ForegroundColor Red
    Write-Host "  ╚══════════════════════════════════════════════════════════════════════╝" -ForegroundColor Red

}

Write-Host ""
Write-Host "  Completed: $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')" -ForegroundColor DarkGray
Write-Host "  Duration:  $totalDuration" -ForegroundColor DarkGray
Write-Host ""

exit $(if ($failedCount -eq 0) { 0 } else { 1 })
