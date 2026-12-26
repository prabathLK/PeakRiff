param(
    [Parameter(Mandatory = $true)][string]$MsiPath,
    [Parameter(Mandatory = $true)][string]$DialogBmp,
    [Parameter(Mandatory = $true)][string]$BannerBmp
)
$ErrorActionPreference = 'Stop'

$msiFull = (Resolve-Path $MsiPath).Path
$dlgFull = (Resolve-Path $DialogBmp).Path
$banFull = (Resolve-Path $BannerBmp).Path

$installer = New-Object -ComObject WindowsInstaller.Installer
# msiOpenDatabaseModeTransact = 1
$db = $installer.GetType().InvokeMember('OpenDatabase', 'InvokeMethod', $null, $installer, @($msiFull, 1))
try {
    function Set-BinaryStream([string]$name, [string]$filePath) {
        $view = $db.GetType().InvokeMember('OpenView', 'InvokeMethod', $null, $db, @("UPDATE Binary SET Data = ? WHERE Name = '$name'"))
        $rec = $installer.GetType().InvokeMember('CreateRecord', 'InvokeMethod', $null, $installer, @(1))
        $rec.GetType().InvokeMember('SetStream', 'InvokeMethod', $null, $rec, @(1, $filePath))
        $view.GetType().InvokeMember('Execute', 'InvokeMethod', $null, $view, @($rec))
        $view.GetType().InvokeMember('Close', 'InvokeMethod', $null, $view, $null)
        Write-Host "Updated MSI Binary[$name] from $filePath"
    }

    Set-BinaryStream 'WixUI_Bmp_Dialog' $dlgFull
    Set-BinaryStream 'WixUI_Bmp_Banner' $banFull
    $db.GetType().InvokeMember('Commit', 'InvokeMethod', $null, $db, $null)
    Write-Host "Committed branded MSI successfully: $msiFull"
} finally {
    [void][System.Runtime.InteropServices.Marshal]::ReleaseComObject($db)
    [void][System.Runtime.InteropServices.Marshal]::ReleaseComObject($installer)
    [GC]::Collect()
    [GC]::WaitForPendingFinalizers()
}
