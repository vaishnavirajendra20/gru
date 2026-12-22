<#
.SYNOPSIS
  Assembles the llama.cpp PoC into C:\gru-src\llama-poc from the downloaded llama.cpp source (HG-1-5-1) and this folder.
  Build:  gradlew.bat -p C:\gru-src\llama-poc :lib:assembleDebugAndroidTest   (with ANDROID_HOME set)
#>
param([string]$LlamaSrc = 'C:\gru-src\llama.cpp', [string]$Out = 'C:\gru-src\llama-poc')
$ErrorActionPreference = 'Stop'
$here = $PSScriptRoot
$repo = (Resolve-Path (Join-Path $here '..\..\..\..')).Path
if (Test-Path $Out) { Remove-Item -Recurse -Force $Out }
New-Item -ItemType Directory -Force $Out | Out-Null
Copy-Item (Join-Path $here 'settings.gradle.kts'), (Join-Path $here 'build.gradle.kts') $Out
Copy-Item (Join-Path $LlamaSrc 'examples\llama.android\lib') (Join-Path $Out 'lib') -Recurse
Copy-Item (Join-Path $here 'lib.build.gradle.kts') (Join-Path $Out 'lib\build.gradle.kts') -Force
# The CMake file reaches the llama.cpp root with a relative path; point it at the downloaded source.
$cm = Join-Path $Out 'lib\src\main\cpp\CMakeLists.txt'
$root = $LlamaSrc.Replace('\', '/')
(Get-Content $cm -Raw) -replace 'set\(LLAMA_SRC \$\{CMAKE_CURRENT_LIST_DIR\}[^\r\n]*\)', "set(LLAMA_SRC $root)" | Set-Content $cm -NoNewline
# The example hardcodes temperature 0.3; the common protocol is greedy sampling.
$cpp = Join-Path $Out 'lib\src\main\cpp\ai_chat.cpp'
$code = Get-Content $cpp -Raw
if ($code -notmatch 'DEFAULT_SAMPLER_TEMP\s*=\s*0\.3f') { throw 'Sampler temperature line not found in ai_chat.cpp' }
$code -replace '(DEFAULT_SAMPLER_TEMP\s*=\s*)0\.3f', '${1}0.0f' | Set-Content $cpp -NoNewline
# The example adds the prompt length twice when it applies the answer-length cap.
$code = Get-Content $cpp -Raw
$cap = 'stop_generation_position = current_position + user_prompt_size + n_predict;'
if (-not $code.Contains($cap)) { throw 'Length cap line not found in ai_chat.cpp' }
$code.Replace($cap, 'stop_generation_position = current_position + n_predict;') | Set-Content $cpp -NoNewline
New-Item -ItemType Directory -Force (Join-Path $Out 'lib\src\androidTest\kotlin') | Out-Null
Copy-Item (Join-Path $here 'src\androidTest\kotlin\spikellama') (Join-Path $Out 'lib\src\androidTest\kotlin') -Recurse
# Datasets as test assets: copy (a junction needs no admin rights but Gradle follows copies more reliably).
Copy-Item (Join-Path $repo 'datasets') (Join-Path $Out 'datasets-link') -Recurse
Write-Host "Assembled $Out"
