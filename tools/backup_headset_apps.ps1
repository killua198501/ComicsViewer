param(
    [string]$Serial = 'PB3210MGL8210089B',
    [string]$Destination = 'F:\HeadsetAppBackup_20261229_2005'
)

# Windows PowerShell turns native adb progress on stderr into non-terminating
# ErrorRecords when redirected. Keep continuing and check $LASTEXITCODE explicitly.
$ErrorActionPreference = 'Continue'
$adb = 'C:\Users\10857\AppData\Local\Android\Sdk\platform-tools\adb.exe'
$packages = @(
    'com.baifan.port.azs2v1',
    'com.baifan.port.lnvr',
    'com.baifan.port.jade8'
)

New-Item -ItemType Directory -Force -Path $Destination | Out-Null
$log = Join-Path $Destination 'backup.log'
'HEADLESS READ-ONLY INSTALL-PACKAGE BACKUP' | Out-File -Encoding utf8 $log
Add-Content -Encoding utf8 $log "Started: $(Get-Date -Format o)"
Add-Content -Encoding utf8 $log "Device: $Serial"
Add-Content -Encoding utf8 $log "Destination: $Destination"

$manifest = @("Type`tPackage`tFile`tBytes`tSHA256")
foreach ($package in $packages) {
    $apkDir = Join-Path $Destination "APK\$package"
    $obbDir = Join-Path $Destination "OBB\$package"
    $obbParent = Join-Path $Destination 'OBB'
    New-Item -ItemType Directory -Force -Path $apkDir, $obbParent | Out-Null

    Add-Content -Encoding utf8 $log "`n=== $package ==="
    $paths = @(& $adb -s $Serial shell pm path $package 2>&1)
    $apkPaths = @($paths | ForEach-Object { "$_".Trim() } | Where-Object { $_ -like 'package:*' } | ForEach-Object { $_ -replace '^package:', '' })
    if ($apkPaths.Count -eq 0) { throw "No APK path for $package. pm path output: $($paths -join ' | ')" }
    Add-Content -Encoding utf8 $log "pm path: $($apkPaths -join ', ')"
    Add-Content -Encoding utf8 $log "APK count: $($apkPaths.Count)"

    foreach ($remote in $apkPaths) {
        $name = Split-Path -Leaf $remote
        $local = Join-Path $apkDir $name
        $remoteSize = [int64]((& $adb -s $Serial shell "stat -c %s '$remote'" 2>$null | Select-Object -Last 1).ToString().Trim())
        $alreadyComplete = (Test-Path $local) -and ((Get-Item $local).Length -eq $remoteSize)
        if (-not $alreadyComplete) {
            Add-Content -Encoding utf8 $log "PULL APK $remote -> $local (remote bytes: $remoteSize)"
            & $adb -s $Serial pull -a $remote $local *>&1 | Out-File -Append -Encoding utf8 $log
            if ($LASTEXITCODE -ne 0 -or -not (Test-Path $local)) { throw "APK pull failed: $package $remote exit=$LASTEXITCODE" }
            $info = Get-Item $local
            if ($info.Length -ne $remoteSize) { throw "APK size mismatch: $package local=$($info.Length) remote=$remoteSize" }
        } else {
            Add-Content -Encoding utf8 $log "APK already copied, verified size: $local ($remoteSize bytes)"
        }
        $info = Get-Item $local
        $sha = (Get-FileHash -Algorithm SHA256 -Path $local).Hash
        $manifest += "APK`t$package`t$name`t$($info.Length)`t$sha"
    }

    $remoteObb = "/sdcard/Android/obb/$package"
    $exists = (& $adb -s $Serial shell "if [ -d '$remoteObb' ]; then echo YES; else echo NO; fi" 2>&1 | Select-Object -Last 1).ToString().Trim()
    Add-Content -Encoding utf8 $log "Remote OBB exists: $exists"
    if ($exists -eq 'YES') {
        $obsFiles = @(& $adb -s $Serial shell "ls -1A '$remoteObb'" 2>&1)
        $relevant = @($obsFiles | Where-Object { "$_".Trim() -and "$_".Trim() -ne 'NO' })
        Add-Content -Encoding utf8 $log "Remote OBB top-level entries: $($relevant.Count)"
        Add-Content -Encoding utf8 $log "PULL OBB DIRECTORY $remoteObb -> $obbDir (adb creates package subfolder)"
        & $adb -s $Serial pull -a $remoteObb $obbParent *>&1 | Out-File -Append -Encoding utf8 $log
        if ($LASTEXITCODE -ne 0 -or -not (Test-Path $obbDir)) { throw "OBB pull failed: $package exit=$LASTEXITCODE" }
    }
}

Add-Content -Encoding utf8 $log "`n=== CHECKSUMS (local, SHA-256) ==="
$manifest | Out-File -Encoding utf8 (Join-Path $Destination 'manifest.tsv')
foreach ($line in $manifest) { Add-Content -Encoding utf8 $log $line }
$allFiles = @(Get-ChildItem -File -Recurse -Path (Join-Path $Destination 'OBB'))
$total = ($allFiles | Measure-Object -Property Length -Sum).Sum
Add-Content -Encoding utf8 $log "OBB file count: $($allFiles.Count)"
Add-Content -Encoding utf8 $log "OBB total bytes: $total"
Add-Content -Encoding utf8 $log "Finished: $(Get-Date -Format o)"
Write-Output "BACKUP_OK files=$($allFiles.Count) obbBytes=$total destination=$Destination"
