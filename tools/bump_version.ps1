<#
.SYNOPSIS
  Updates one entry of versions.json and prints which regression datasets must be re-run (plan section 7.4).
.EXAMPLE
  powershell -File tools\bump_version.ps1 -Name embeddingModel -Version 1.0.0 -Notes "bge-small chosen (D-0xx)"
  powershell -File tools\bump_version.ps1 -List
#>
[CmdletBinding()]
param([string]$Name, [string]$Version, [string]$Notes, [switch]$List)
$ErrorActionPreference = 'Stop'
$path = Join-Path (Resolve-Path (Join-Path $PSScriptRoot '..')).Path 'versions.json'
$json = Get-Content $path -Raw | ConvertFrom-Json
$entries = $json.entries
if ($List -or -not $Name) {
    $entries.PSObject.Properties | ForEach-Object { '{0,-20} {1,-8} {2}' -f $_.Name, $_.Value.version, $_.Value.notes }
    return
}
$entry = $entries.PSObject.Properties[$Name]
if (-not $entry) { throw "Unknown entry '$Name'. Known: $(($entries.PSObject.Properties.Name) -join ', ')" }
if (-not $Version) { throw 'Pass -Version (semantic version, e.g. 1.2.0).' }
if ($Version -notmatch '^\d+\.\d+\.\d+$') { throw "Version '$Version' is not MAJOR.MINOR.PATCH." }
$old = $entry.Value.version
$entry.Value.version = $Version
if ($Notes) { $entry.Value.notes = $Notes }
$text = ($json | ConvertTo-Json -Depth 6 -Compress:$false)
[System.IO.File]::WriteAllText($path, $text + "`n", (New-Object System.Text.UTF8Encoding($false)))
Write-Host "$Name : $old -> $Version"
Write-Host "Re-run regression: $($entry.Value.regression -join ', ')"
Write-Host "  datasets: powershell -File tools\eval.ps1 (see docs\eval\HOWTO.md); record the bump in DECISION_LOG.md and docs\PROJECT_LOG.md."
