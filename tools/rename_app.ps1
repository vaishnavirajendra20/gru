<#
Renames the app: package id, class/theme names, display name, plugin ids, root project name.
Moves source folders and rewrites text. Skips build output, .git, the plan, the decision log and docs history.
Usage (from repo root):
  tools\rename_app.ps1 -OldPackage com.example.localtutor -NewPackage com.gru.app `
      -OldClass LocalTutor -NewClass Gru -OldDisplay "Local Tutor" -NewDisplay Gru `
      -OldSlug local-tutor -NewSlug gru
Add -WhatIf to list the files that would change without touching anything.
#>
param(
    [Parameter(Mandatory)][string]$OldPackage,
    [Parameter(Mandatory)][string]$NewPackage,
    [Parameter(Mandatory)][string]$OldClass,
    [Parameter(Mandatory)][string]$NewClass,
    [Parameter(Mandatory)][string]$OldDisplay,
    [Parameter(Mandatory)][string]$NewDisplay,
    [Parameter(Mandatory)][string]$OldSlug,
    [Parameter(Mandatory)][string]$NewSlug,
    [switch]$WhatIf
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$skipDirs = '\\(build|\.gradle|\.git|\.kotlin|\.idea)(\\|$)'
$skipFiles = @('AI_BUILD_PLAN.md', 'DECISION_LOG.md', 'AI_Local_Learning_Environment_Master_Plan.txt', 'PROGRESS.md', 'rename_app.ps1')
$textExt = '\.(kt|kts|xml|toml|md|yml|yaml|ps1|py|json|properties|txt|pro)$'
$oldLower = $OldClass.ToLowerInvariant()
$newLower = $NewClass.ToLowerInvariant()
$oldPath = $OldPackage.Replace('.', '\')
$newPath = $NewPackage.Replace('.', '\')

$files = Get-ChildItem -Recurse -File -Force |
    Where-Object { $_.FullName -notmatch $skipDirs -and $skipFiles -notcontains $_.Name -and $_.Name -match $textExt -and $_.FullName -notmatch '\\docs\\' }

$changed = 0
foreach ($f in $files) {
    $text = [System.IO.File]::ReadAllText($f.FullName)
    $new = $text.Replace($OldPackage, $NewPackage).Replace($OldDisplay, $NewDisplay).Replace($OldSlug, $NewSlug).Replace($OldClass, $NewClass).Replace($oldLower, $newLower)
    if ($new -ne $text) {
        $changed++
        Write-Host "text  $($f.FullName.Substring($root.Length + 1))"
        if (-not $WhatIf) { [System.IO.File]::WriteAllText($f.FullName, $new, (New-Object System.Text.UTF8Encoding($false))) }
    }
}

# Move package folders (src/<set>/kotlin/<old path> -> <new path>), then rename files carrying the old class name.
$dirs = Get-ChildItem -Recurse -Directory -Force | Where-Object { $_.FullName -notmatch $skipDirs -and $_.FullName.EndsWith($oldPath) }
foreach ($d in $dirs) {
    $dest = $d.FullName.Substring(0, $d.FullName.Length - $oldPath.Length) + $newPath
    Write-Host "move  $($d.FullName.Substring($root.Length + 1)) -> $($dest.Substring($root.Length + 1))"
    if (-not $WhatIf) {
        New-Item -ItemType Directory -Force -Path (Split-Path -Parent $dest) | Out-Null
        Move-Item -LiteralPath $d.FullName -Destination $dest
        # remove emptied parents (e.g. com\example)
        $p = Split-Path -Parent $d.FullName
        while ($p -and (Get-ChildItem -LiteralPath $p -Force | Measure-Object).Count -eq 0) {
            Remove-Item -LiteralPath $p
            $p = Split-Path -Parent $p
        }
    }
}
if (-not $WhatIf) {
    Get-ChildItem -Recurse -File -Force | Where-Object { $_.FullName -notmatch $skipDirs -and $_.Name -like "*$OldClass*" } | ForEach-Object {
        Rename-Item -LiteralPath $_.FullName -NewName $_.Name.Replace($OldClass, $NewClass)
        Write-Host "file  $($_.Name) -> $($_.Name.Replace($OldClass, $NewClass))"
    }
}
Write-Host "Done. $changed text file(s) rewritten. Run tools\check.ps1 next."
