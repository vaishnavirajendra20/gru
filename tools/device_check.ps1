<#
.SYNOPSIS
  Runs the instrumented tests on an attached device (adb). Skips with a message when none is attached.
.PARAMETER RequireDevice
  Fail (exit 1) instead of skipping when no device is attached.
#>
[CmdletBinding()]
param([switch]$RequireDevice)

$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path -Parent $PSScriptRoot
Set-Location $repoRoot

$sdk = $env:ANDROID_HOME
if (-not $sdk) { $sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
if (-not $env:ANDROID_HOME -and -not (Test-Path (Join-Path $repoRoot 'local.properties'))) { $env:ANDROID_HOME = $sdk }
$adb = Join-Path $sdk 'platform-tools\adb.exe'
if (-not (Test-Path $adb)) { Write-Host 'adb not found; run tools\env_check.ps1' -ForegroundColor Red; exit 1 }

if ($env:OS -eq 'Windows_NT' -and -not $env:JAVA_TOOL_OPTIONS) {
    $env:JAVA_TOOL_OPTIONS = '-Djavax.net.ssl.trustStoreType=Windows-ROOT'
}

$devices = (& $adb devices) -split "`n" | Select-Object -Skip 1 | Where-Object { $_ -match '\sdevice\s*$' }
if (-not $devices) {
    if ($RequireDevice) { Write-Host 'No device attached.' -ForegroundColor Red; exit 1 }
    Write-Host 'No device attached: instrumented tests skipped.' -ForegroundColor Yellow
    exit 0
}
Write-Host "Running instrumented tests on $(@($devices).Count) device(s)."
& (Join-Path $repoRoot 'gradlew.bat') connectedDebugAndroidTest --console=plain
exit $LASTEXITCODE
