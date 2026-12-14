<#
 JaiPlayer DEV build checks on Windows, run as-is on the laptop (owner rule 2026-12-06: no hand tests). Prints PASS, FAIL or SKIP per check,
 exits 1 when any check failed.
   powershell -ExecutionPolicy Bypass -File scripts\windows\jp-checks.ps1 -Msi <new .msi> [-PreviousMsi <older .msi>] [-Media <a short video file>]
 Run it from a normal (non-elevated) window when the msi installs per user. If it must run elevated, the app starts elevated too (the script
 prints a NOTE on every launch), which is not a true user launch.
 Needs the DEV .msi (its app reports its state to the file named by JAIPLAYER_STATE_FILE, a DEV-only hook, StateReport.kt).
 Checks: JP-019 (the new DEV build installs over the older one, one entry, exit code 0, not 1638), launch, JP-026 (a missing path on the
 command line gives the "can't be found" state), JP-025 (a non-media file gives "can't play" within 12 s and the screen stays Home),
 JP-027 (a valid file opened by a second launch closes that message), JP-024 and the window minimum are covered by unit tests (SKIP here).
#>
param([Parameter(Mandatory)][string]$Msi, [string]$PreviousMsi, [string]$Media, [string]$Work = (Join-Path $env:TEMP 'jp-checks'), [string]$RunId = 'manual', [string]$StatusFile = (Join-Path $Work 'status.txt'))
$ErrorActionPreference = 'Stop'
$failed = 0

