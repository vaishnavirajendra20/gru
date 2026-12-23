<#
.SYNOPSIS
  Full project check: build, ktlint, detekt, Android Lint, unit tests, architecture tests, permission allow-list, licence report.
.DESCRIPTION
  Must pass before a part is declared DONE (plan section 7.9). Exit code 0 only when everything passes.
  Instrumented tests are separate: tools/device_check.ps1.
.PARAMETER SkipLicences
  Skip the licence report step (it reads POM metadata and may fetch missing POMs from Maven Central).
#>
[CmdletBinding()]
param([switch]$SkipLicences)

$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path -Parent $PSScriptRoot
Set-Location $repoRoot

# Machine-local environment (nothing here is committed to the build itself).
if (-not $env:ANDROID_HOME -and -not (Test-Path (Join-Path $repoRoot 'local.properties'))) {
    $defaultSdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
    if (Test-Path $defaultSdk) { $env:ANDROID_HOME = $defaultSdk }
}
# Let the JVM trust the Windows certificate store (needed behind TLS-inspecting networks).
if ($IsWindows -or $env:OS -eq 'Windows_NT') {
    if (-not $env:JAVA_TOOL_OPTIONS) { $env:JAVA_TOOL_OPTIONS = '-Djavax.net.ssl.trustStoreType=Windows-ROOT' }
}

function Invoke-Step([string]$Name, [scriptblock]$Action) {
    Write-Host "=== $Name" -ForegroundColor Cyan
    & $Action
    if ($LASTEXITCODE -ne 0) {
        Write-Host "FAILED: $Name" -ForegroundColor Red
        exit 1
    }
}

Invoke-Step 'Build, ktlint, detekt, lint, unit tests, architecture tests' {
    & (Join-Path $repoRoot 'gradlew.bat') assembleDebug assembleDebugAndroidTest check exportDependencies --console=plain
}

Invoke-Step 'Permission allow-list (fully offline, D-018)' { python (Join-Path $repoRoot 'tools\check_permissions.py') }

Invoke-Step 'Teaching library schema' { python (Join-Path $repoRoot 'tools\check_teaching.py') }

# The fast part of the evaluation (Part 3.10); results go to build/ so that a check leaves no files behind.
Invoke-Step 'Retrieval baseline (host)' {
    & (Join-Path $repoRoot 'gradlew.bat') ':tools:eval:eval' `
        '-PevalArgs=--dataset seed-retrieval/v1 --component bm25-baseline --out build/eval --baseline-dir docs/eval-results/baseline' `
        --console=plain -q
}

# A change to parsing, chunking, embedding, retrieval or answering runs the full evaluation again.
Invoke-Step 'Evaluation baseline up to date' {
    python (Join-Path $repoRoot 'tools\eval_fingerprint.py') --check
    if ($LASTEXITCODE -ne 0) { python (Join-Path $repoRoot 'tools\eval_full.py') }
}

if (-not $SkipLicences) {
    Invoke-Step 'Licence report' { python (Join-Path $repoRoot 'tools\gen_licence_report.py') }
}

Write-Host 'ALL CHECKS PASSED' -ForegroundColor Green
exit 0
