# Part 2.8: measure each accelerator on the attached device or emulator.
# Usage: powershell -File tools\probe_acceleration.ps1 -Model <path to .litertlm on this computer>
param(
    [Parameter(Mandatory = $true)][string]$Model,
    [string[]]$Accelerators = @('CPU', 'GPU', 'NPU')
)
$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent $PSScriptRoot
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
if (-not (Test-Path $adb)) { throw 'Set ANDROID_HOME first.' }
if (-not (Test-Path $Model)) { throw "Model not found: $Model" }

& (Join-Path $root 'gradlew.bat') -p $root ':ai:litert:installDebugAndroidTest' '--console=plain' '-q'
if ($LASTEXITCODE -ne 0) { throw 'Could not install the probe.' }
& $adb push $Model /data/local/tmp/gru-model.litertlm
& $adb shell chmod 644 /data/local/tmp/gru-model.litertlm

$label = ((& $adb shell getprop ro.product.model) -join '').Trim() -replace '[^A-Za-z0-9]+', '-'
$out = Join-Path $root "docs\benchmark-results\acceleration-$label-$(Get-Date -Format yyyyMMdd-HHmm).txt"
foreach ($accelerator in $Accelerators) {
    & $adb logcat -c
    $run = & $adb shell am instrument -w -e class com.gru.app.ai.litert.AccelerationProbeTest -e accelerator $accelerator com.gru.app.ai.litert.test/androidx.test.runner.AndroidJUnitRunner
    $result = & $adb logcat -d -s 'gru-probe:I' | Select-String '\{'
    # The runtime's own lines are the evidence of what really ran (T2.8.2).
    $evidence = & $adb logcat -d | Select-String -Pattern 'opencl|opengl|gpu delegate|gpu accelerator|webgpu|npu|dispatch|xnnpack|backend' |
        Select-String -Pattern 'litert|tflite|native|ai\.litert' | Select-Object -First 25
    Add-Content -Encoding utf8 $out "== $accelerator"
    if ($result) { Add-Content -Encoding utf8 $out $result.Line } else {
        Add-Content -Encoding utf8 $out 'NO RESULT: the probe process ended early'
        Add-Content -Encoding utf8 $out ($run | Select-Object -Last 8)
    }
    Add-Content -Encoding utf8 $out '-- runtime log'
    if ($evidence) { Add-Content -Encoding utf8 $out $evidence.Line } else { Add-Content -Encoding utf8 $out '(no matching lines)' }
}
& $adb shell rm /data/local/tmp/gru-model.litertlm
Write-Host "Wrote $out"
