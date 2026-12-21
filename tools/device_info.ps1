<#
.SYNOPSIS
  Records the facts the platform reports about an attached device (adb) into docs/devices/records/<label>.json.
  Anything that cannot be read is written as "UNVERIFIED"; nothing is guessed. Implements T1.4.1 and queue entry Q-008.
.PARAMETER Label
  Short name for the record, for example "pixel8-emulator" or "tab-s9-fe". Letters, digits and dashes only.
.PARAMETER Kind
  "device" (a real device) or "emulator". Records from an emulator are EMULATOR-ONLY and never support claims.
.PARAMETER Serial
  Optional adb serial when several devices are attached.
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidatePattern('^[A-Za-z0-9-]+$')][string]$Label,
    [ValidateSet('device', 'emulator')][string]$Kind = 'device',
    [string]$Serial
)

$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path -Parent $PSScriptRoot
$sdk = $env:ANDROID_HOME
if (-not $sdk) { $sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$adb = Join-Path $sdk 'platform-tools\adb.exe'
if (-not (Test-Path $adb)) { Write-Host 'adb not found; run tools\env_check.ps1' -ForegroundColor Red; exit 1 }

$adbArgs = @()
if ($Serial) { $adbArgs = @('-s', $Serial) }
function Invoke-Adb([string]$cmd) {
    $out = & $adb @adbArgs shell $cmd 2>$null
    if ($null -eq $out) { return '' }
    return (($out -join "`n") -replace "`r", '').Trim()
}
function Get-Prop([string]$name) {
    $v = Invoke-Adb "getprop $name"
    if ([string]::IsNullOrWhiteSpace($v)) { return 'UNVERIFIED' }
    return $v
}
function Get-First([string[]]$names) {
    foreach ($n in $names) { $v = Get-Prop $n; if ($v -ne 'UNVERIFIED') { return $v } }
    return 'UNVERIFIED'
}

$state = (& $adb @adbArgs get-state 2>$null)
if ($state -ne 'device') { Write-Host 'No device attached.' -ForegroundColor Red; exit 1 }

$mem = Invoke-Adb 'cat /proc/meminfo'
function Get-MemKb([string]$key) {
    $m = [regex]::Match($mem, "(?m)^${key}:\s+(\d+) kB")
    if ($m.Success) { return [int64]$m.Groups[1].Value }
    return $null
}
$totalKb = Get-MemKb 'MemTotal'
$availKb = Get-MemKb 'MemAvailable'

$dfLine = ((Invoke-Adb 'df /data') -split "`n" | Select-Object -Skip 1 | Select-Object -First 1)
$storage = 'UNVERIFIED'
if ($dfLine) {
    $cols = $dfLine -split '\s+'
    if ($cols.Count -ge 4) { $storage = [ordered]@{ totalKb = [int64]$cols[1]; usedKb = [int64]$cols[2]; freeKb = [int64]$cols[3] } }
}

$features = Invoke-Adb 'pm list features'
function Has-Feature([string]$f) { return [bool]($features -match [regex]::Escape("feature:$f")) }
$vulkan = [regex]::Match($features, 'feature:android\.hardware\.vulkan\.version=(\d+)')
$cpuInfo = Invoke-Adb 'cat /proc/cpuinfo'
$cores = ([regex]::Matches($cpuInfo, '(?m)^processor\s*:')).Count
$battery = Invoke-Adb 'dumpsys battery'
$batteryCap = [regex]::Match((Invoke-Adb 'dumpsys batterystats'), 'Capacity:\s*([\d.]+)')
$thermalDump = Invoke-Adb 'dumpsys thermalservice'
$thermalMatch = [regex]::Match($thermalDump, 'Thermal Status:\s*(\d+)')
$skinMatch = [regex]::Match($thermalDump, 'mValue=([\d.]+), mType=3, mName=skin')
$wmSize = [regex]::Match((Invoke-Adb 'wm size'), 'Physical size:\s*(\d+x\d+)')
$wmDensity = [regex]::Match((Invoke-Adb 'wm density'), 'Physical density:\s*(\d+)')
$inputDump = Invoke-Adb 'dumpsys input'
$touchStylusSource = [bool]($inputDump -match 'Sources:[^\n]*TOUCHSCREEN[^\n]*STYLUS')
$extStylus = [regex]::Match($inputDump, 'ExternalStylusPresence:\s*(\w+)')
$stylusFeature = Has-Feature 'android.hardware.stylus'
$abis = Get-First @('ro.product.cpu.abilist')
$pageSize = Invoke-Adb 'getconf PAGE_SIZE'

$record = [ordered]@{
    label            = $Label
    kind             = $Kind
    resultLabel      = $(if ($Kind -eq 'emulator') { 'EMULATOR-ONLY' } else { 'REAL-DEVICE' })
    recordedAt       = (Get-Date).ToString('yyyy-MM-dd')
    manufacturer     = Get-Prop 'ro.product.manufacturer'
    model            = Get-Prop 'ro.product.model'
    androidVersion   = Get-Prop 'ro.build.version.release'
    sdkInt           = Get-Prop 'ro.build.version.sdk'
    securityPatch    = Get-Prop 'ro.build.version.security_patch'
    abis             = $abis
    pageSizeBytes    = $(if ($pageSize) { $pageSize } else { 'UNVERIFIED' })
    chipset          = [ordered]@{
        soc      = Get-First @('ro.soc.model', 'ro.board.platform', 'ro.hardware')
        socMaker = Get-First @('ro.soc.manufacturer')
        cpuCores = $(if ($cores -gt 0) { $cores } else { 'UNVERIFIED' })
    }
    ram              = [ordered]@{
        totalMb     = $(if ($totalKb) { [int]($totalKb / 1024) } else { 'UNVERIFIED' })
        availableMb = $(if ($availKb) { [int]($availKb / 1024) } else { 'UNVERIFIED' })
        note        = 'MemTotal can differ from the marketed size; availability changes with running apps'
    }
    storageData      = $storage
    gpu              = [ordered]@{
        egl         = Get-Prop 'ro.hardware.egl'
        vulkan      = $(if ($vulkan.Success) { $v = [int]$vulkan.Groups[1].Value; "$($v -shr 22).$(($v -shr 12) -band 1023)" } else { 'UNVERIFIED' })
    }
    accelerators     = [ordered]@{
        nnapiFeature = 'UNVERIFIED (NPU use is decided by a runtime test in Part 1.5, not read from properties)'
        note         = 'Only the GPU and Vulkan facts above are reported by the platform without running a model'
    }
    battery          = [ordered]@{
        capacityMah = $(if ($batteryCap.Success) { $batteryCap.Groups[1].Value } else { 'UNVERIFIED' })
        present     = [bool]($battery -match 'present: true')
    }
    thermal          = [ordered]@{
        thermalServiceStatus = $(if ($thermalMatch.Success) { [int]$thermalMatch.Groups[1].Value } else { 'UNVERIFIED' })
        skinTempCAtRecording = $(if ($skinMatch.Success) { $skinMatch.Groups[1].Value } else { 'UNVERIFIED' })
        measuredSustained    = 'NOT MEASURED (needs sustained inference runs, Part 1.5 and the device round)'
    }
    stylus           = [ordered]@{
        stylusFeatureFlag          = $stylusFeature
        touchscreenReportsStylusSource = $touchStylusSource
        externalStylusPresence     = $(if ($extStylus.Success) { $extStylus.Groups[1].Value } else { 'UNVERIFIED' })
        confirmed                  = $false
        note                       = 'Touchscreens often report a stylus source even without a pen, so this is not proof. Confirm with a real pen on the device'
    }
    screen           = [ordered]@{
        sizePx    = $(if ($wmSize.Success) { $wmSize.Groups[1].Value } else { 'UNVERIFIED' })
        densityDpi = $(if ($wmDensity.Success) { $wmDensity.Groups[1].Value } else { 'UNVERIFIED' })
        touch     = Has-Feature 'android.hardware.touchscreen'
    }
}

$dir = Join-Path $repoRoot 'docs\devices\records'
New-Item -ItemType Directory -Force $dir | Out-Null
$path = Join-Path $dir "$Label.json"
($record | ConvertTo-Json -Depth 6) | Set-Content -Path $path -Encoding utf8
Write-Host "Wrote $path ($($record.resultLabel))"
