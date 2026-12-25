param([string]$Serial)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$adb = if ($env:XQ_SDK) { Join-Path $env:XQ_SDK 'platform-tools\adb.exe' } else { 'D:\Android\SDK\platform-tools\adb.exe' }
$version=(Get-Content VERSION -Raw).Trim()
$apk=Join-Path $PSScriptRoot "dist\XQRun-$version.apk"
if (!(Test-Path -LiteralPath $apk)) { throw 'Build first with python build.py' }
$devices = & $adb devices
if ($LASTEXITCODE) { throw 'Cannot start ADB' }
$ids=@($devices | Where-Object {$_ -match '^\S+\s+device\s*$'} | ForEach-Object {($_ -split '\s+')[0]})
if (!$Serial -and $ids.Count -eq 1) { $Serial=$ids[0] }
if (!$Serial -or $ids -notcontains $Serial) { throw 'Connect exactly one authorized phone or pass -Serial DEVICE_ID' }
& $adb -s $Serial install --no-incremental -r $apk
if ($LASTEXITCODE) { throw 'Install failed. No uninstall attempted.' }
& $adb -s $Serial shell am start -W -n local.xq.run/.Main
if ($LASTEXITCODE) { throw 'Launch failed' }
