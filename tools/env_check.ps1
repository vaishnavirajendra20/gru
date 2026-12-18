<#
.SYNOPSIS
  Verifies the build environment (plan section 4) and writes docs/env/env_report.md.
.DESCRIPTION
  Prints a PASS/FAIL/WARN table. Exit code 0 when no FAIL, 1 when at least one FAIL.
  Nothing is installed or modified except the report file. No device content is read:
  only counts and model names of attached devices are recorded.
.PARAMETER NoReport
  Do not write docs/env/env_report.md.
#>
[CmdletBinding()]
param([switch]$NoReport)

$ErrorActionPreference = 'Continue'
$repoRoot = Split-Path -Parent $PSScriptRoot
$results = New-Object System.Collections.Generic.List[object]

function Add-Result([string]$Name, [string]$Status, [string]$Detail, [string]$Needed) {
    $results.Add([pscustomobject]@{ Check = $Name; Status = $Status; Detail = $Detail; Needed = $Needed })
}

# Run a native command, capture stdout+stderr as text, never throw (Windows PowerShell 5.1 safe).
function Invoke-Native([string]$Exe, [string[]]$Arguments) {
    try {
        $psi = New-Object System.Diagnostics.ProcessStartInfo
        $psi.FileName = $Exe
        $psi.Arguments = ($Arguments | ForEach-Object { if ($_ -match '\s') { '"' + $_ + '"' } else { $_ } }) -join ' '
        $psi.RedirectStandardOutput = $true
        $psi.RedirectStandardError = $true
        $psi.UseShellExecute = $false
        $psi.CreateNoWindow = $true
        $p = [System.Diagnostics.Process]::Start($psi)
        $out = $p.StandardOutput.ReadToEnd() + $p.StandardError.ReadToEnd()
        if (-not $p.WaitForExit(30000)) { try { $p.Kill() } catch {} ; return $null }
        return $out.Trim()
    } catch { return $null }
}

function Find-Exe([string]$Name, [string[]]$Extra) {
    $cmd = Get-Command $Name -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($cmd) { return $cmd.Source }
    foreach ($p in $Extra) { if ($p -and (Test-Path $p)) { return $p } }
    return $null
}

# ---- git -------------------------------------------------------------------
$git = Find-Exe 'git' @()
if ($git) { Add-Result 'git' 'PASS' (Invoke-Native $git @('--version')) '' }
else { Add-Result 'git' 'FAIL' 'not found' 'Install Git for Windows (https://git-scm.com/download/win).' }

# ---- Android SDK location -----------------------------------------------------
$sdk = $null
foreach ($c in @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT, (Join-Path $env:LOCALAPPDATA 'Android\Sdk'))) {
    if ($c -and (Test-Path $c)) { $sdk = $c; break }
}
if ($sdk) { Add-Result 'Android SDK path' 'PASS' $sdk '' }
else { Add-Result 'Android SDK path' 'FAIL' 'ANDROID_HOME / ANDROID_SDK_ROOT unset and default location missing' 'Install Android Studio, open SDK Manager, install the SDK, set ANDROID_HOME.' }

# ---- Android Studio -----------------------------------------------------------
$studio = Find-Exe 'studio64' @(
    'C:\Program Files\Android\Android Studio\bin\studio64.exe',
    (Join-Path $env:LOCALAPPDATA 'Programs\Android Studio\bin\studio64.exe'),
    (Join-Path $env:LOCALAPPDATA 'Programs\Android\Android Studio\bin\studio64.exe'))
if ($studio) { Add-Result 'Android Studio' 'PASS' $studio '' }
else { Add-Result 'Android Studio' 'FAIL' 'studio64.exe not found in standard locations' 'Install Android Studio (stable channel) from https://developer.android.com/studio.' }

# ---- JDK ----------------------------------------------------------------------
$javaCands = @()
if ($env:JAVA_HOME) { $javaCands += (Join-Path $env:JAVA_HOME 'bin\java.exe') }
$studioJbr = 'C:\Program Files\Android\Android Studio\jbr\bin\java.exe'
$javaExe = Find-Exe 'java' $javaCands
$jdkSource = 'PATH/JAVA_HOME'
if (-not $javaExe -and (Test-Path $studioJbr)) { $javaExe = $studioJbr; $jdkSource = 'Android Studio bundled JBR' }
if ($javaExe) {
    $v = Invoke-Native $javaExe @('-version')
    $major = $null
    if ($v -match 'version "(\d+)(\.(\d+))?') { $major = [int]$Matches[1]; if ($major -eq 1 -and $Matches[3]) { $major = [int]$Matches[3] } }
    if ($major -ge 17) { Add-Result 'JDK >= 17' 'PASS' ("major $major ($jdkSource)") '' }
    elseif ($major) { Add-Result 'JDK >= 17' 'FAIL' "major $major found" 'Install JDK 17 or newer (confirm the version the current Android Gradle Plugin requires).' }
    else { Add-Result 'JDK >= 17' 'FAIL' 'could not parse java -version' 'Install JDK 17 or newer and set JAVA_HOME.' }
} else { Add-Result 'JDK >= 17' 'FAIL' 'java not found' 'Install JDK 17 or newer (or Android Studio, which bundles one) and set JAVA_HOME.' }

