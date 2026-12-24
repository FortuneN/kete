# =============================================================================
#
#   KETE │ Shaded JAR Check
#
#   Verifies that the shaded target/kete.jar only ships classes under the
#   relocation roots (kete/ and io/github/fortunen/), so that nothing in it
#   can collide with Keycloak's own classpath. The snappy and zstd libraries are
#   the exception: their native code only works under the original class names.
#   It also verifies that the jar carries an index
#   of KETE's own classes, without which Keycloak scans every bundled class.
#   On Linux and macOS it also verifies that other users can read the jar.
#
#   Usage: .\run-jar-check.ps1 [-JarPath target/kete.jar]
#
# =============================================================================

param([string]$JarPath = "target/kete.jar")

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

if (-not (Test-Path $JarPath)) {
    Write-Host "  ✗ $JarPath not found (run 'mvn package -DskipTests' first)" -ForegroundColor Red
    exit 1
}

Add-Type -AssemblyName System.IO.Compression.FileSystem

$nativeRoots = @("com/github/luben/zstd/", "org/xerial/snappy/")
$allowedRoots = @("kete/", "io/github/fortunen/") + $nativeRoots
$foundNativeRoots = @{}
$offenders = @{}
$classCount = 0
$classIndex = $null

$archive = [System.IO.Compression.ZipFile]::OpenRead((Resolve-Path $JarPath).Path)

try {
    foreach ($entry in $archive.Entries) {
        $name = $entry.FullName
        if ($name -eq "META-INF/jandex.idx") {
            $buffer = [System.IO.MemoryStream]::new()
            $stream = $entry.Open()
            try { $stream.CopyTo($buffer) } finally { $stream.Dispose() }
            $classIndex = $buffer.ToArray()
        }
        if (-not $name.EndsWith(".class")) { continue }
        $classCount++
        $allowed = $false
        foreach ($root in $allowedRoots) {
            if ($name.StartsWith($root)) { $allowed = $true; $foundNativeRoots[$root] = $true; break }
        }
        if ($allowed) { continue }
        $segments = $name.Split("/")
        $rootKey = if ($segments.Count -gt 2) { "$($segments[0])/$($segments[1])" } else { $segments[0] }
        if ($offenders.ContainsKey($rootKey)) { $offenders[$rootKey]++ } else { $offenders[$rootKey] = 1 }
    }
} finally {
    $archive.Dispose()
}

if (-not $IsWindows -and -not ((Get-Item $JarPath).UnixFileMode -band [System.IO.UnixFileMode]::OtherRead)) {
    Write-Host "  ✗ $JarPath is not readable by other users, and Keycloak runs as another user" -ForegroundColor Red
    Write-Host "  See the maven-antrun-plugin in pom.xml" -ForegroundColor DarkGray
    exit 1
}

# Bytes 0-3 are the Jandex marker, byte 4 is the format version; Keycloak 25.0 reads up to version 11
$indexProblem = $null

if ($null -eq $classIndex) {
    $indexProblem = "META-INF/jandex.idx is missing"
} elseif ($classIndex.Length -lt 5 -or [System.Convert]::ToHexString($classIndex, 0, 4) -ne "BABE1F15" -or $classIndex[4] -ne 11) {
    $indexProblem = "META-INF/jandex.idx is not a class index in format version 11"
} elseif (-not [System.Text.Encoding]::Latin1.GetString($classIndex).Contains("fortunen")) {
    $indexProblem = "META-INF/jandex.idx does not cover KETE's own classes"
}

if ($indexProblem) {
    Write-Host "  ✗ $indexProblem" -ForegroundColor Red
    Write-Host "  See the jandex-maven-plugin and the maven-shade-plugin filters in pom.xml" -ForegroundColor DarkGray
    exit 1
}

foreach ($root in $nativeRoots) {
    if (-not $foundNativeRoots.ContainsKey($root)) {
        Write-Host "  ✗ No classes under $root (Kafka's snappy and zstd compression need them there)" -ForegroundColor Red
        Write-Host "  See the Kafka compression libraries in the maven-shade-plugin configuration in pom.xml" -ForegroundColor DarkGray
        exit 1
    }
}

if ($offenders.Count -eq 0) {
    Write-Host "  ✓ $classCount classes, all under $($allowedRoots -join ', ')" -ForegroundColor Green
    exit 0
}

Write-Host "  ✗ Classes outside the relocation roots:" -ForegroundColor Red

foreach ($key in ($offenders.Keys | Sort-Object)) {
    Write-Host ("      {0,6}  {1}" -f $offenders[$key], $key) -ForegroundColor Red
}

Write-Host "  Add a <relocation> for each package to the maven-shade-plugin configuration in pom.xml" -ForegroundColor DarkGray
exit 1
