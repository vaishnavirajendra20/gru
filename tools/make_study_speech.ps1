# Speaks datasets/speech/v1/study-sentences.txt with the installed Windows voices, as 16 kHz wav files.
param([string]$Models = "E:\gru-models")
Add-Type -AssemblyName System.Speech
$out = Join-Path $Models "speech\data\study"
New-Item -ItemType Directory -Force $out | Out-Null
$format = New-Object System.Speech.AudioFormat.SpeechAudioFormatInfo(16000, 'Sixteen', 'Mono')
$sentences = Get-Content (Join-Path $PSScriptRoot "..\datasets\speech\v1\study-sentences.txt")
$voice = New-Object System.Speech.Synthesis.SpeechSynthesizer
foreach ($name in ($voice.GetInstalledVoices() | ForEach-Object { $_.VoiceInfo.Name })) {
    $voice.SelectVoice($name)
    $short = ($name -split ' ')[1].ToLower()
    for ($i = 0; $i -lt $sentences.Count; $i++) {
        $voice.SetOutputToWaveFile((Join-Path $out ("{0}-{1:d2}.wav" -f $short, $i)), $format)
        $voice.Speak($sentences[$i])
    }
}
$voice.Dispose()