# ---- SDK components -----------------------------------------------------------
$adb = Find-Exe 'adb' @($(if ($sdk) { Join-Path $sdk 'platform-tools\adb.exe' }))
if ($adb) { Add-Result 'platform-tools / adb' 'PASS' ((Invoke-Native $adb @('version')) -split "`n" | Select-Object -First 1) '' }
else { Add-Result 'platform-tools / adb' 'FAIL' 'adb not found' 'SDK Manager > SDK Tools > Android SDK Platform-Tools.' }

$emu = Find-Exe 'emulator' @($(if ($sdk) { Join-Path $sdk 'emulator\emulator.exe' }))
if ($emu) { Add-Result 'Android Emulator' 'PASS' $emu '' }
else { Add-Result 'Android Emulator' 'FAIL' 'emulator.exe not found' 'SDK Manager > SDK Tools > Android Emulator.' }

$sysImgDir = if ($sdk) { Join-Path $sdk 'system-images' } else { $null }
$imgs = @()
if ($sysImgDir -and (Test-Path $sysImgDir)) {
    $imgs = Get-ChildItem $sysImgDir -Directory -ErrorAction SilentlyContinue | ForEach-Object {
        Get-ChildItem $_.FullName -Directory -ErrorAction SilentlyContinue | ForEach-Object {
            $_.Parent.Name + '/' + $_.Name } }
}
if ($imgs.Count -gt 0) { Add-Result 'Emulator system image' 'PASS' ($imgs -join ', ') '' }
else { Add-Result 'Emulator system image' 'FAIL' 'none installed' 'SDK Manager > SDK Platforms > a recent API level > Google Play or Google APIs x86_64 system image (a tablet device profile is created in AVD Manager).' }

$cmdline = $null
if ($sdk) { $cmdline = Get-ChildItem (Join-Path $sdk 'cmdline-tools') -Directory -ErrorAction SilentlyContinue | Select-Object -First 1 }
if ($cmdline) { Add-Result 'Command-line tools' 'PASS' $cmdline.Name '' }
else { Add-Result 'Command-line tools' 'FAIL' 'cmdline-tools not found' 'SDK Manager > SDK Tools > Android SDK Command-line Tools (latest).' }

$ndk = $null
if ($sdk) { $ndk = Get-ChildItem (Join-Path $sdk 'ndk') -Directory -ErrorAction SilentlyContinue | Sort-Object Name | Select-Object -Last 1 }
if ($ndk) { Add-Result 'NDK' 'PASS' $ndk.Name '' }
else { Add-Result 'NDK' 'FAIL' 'not installed' 'SDK Manager > SDK Tools > NDK (Side by side). Needed only for the llama.cpp path (Part 0.5 SPIKE-A optional, Stage 2).' }

$cmake = $null
if ($sdk) { $cmake = Get-ChildItem (Join-Path $sdk 'cmake') -Directory -ErrorAction SilentlyContinue | Sort-Object Name | Select-Object -Last 1 }
if ($cmake) { Add-Result 'CMake' 'PASS' $cmake.Name '' }
else { Add-Result 'CMake' 'FAIL' 'not installed' 'SDK Manager > SDK Tools > CMake. Needed only for the llama.cpp path.' }

# ---- Python -------------------------------------------------------------------
$pyExe = $null; $pyArgs = @('--version')
foreach ($cand in @(@('python', @()), @('py', @('-3')))) {
    $e = Find-Exe $cand[0] @()
    if ($e) {
        $out = Invoke-Native $e ($cand[1] + @('--version'))
        if ($out -match 'Python (\d+)\.(\d+)') { $pyExe = $e; $pyOut = $out; $pyMaj = [int]$Matches[1]; $pyMin = [int]$Matches[2]; break }
    }
}
if ($pyExe -and (($pyMaj -gt 3) -or ($pyMaj -eq 3 -and $pyMin -ge 11))) { Add-Result 'Python >= 3.11' 'PASS' $pyOut '' }
elseif ($pyExe) { Add-Result 'Python >= 3.11' 'FAIL' $pyOut 'Install Python 3.11 or newer (python.org, tick "Add to PATH").' }
else { Add-Result 'Python >= 3.11' 'FAIL' 'not found (the Microsoft Store stub does not count)' 'Install Python 3.11 or newer from python.org and tick "Add to PATH".' }