$lines = New-Object System.Collections.Generic.List[string]
function Log($line) { Write-Host $line; $script:lines.Add([string]$line) }
function Write-Status {
    # The run-bound final status line (AST-008): all log lines first, then {"runId":"...","result":"PASS|FAIL"} as the LAST line. The whole file is
    # written to <path>.tmp and moved into place as the last action, so a reader never sees a half-written file.
    $result = if ($script:failed -gt 0) { 'FAIL' } else { 'PASS' }
    $final = [ordered]@{ runId = $RunId; result = $result } | ConvertTo-Json -Compress
    $all = @($script:lines) + $final
    $tmp = "$StatusFile.tmp"
    New-Item -ItemType Directory -Force (Split-Path -Parent $StatusFile) | Out-Null
    [IO.File]::WriteAllLines($tmp, [string[]]$all, (New-Object Text.UTF8Encoding($true)))
    Move-Item -LiteralPath $tmp -Destination $StatusFile -Force
}
function Check($name, [scriptblock]$body) {
    try { $ok = & $body; if ($ok -eq $true) { Log "PASS  $name" } else { Log "FAIL  $name  ($ok)"; $script:failed++ } }
    catch { Log "FAIL  $name  ($($_.Exception.Message))"; $script:failed++ }
}
function Skip($name, $why) { Log "SKIP  $name  ($why)" }
try {
New-Item -ItemType Directory -Force $Work | Out-Null
$elevated = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
$Msi = (Resolve-Path $Msi).Path

function Install($file, $label) {
    $log = Join-Path $Work "$label.log"
    $p = Start-Process msiexec.exe -ArgumentList "/i `"$file`" /qn /norestart /l*v `"$log`"" -Wait -PassThru
    return $p.ExitCode
}
function Entries { @(Get-ItemProperty 'HKLM:\Software\Microsoft\Windows\CurrentVersion\Uninstall\*', 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\*' -ErrorAction SilentlyContinue | Where-Object { $_.DisplayName -like 'KS JaiPlayer DEV*' }) }
function StopApp { Get-Process -Name 'KS JaiPlayer DEV' -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue; Start-Sleep -Milliseconds 800 }

StopApp
if ($PreviousMsi) {
    Check 'JP-019 older DEV build installs' { $c = Install (Resolve-Path $PreviousMsi).Path 'previous'; if ($c -eq 0) { $true } else { "msiexec exit $c" } }
}
Check 'JP-019 the new DEV build installs over the installed one (exit 0, never 1638)' { $c = Install $Msi 'new'; if ($c -eq 0) { $true } else { "msiexec exit $c, see $Work\new.log" } }
Check 'JP-019 exactly one KS JaiPlayer DEV entry in Apps and features' { $n = @(Entries).Count; if ($n -eq 1) { $true } else { "$n entries" } }

$exe = @("$env:ProgramFiles", "${env:ProgramFiles(x86)}", "$env:LOCALAPPDATA\Programs", "$env:LOCALAPPDATA") |
    ForEach-Object { Get-ChildItem -Path $_ -Filter 'KS JaiPlayer DEV.exe' -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1 } | Select-Object -First 1
if (-not $exe) { throw 'find the installed KS JaiPlayer DEV.exe' }

$state = Join-Path $Work 'state.json'
function Launch([string[]]$arguments) {
    Remove-Item $state -ErrorAction SilentlyContinue
    $env:JAIPLAYER_STATE_FILE = $state
    if ($script:elevated) { Log 'NOTE  the script is elevated, so the app starts elevated too; run it from a normal window after the install step for a true user launch' }
    # Paths with spaces are quoted; no argument list at all when there is nothing to pass (PowerShell 5.1 refuses an empty one).
    $quoted = @($arguments | Where-Object { $_ } | ForEach-Object { '"' + $_ + '"' })
    if ($quoted.Count -gt 0) { Start-Process -FilePath $exe.FullName -ArgumentList $quoted | Out-Null }
    else { Start-Process -FilePath $exe.FullName | Out-Null }
}
function State { if (Test-Path $state) { try { Get-Content $state -Raw | ConvertFrom-Json } catch { $null } } }
function Until($seconds, [scriptblock]$condition) {
    $end = (Get-Date).AddSeconds($seconds)
    while ((Get-Date) -lt $end) { $s = State; if ($s -and (& $condition $s)) { return $s }; Start-Sleep -Milliseconds 300 }
    return $null
}

StopApp
Launch @()
Check 'launch: the app starts and reports Home' { $s = Until 30 { param($s) $s.screen -eq 'Home' }; if ($s) { $true } else { 'no Home state in 30 s' } }
StopApp

Launch @((Join-Path $Work 'no-such-file.mkv'))
Check "JP-026 a missing command-line path says it can't be found and the app stays on Home" {
    $s = Until 30 { param($s) $s.openProblem -eq 'NotFound' }
    if ($s -and $s.screen -eq 'Home' -and $s.openProblemName -like '*no-such-file*') { $true } else { 'state: ' + ($s | ConvertTo-Json -Compress) }
}
StopApp

$text = Join-Path $Work 'SHA256SUMS'; Set-Content $text 'abc  file' -Encoding ASCII
Launch @($text)
Check "JP-025 a non-media file gives Can't play within 12 s and the screen stays Home" {
    $s = Until 12 { param($s) $s.openProblem -eq 'CannotPlay' }
    if ($s -and $s.screen -eq 'Home') { $true } else { 'state: ' + ($s | ConvertTo-Json -Compress) }
}
if ($Media) {
    $Media = (Resolve-Path $Media).Path
    # The dialog is up: a second launch opens a valid file in the running window.
    Launch @($Media)
    Check "JP-027 a valid file opened by a second launch closes the Can't play message and plays" {
        $s = Until 25 { param($s) $s.screen -eq 'Player' -and -not $s.openProblem }
        if ($s) { $true } else { 'state: ' + ((State) | ConvertTo-Json -Compress) }
    }
} else { Skip 'JP-027 second launch with a valid file' 'pass -Media <a short video file>' }
StopApp
Skip 'JP-024 Check for updates answer visible at 600x450' 'unit-tested in CheckForUpdatesTest; no UI driver on Windows yet'
Skip 'minimum window 480x360 dp at every scale' 'unit-tested in FullScreenMemoryTest'
Remove-Item Env:JAIPLAYER_STATE_FILE -ErrorAction SilentlyContinue
Log "jp-checks: $failed failed"
}
catch { Log "FAIL  the checks stopped early ($($_.Exception.Message))"; $failed++ }
finally { Write-Status }
exit $(if ($failed -gt 0) { 1 } else { 0 })
