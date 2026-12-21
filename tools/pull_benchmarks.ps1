<#
.SYNOPSIS
  Builds and runs the on-device benchmark and pulls its result files over adb into docs/benchmark-results/.
.PARAMETER Run
  Install the benchmark test APK, run it, then pull. Without -Run only existing result files are pulled.
.PARAMETER Serial
  adb serial of the device. Required when more than one device is attached.
#>
[CmdletBinding()]
param([switch]$Run, [string]$Serial)

$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path -Parent $PSScriptRoot
Set-Location $repoRoot
$sdk = $env:ANDROID_HOME
if (-not $sdk) { $sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$adb = Join-Path $sdk 'platform-tools\adb.exe'
if (-not (Test-Path $adb)) { Write-Host 'adb not found; run tools\env_check.ps1' -ForegroundColor Red; exit 1 }
if ($env:OS -eq 'Windows_NT' -and -not $env:JAVA_TOOL_OPTIONS) {
    $env:JAVA_TOOL_OPTIONS = '-Djavax.net.ssl.trustStoreType=Windows-ROOT'
}

$devices = @((& $adb devices) -split "`n" | Select-Object -Skip 1 | Where-Object { $_ -match '\sdevice\s*$' } | ForEach-Object { ($_ -split '\s+')[0] })
if (-not $devices) { Write-Host 'No device attached.' -ForegroundColor Red; exit 1 }
if (-not $Serial) {
    if ($devices.Count -gt 1) { Write-Host "Several devices attached ($($devices -join ', ')); pass -Serial." -ForegroundColor Red; exit 1 }
    $Serial = $devices[0]
}
$pkg = 'com.example.localtutor.benchmark.test'
$out = Join-Path $repoRoot 'docs\benchmark-results'
New-Item -ItemType Directory -Force $out | Out-Null

if ($Run) {
    # installDebugAndroidTest (not connected*AndroidTest) keeps the APK installed, so its private files can be pulled afterwards.
    $env:ANDROID_SERIAL = $Serial
    & (Join-Path $repoRoot 'gradlew.bat') ':benchmark:installDebugAndroidTest' --console=plain -q
    if ($LASTEXITCODE -ne 0) { exit 1 }
    & $adb -s $Serial shell am instrument -w -e class com.example.localtutor.benchmark.BenchmarkRunnerTest "$pkg/androidx.test.runner.AndroidJUnitRunner"
    if ($LASTEXITCODE -ne 0) { exit 1 }
}

$files = @(& $adb -s $Serial shell run-as $pkg ls files/benchmarks 2>$null) | Where-Object { $_ -match '\.json' } | ForEach-Object { $_.Trim() }
if (-not $files) { Write-Host 'No benchmark files on the device.' -ForegroundColor Yellow; exit 1 }
$utf8 = New-Object System.Text.UTF8Encoding($false)
foreach ($f in $files) {
    $text = (& $adb -s $Serial exec-out run-as $pkg cat "files/benchmarks/$f") -join "`n"
    [System.IO.File]::WriteAllText((Join-Path $out $f), $text + "`n", $utf8)
    Write-Host "Pulled $f -> docs\benchmark-results"
}