# ---- Disk ---------------------------------------------------------------------
try {
    $drive = (Get-Item $repoRoot).PSDrive
    $freeGb = [math]::Round($drive.Free / 1GB, 1)
    if ($freeGb -ge 60) { Add-Result 'Free disk >= 60 GB' 'PASS' "$freeGb GB free on $($drive.Name):" '' }
    else { Add-Result 'Free disk >= 60 GB' 'FAIL' "$freeGb GB free on $($drive.Name):" 'Free disk space (models, indexes and emulators need at least 60 GB).' }
} catch { Add-Result 'Free disk >= 60 GB' 'FAIL' 'could not read free space' 'Check the drive holding the repo.' }

# ---- RAM (informational) -------------------------------------------------------
try {
    $ramGb = [math]::Round((Get-CimInstance Win32_ComputerSystem).TotalPhysicalMemory / 1GB, 1)
    if ($ramGb -ge 16) { Add-Result 'RAM (Studio + emulator)' 'PASS' "$ramGb GB" '' }
    else { Add-Result 'RAM (Studio + emulator)' 'WARN' "$ramGb GB" 'Android Studio plus an emulator is comfortable at 16 GB or more; expect slowness below that.' }
} catch { Add-Result 'RAM (Studio + emulator)' 'WARN' 'could not read' '' }

# ---- Connected devices ---------------------------------------------------------
if ($adb) {
    $lines = (Invoke-Native $adb @('devices', '-l')) -split "`n" | Select-Object -Skip 1 | Where-Object { $_.Trim() }
    $ready = @($lines | Where-Object { $_ -match '\sdevice\s' })
    $bad = @($lines | Where-Object { $_ -match 'unauthorized|offline' })
    if ($ready.Count -gt 0) {
        $models = ($ready | ForEach-Object { if ($_ -match 'model:(\S+)') { $Matches[1] } else { 'unknown' } }) -join ', '
        Add-Result 'Connected device (adb)' 'PASS' "$($ready.Count) ready: $models" ''
    } elseif ($bad.Count -gt 0) {
        Add-Result 'Connected device (adb)' 'FAIL' 'device listed but unauthorized/offline' 'Unlock the tablet and accept the USB debugging prompt.'
    } else {
        Add-Result 'Connected device (adb)' 'FAIL' 'no device attached' 'Enable Developer options and USB debugging on a tablet and connect it (HG-DEVICE).'
    }
} else { Add-Result 'Connected device (adb)' 'FAIL' 'adb unavailable' 'Install platform-tools first.' }

# ---- Output --------------------------------------------------------------------
$results | Format-Table Check, Status, Detail -AutoSize -Wrap | Out-String -Width 200 | Write-Host
$fails = @($results | Where-Object { $_.Status -eq 'FAIL' })
$warns = @($results | Where-Object { $_.Status -eq 'WARN' })

if (-not $NoReport) {
    $dir = Join-Path $repoRoot 'docs\env'
    New-Item -ItemType Directory -Force $dir | Out-Null
    $sb = New-Object System.Text.StringBuilder
    [void]$sb.AppendLine('# Environment report')
    [void]$sb.AppendLine('')
    [void]$sb.AppendLine("Generated by ``tools/env_check.ps1`` on $(Get-Date -Format 'yyyy-MM-dd HH:mm'). Re-run the script to refresh; do not edit by hand.")
    [void]$sb.AppendLine('')
    [void]$sb.AppendLine("Summary: $($results.Count - $fails.Count - $warns.Count) PASS, $($warns.Count) WARN, $($fails.Count) FAIL.")
    [void]$sb.AppendLine('')
    [void]$sb.AppendLine('| Check | Status | Detail | What the owner must do |')
    [void]$sb.AppendLine('|---|---|---|---|')
    foreach ($r in $results) {
        $d = ($r.Detail -replace '\|', '/') -replace "[\r\n]+", ' '
        $d = $d.Replace($env:USERPROFILE, '%USERPROFILE%')
        $n = ($r.Needed -replace '\|', '/')
        [void]$sb.AppendLine("| $($r.Check) | $($r.Status) | $d | $n |")
    }
    Set-Content -Path (Join-Path $dir 'env_report.md') -Value $sb.ToString() -Encoding UTF8
    Write-Host "Report written to docs/env/env_report.md"
}

if ($fails.Count -gt 0) { Write-Host "$($fails.Count) FAIL" -ForegroundColor Red; exit 1 }
Write-Host 'All required checks passed.' -ForegroundColor Green
exit 0
