<#
 DEV builds install over each other (JP-019). jpackage's .msi detects an older build of the same product by its
 UpgradeCode, but a build of the same ProductVersion (every DEV build of one version, 1.16.1) matches neither the upgrade
 row nor the downgrade row, so Windows Installer stops with error 1638 ("another version of this product is already
 installed"). This sets the "maximum version included" flag (256) on the upgrade-detection rows of a DEV .msi, so the
 newer build replaces the older one of the same version. Never run on a production .msi: there a same-version install
 stays refused.
 The upgrade row alone is not enough: jpackage derives the ProductCode from the name and the version, so two DEV builds
 of one version share it, and Windows Installer then sees "this product is installed" (1638, maintenance mode) before
 the upgrade table is consulted. So a DEV .msi also gets a fresh random ProductCode and PackageCode per build; the
 UpgradeCode stays fixed, so the older DEV install is found and RemoveExistingProducts replaces it.
 Usage:  msi-dev-upgrade.ps1 -Msi file.msi           sets the flag and the new codes (running again changes nothing)
         msi-dev-upgrade.ps1 -Msi file.msi -Check   exits 1 unless every detection row has the flag and the
                                                    ProductCode differs from jpackage's deterministic one
#>
param([Parameter(Mandatory)][string]$Msi, [switch]$Check)
$ErrorActionPreference = 'Stop'
$Msi = (Resolve-Path $Msi).Path
$installer = New-Object -ComObject WindowsInstaller.Installer
function Invoke($obj, $name, $kind, $args_) { $obj.GetType().InvokeMember($name, $kind, $null, $obj, $args_) }
$db = Invoke $installer 'OpenDatabase' 'InvokeMethod' @($Msi, $(if ($Check) { 0 } else { 1 }))
function Scalar($sql) { $r = @(Rows $sql 1); if ($r.Count -eq 0) { $null } else { $r[0][0] } }
function Rows($sql, $columns) {
    $view = Invoke $db 'OpenView' 'InvokeMethod' @($sql)
    Invoke $view 'Execute' 'InvokeMethod' $null | Out-Null
    while ($true) {
        $rec = Invoke $view 'Fetch' 'InvokeMethod' $null
        if (-not $rec) { break }
        , @(for ($c = 1; $c -le $columns; $c++) { Invoke $rec 'StringData' 'GetProperty' @([int]$c) })
    }
    Invoke $view 'Close' 'InvokeMethod' $null | Out-Null
}
$select = "SELECT ``UpgradeCode``,``VersionMin``,``VersionMax``,``Attributes``,``ActionProperty`` FROM ``Upgrade``"
$rows = @(Rows $select 5)
# The rows that find an older build to replace: not the ones that only detect a newer one (OnlyDetect = 2).
$upgrading = @($rows | Where-Object { (([int]$_[3]) -band 2) -eq 0 })
if ($upgrading.Count -eq 0) { throw "The .msi has no upgrade row to change: $($rows | ForEach-Object { $_ -join '|' })" }
if ($Check) {
    $bad = @($upgrading | Where-Object { (([int]$_[3]) -band 256) -eq 0 })
    if ($bad) { $bad | ForEach-Object { Write-Error "Upgrade row without the same-version flag: $($_ -join '|')" }; exit 1 }
    $product = Scalar "SELECT ``Value`` FROM ``Property`` WHERE ``Property``='ProductCode'"
    $original = Scalar "SELECT ``Value`` FROM ``Property`` WHERE ``Property``='KsJpackageProductCode'"
    if (-not $original) { Write-Error "The ProductCode was never replaced (no KsJpackageProductCode): two DEV builds of one version would give 1638"; exit 1 }
    if ($product -eq $original) { Write-Error "ProductCode $product is still jpackage's deterministic one"; exit 1 }
    $pkg = Invoke (Invoke $db 'SummaryInformation' 'GetProperty' @([int]0)) 'Property' 'GetProperty' @([int]9)
    if ($pkg -eq $product -or $pkg -notmatch '^\{[0-9A-F-]{36}\}$') { Write-Error "PackageCode is not fresh: $pkg"; exit 1 }
    Write-Host "DEV upgrade: a build of the same version replaces the older one ($($upgrading.Count) row), fresh ProductCode $product"
    exit 0
}
# Attributes is part of the Upgrade table's primary key, so UPDATE and Modify are refused: each row is deleted by SQL
# and inserted again with the flag.
$view = Invoke $db 'OpenView' 'InvokeMethod' @("SELECT * FROM ``Upgrade``")
Invoke $view 'Execute' 'InvokeMethod' $null | Out-Null
$all = @()
while ($true) {
    $rec = Invoke $view 'Fetch' 'InvokeMethod' $null
    if (-not $rec) { break }
    $all += , @{
        Code = Invoke $rec 'StringData' 'GetProperty' @([int]1)
        Min = Invoke $rec 'StringData' 'GetProperty' @([int]2)
        Max = Invoke $rec 'StringData' 'GetProperty' @([int]3)
        Language = Invoke $rec 'StringData' 'GetProperty' @([int]4)
        Attributes = [int](Invoke $rec 'IntegerData' 'GetProperty' @([int]5))
        Remove = Invoke $rec 'StringData' 'GetProperty' @([int]6)
        Action = Invoke $rec 'StringData' 'GetProperty' @([int]7)
    }
}
Invoke $view 'Close' 'InvokeMethod' $null | Out-Null
function Literal($text) { if ([string]::IsNullOrEmpty($text)) { 'NULL' } else { "'" + $text.Replace("'", "''") + "'" } }
function Run($sql) {
    $v = Invoke $db 'OpenView' 'InvokeMethod' @($sql)
    Invoke $v 'Execute' 'InvokeMethod' $null | Out-Null
    Invoke $v 'Close' 'InvokeMethod' $null | Out-Null
}
foreach ($r in $all) {
    if (($r.Attributes -band 2) -ne 0 -or ($r.Attributes -band 256) -ne 0) { continue }
    Run "DELETE FROM ``Upgrade`` WHERE ``UpgradeCode``=$(Literal $r.Code) AND ``ActionProperty``=$(Literal $r.Action)"
    Run ("INSERT INTO ``Upgrade`` (``UpgradeCode``,``VersionMin``,``VersionMax``,``Language``,``Attributes``,``Remove``,``ActionProperty``) VALUES (" +
        "$(Literal $r.Code),$(Literal $r.Min),$(Literal $r.Max),$(Literal $r.Language),$($r.Attributes -bor 256),$(Literal $r.Remove),$(Literal $r.Action))")
}
# A fresh ProductCode and PackageCode per build (once: the original code is kept as proof and as the guard).
if (-not (Scalar "SELECT ``Value`` FROM ``Property`` WHERE ``Property``='KsJpackageProductCode'")) {
    $old = Scalar "SELECT ``Value`` FROM ``Property`` WHERE ``Property``='ProductCode'"
    $new = '{' + [guid]::NewGuid().ToString().ToUpper() + '}'
    Run "UPDATE ``Property`` SET ``Value``='$new' WHERE ``Property``='ProductCode'"
    Run "INSERT INTO ``Property`` (``Property``,``Value``) VALUES ('KsJpackageProductCode','$old')"
    $summary = Invoke $db 'SummaryInformation' 'GetProperty' @([int]20)
    Invoke $summary 'Property' 'SetProperty' @([int]9, ('{' + [guid]::NewGuid().ToString().ToUpper() + '}'))
    Invoke $summary 'Persist' 'InvokeMethod' $null | Out-Null
    $summary = $null
}
Invoke $db 'Commit' 'InvokeMethod' $null | Out-Null
# (The build runs -Check in a separate PowerShell: this process must exit to free the file.)
# Let go of the database now: the -Check run in the same PowerShell would find the file still open.
$db = $null; $view = $null; $rec = $null; $all = $null; $installer = $null
[GC]::Collect(); [GC]::WaitForPendingFinalizers()
Write-Host "Same-version DEV upgrade enabled in $Msi"
