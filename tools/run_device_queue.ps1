# Runs what can be run of docs/device-queue.md on the attached device or emulator (plan T11.1.5).
#
#   powershell -File tools\run_device_queue.ps1 [-Serial <id>] [-Models E:\gru-models] [-SkipTests]
#
# Results go to docs\device-results\<device>\. Every queue entry gets one line. CHECKS-PASS means the automated
# checks ran and passed, not that the entry's threshold is met: that is judged against the queue by a person.
# Device tests remove the app and its data from the device, so do not run this on a device with study work on it.
param(
    [string]$Serial,
    [string]$Models = $(if ($env:GRU_MODELS) { $env:GRU_MODELS } else { 'E:\gru-models' }),
    # Only write the results file again from the test reports already in the build folders.
    [switch]$SkipTests,
    # Put the device in airplane mode for the run (plan T11.6.1). It stays on afterwards.
    [switch]$Airplane
)

$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$sdk = $env:ANDROID_HOME
if (-not $sdk) { $sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
if (-not $env:ANDROID_HOME -and -not (Test-Path (Join-Path $root 'local.properties'))) { $env:ANDROID_HOME = $sdk }
$adb = Join-Path $sdk 'platform-tools\adb.exe'
if (-not (Test-Path $adb)) { Write-Host 'adb not found; run tools\env_check.ps1' -ForegroundColor Red; exit 1 }
if (-not $env:JAVA_TOOL_OPTIONS) { $env:JAVA_TOOL_OPTIONS = '-Djavax.net.ssl.trustStoreType=Windows-ROOT' }

$attached = @((& $adb devices) | Select-Object -Skip 1 | Where-Object { $_ -match '\sdevice\s*$' } |
        ForEach-Object { ($_ -split '\s+')[0] })
if (-not $Serial) {
    if ($attached.Count -ne 1) { Write-Host "Attach one device, or pass -Serial. Attached: $($attached -join ', ')"; exit 1 }
    $Serial = $attached[0]
}
if ($attached -notcontains $Serial) { Write-Host "Device $Serial is not attached."; exit 1 }
$env:ANDROID_SERIAL = $Serial
$env:GRU_MODELS = $Models
if ($Airplane) { & $adb -s $Serial shell cmd connectivity airplane-mode enable | Out-Null }
$offline = ((& $adb -s $Serial shell settings get global airplane_mode_on) -join '').Trim() -eq '1'

function Get-Property([string]$name) { ((& $adb -s $Serial shell getprop $name) -join '').Trim() }

$emulator = (Get-Property 'ro.kernel.qemu') -eq '1'
$label = ('{0}-api{1}' -f (Get-Property 'ro.product.model'), (Get-Property 'ro.build.version.sdk')) -replace '[^A-Za-z0-9-]+', '-'
if ($emulator) { $label = "emulator-$label" }
$out = Join-Path $root "docs\device-results\$label"
New-Item -ItemType Directory -Force -Path $out | Out-Null
Write-Host "Results: $out"

# The files the device tests look for. A missing one skips its tests, which the results then say.
$files = [ordered]@{
    'gru-model.litertlm'     = 'Qwen3-0.6B.litertlm'
    'gru-questions.litertlm' = 'qwen35-08b\Qwen3.5-0.8B_mixed48_h1024.litertlm'
    'gru-embed.onnx'         = 'model_qint8_avx512.onnx'
    'gru-det.onnx'           = 'ocr\PP-OCRv5_mobile_det.onnx'
    'gru-rec.onnx'           = 'ocr\en_PP-OCRv5_mobile_rec.onnx'
    'gru-ocr-det.onnx'       = 'ocr\PP-OCRv5_mobile_det.onnx'
    'gru-ocr-rec.onnx'       = 'ocr\en_PP-OCRv5_mobile_rec.onnx'
    'gru-math-encoder.onnx'  = 'math\encoder_model.onnx'
    'gru-math-decoder.onnx'  = 'math\decoder_model.onnx'
}
# Every test case in the build folders' reports, by class. A later run of a class replaces the earlier one.
$cases = @{}
# Runs a program with everything it prints kept in one UTF-8 file.
function Invoke-Logged([string]$log, [string]$program, [string[]]$arguments) {
    & $program @arguments 2>&1 | ForEach-Object { "$_" } | Set-Content -Path (Join-Path $out $log) -Encoding UTF8
    return $LASTEXITCODE
}
function Read-Reports {
    $found = @{}
    Get-ChildItem -Path $root -Recurse -Filter 'TEST-*.xml' -ErrorAction SilentlyContinue |
        Where-Object { $_.FullName -match 'androidTest-results\\connected' } |
        ForEach-Object {
            [xml]$report = Get-Content $_.FullName -Raw
            foreach ($case in $report.SelectNodes('//testcase')) {
                $class = ($case.classname -split '\.')[-1]
                if (-not $found.ContainsKey($class)) { $found[$class] = @{ pass = 0; fail = 0; skip = 0 } }
                if ($case.SelectSingleNode('failure')) { $found[$class].fail++ }
                elseif ($case.SelectSingleNode('skipped')) { $found[$class].skip++ }
                else { $found[$class].pass++ }
            }
        }
    foreach ($class in $found.Keys) { $cases[$class] = $found[$class] }
}

$broken = @()
if (-not $SkipTests) {
    # Reports of earlier runs would be read as this run's.
    Get-ChildItem -Path $root -Recurse -Directory -Filter 'androidTest-results' -ErrorAction SilentlyContinue |
        Where-Object { $_.FullName -match '\\build\\outputs\\' } |
        ForEach-Object { Remove-Item -LiteralPath $_.FullName -Recurse -Force }
    $gradle = Join-Path $root 'gradlew.bat'
    $options = @('--no-daemon', '--console=plain', '-Pkotlin.internal.collectFUSMetrics=false')
    # Recordings for the speech check and samples for the handwriting checks, when they are on this PC.
    $python = Join-Path $Models 'venv\Scripts\python.exe'
    if (Test-Path (Join-Path $Models 'speech\models')) {
        $pushExit = Invoke-Logged 'speech-push.log' $python @('-I', (Join-Path $root 'tools\push_speech_check.py'), $adb)
        if ($pushExit -ne 0) { $broken += 'the speech recordings could not be pushed' }
    }
    foreach ($name in $files.Keys) {
        $source = Join-Path $Models $files[$name]
        if (-not (Test-Path $source)) { Write-Host "missing model file $source" -ForegroundColor Yellow; continue }
        & $adb -s $Serial push $source "/data/local/tmp/$name" | Out-Null
        & $adb -s $Serial shell chmod 644 "/data/local/tmp/$name" | Out-Null
    }
    Write-Host 'Running all device tests (a long run).'
    $testExit = Invoke-Logged 'device-tests.log' $gradle (@('connectedDebugAndroidTest', '--continue') + $options)
    Write-Host 'Killing the app while it saves strokes.'
    $installExit = Invoke-Logged 'ink-install.log' $gradle (@(':feature:notebook:installDebugAndroidTest') + $options)
    if ($installExit -ne 0) { $broken += 'the ink test could not be installed' }
    $inkExit = Invoke-Logged 'ink-kill.log' 'python' @('-I', (Join-Path $root 'tools\ink_kill_test.py'))
    Set-Content -Path (Join-Path $out 'ink-kill.exit') -Value $inkExit -Encoding ascii
    Read-Reports
    if ($testExit -ne 0) { $broken += 'the device test build or a test failed (device-tests.log)' }
    if ($cases.Count -eq 0) { $broken += 'no test reports at all' }
    if (Test-Path (Join-Path $Models 'hwdata')) {
        foreach ($kind in @(@('words', 100), @('maths', 40))) {
            Write-Host "Handwriting check: $($kind[0])."
            $hw = Invoke-Logged "handwriting-$($kind[0]).log" $python @('-I', (Join-Path $root 'tools\hw_device_check.py'), $kind[0], "$($kind[1])")
            if ($hw -ne 0) { $broken += "the handwriting check for $($kind[0]) did not finish" }
        }
    }
    & $adb -s $Serial shell rm -rf /data/local/tmp/gru-speech | Out-Null
    foreach ($name in $files.Keys) { & $adb -s $Serial shell rm -f "/data/local/tmp/$name" | Out-Null }
}

Read-Reports

# Queue entry -> the test classes that exercise it. An entry not listed here needs a person or work not yet written.
$checks = @{
    'Q-005' = @('EngineTimingTest')
    'Q-006' = @('BenchmarkRunnerTest', 'ModelBenchmarkTest')
    'Q-007' = @($cases.Keys)
    'Q-011' = @('Fts5ProbeTest')
    'Q-019' = @('LiteRtProviderTest')
    'Q-028' = @('GroundedAnswerTest')
    'Q-033' = @('EmbeddingMeasureTest')
    'Q-034' = @('RoutedComparisonTest', 'GroundedAnswerTest')
    'Q-036' = @('EvaluationSuiteTest')
    'Q-037' = @('ReaderPagesTest')
    'Q-038' = @('AnnotationPlaceTest')
    'Q-039' = @('SelectionToolbarTest')
    'Q-047' = @('EquationPageTest')
    'Q-050' = @('HandwritingReadingTest', 'HandwrittenMathsTest')
    'Q-053' = @('Stage9GateTest')
    'Q-055' = @('BackupRoundTripTest')
}

function Get-Outcome([string]$id) {
    if ($id -eq 'Q-049') {
        $exit = Join-Path $out 'ink-kill.exit'
        if (-not (Test-Path $exit)) { return @('NOT-RUN', 'the kill test was not run') }
        if ((Get-Content $exit -Raw).Trim() -eq '0') { return @('CHECKS-PASS', 'ink-kill.log') }
        return @('CHECKS-FAIL', 'ink-kill.log')
    }
    if (-not $checks.ContainsKey($id)) { return @('NOT-RUN', 'no automated check: needs a person, other hardware or data') }
    $pass = 0; $fail = 0; $skip = 0
    foreach ($class in $checks[$id]) {
        if ($cases.ContainsKey($class)) { $pass += $cases[$class].pass; $fail += $cases[$class].fail; $skip += $cases[$class].skip }
    }
    $said = "$pass passed, $fail failed, $skip skipped"
    if ($fail -gt 0) { return @('CHECKS-FAIL', $said) }
    if ($pass -eq 0) { return @('NOT-RUN', "$said (a model or input file was not there)") }
    if ($skip -gt 0) { return @('CHECKS-PARTIAL', $said) }
    return @('CHECKS-PASS', $said)
}

$kind = if ($emulator) { 'EMULATOR-ONLY: says nothing about a real device.' } else { 'A real device.' }
$lines = @(
    "# Device queue run: $label",
    '',
    "Run on $(Get-Date -Format 'yyyy-MM-dd'), Android $(Get-Property 'ro.build.version.release'). $kind",
    "Airplane mode during the run: $(if ($offline) { 'on' } else { 'off' }). The app has no internet permission either way.",
    'CHECKS-PASS means the automated checks passed, not that the entry''s threshold is met.',
    '',
    '| ID | Part | Result | Evidence | Needs |',
    '|---|---|---|---|---|'
)
$tally = @{}
foreach ($row in Get-Content (Join-Path $root 'docs\device-queue.md') -Encoding UTF8) {
    if ($row -notmatch '^\|\s*Q-\d+') { continue }
    $cells = ($row.Trim().Trim('|') -split '\|') | ForEach-Object { $_.Trim() }
    $outcome = Get-Outcome $cells[0]
    $tally[$outcome[0]] = 1 + $tally[$outcome[0]]
    $needs = if ($cells.Count -ge 6) { $cells[5] } else { '' }
    $lines += "| $($cells[0]) | $($cells[1]) | $($outcome[0]) | $($outcome[1]) | $needs |"
}
$total = ($cases.Values | ForEach-Object { $_.pass + $_.fail + $_.skip } | Measure-Object -Sum).Sum
$failed = ($cases.Values | ForEach-Object { $_.fail } | Measure-Object -Sum).Sum
$skipped = ($cases.Values | ForEach-Object { $_.skip } | Measure-Object -Sum).Sum
$lines += ''
foreach ($problem in $broken) { $lines += "**The run was not clean:** $problem." }
$lines += "Device tests: $total run, $failed failed, $skipped skipped. Entries: " +
    (($tally.Keys | Sort-Object | ForEach-Object { "$($tally[$_]) $_" }) -join ', ') + '.'
[System.IO.File]::WriteAllLines((Join-Path $out 'results.md'), [string[]]$lines, (New-Object System.Text.UTF8Encoding $false))
Write-Host $lines[-1]
exit $(if ($failed -gt 0 -or $broken.Count -gt 0) { 1 } else { 0 })
