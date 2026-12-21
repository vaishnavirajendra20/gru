<#
.SYNOPSIS
  Runs a versioned dataset against a component and compares with the accepted baseline.
.EXAMPLE
  powershell -File tools\eval.ps1 -Dataset seed-retrieval/v1 -Component bm25-baseline
  powershell -File tools\eval.ps1 -Dataset seed-retrieval/v1 -Component bm25-baseline -AcceptBaseline
.NOTES
  Exit code 0 = pass (or no baseline yet), 1 = regression beyond tolerance, 2 = error.
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Dataset,
    [Parameter(Mandatory)][string]$Component,
    [double]$Tolerance = 0.02,
    [switch]$AcceptBaseline
)
$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path -Parent $PSScriptRoot
Set-Location $repoRoot
if ($env:OS -eq 'Windows_NT' -and -not $env:JAVA_TOOL_OPTIONS) {
    $env:JAVA_TOOL_OPTIONS = '-Djavax.net.ssl.trustStoreType=Windows-ROOT'
}
$evalArgs = "--dataset $Dataset --component $Component --tolerance $Tolerance"
if ($AcceptBaseline) { $evalArgs += ' --accept-baseline' }
& (Join-Path $repoRoot 'gradlew.bat') ':tools:eval:eval' "-PevalArgs=$evalArgs" --console=plain -q
exit $LASTEXITCODE
