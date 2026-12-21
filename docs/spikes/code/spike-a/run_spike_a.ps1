<#
.SYNOPSIS
  SPIKE-A runner: installs the spike APKs, copies the model to the app's private storage, runs the prompt set, pulls results.
.EXAMPLE
  powershell -File docs\spikes\code\spike-a\run_spike_a.ps1 -Backend cpu -Runs 10
.NOTES
  Model: E:\gru-models\Qwen3-0.6B.litertlm (approved in gate HG-0-5-1). The phone must stay unlocked with the screen on.
#>
[CmdletBinding()]
param([ValidateSet('cpu','gpu')][string]$Backend = 'cpu', [int]$Runs = 10, [string]$Serial,
      [string]$Model = 'E:\gru-models\Qwen3-0.6B.litertlm')
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..\..')).Path
$adb = Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
$devices = @((& $adb devices) -split "`n" | Select-Object -Skip 1 | Where-Object { $_ -match '\sdevice\s*$' } | ForEach-Object { ($_ -split '\s+')[0] })
if (-not $devices) { throw 'No device attached.' }
if (-not $Serial) { if ($devices.Count -gt 1) { throw "Several devices: $($devices -join ', '); pass -Serial" }; $Serial = $devices[0] }
$a = @('-s', $Serial)
$apk = Join-Path $PSScriptRoot 'build\outputs\apk'
& $adb @a install -r -t "$apk\debug\spike-a-debug.apk" | Out-Null
& $adb @a install -r -t "$apk\androidTest\debug\spike-a-debug-androidTest.apk" | Out-Null
& $adb @a shell svc power stayon usb | Out-Null
$name = Split-Path $Model -Leaf
$have = (& $adb @a shell run-as spikea.app ls -l files/model.litertlm 2>$null) -join ''
if ($have -notmatch [string](Get-Item $Model).Length) {
    & $adb @a push $Model /data/local/tmp/model.litertlm
    & $adb @a shell run-as spikea.app cp /data/local/tmp/model.litertlm files/model.litertlm
    & $adb @a shell rm /data/local/tmp/model.litertlm | Out-Null
}
& $adb @a shell dumpsys battery | Select-String 'level|temperature|status' | ForEach-Object { "before: $($_.Line.Trim())" }
& $adb @a shell am instrument -w -e class spikea.SpikeATest -e backend $Backend -e runs $Runs spikea.app.test/androidx.test.runner.AndroidJUnitRunner
& $adb @a shell dumpsys battery | Select-String 'level|temperature|status' | ForEach-Object { "after: $($_.Line.Trim())" }
$out = Join-Path $repo "docs\spikes\results"
New-Item -ItemType Directory -Force $out | Out-Null
$text = (& $adb @a exec-out run-as spikea.app cat "files/spike-a-$Backend.json") -join "`n"
[System.IO.File]::WriteAllText((Join-Path $out "spike-a-$Backend.json"), $text + "`n", (New-Object System.Text.UTF8Encoding($false)))
Write-Host "Pulled docs\spikes\results\spike-a-$Backend.json"
