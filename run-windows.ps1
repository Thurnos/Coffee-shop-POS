[CmdletBinding()]
param([switch]$BuildOnly, [string]$AvdName, [string]$Serial, [string]$JdkPath, [string]$SdkPath)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
& (Join-Path $PSScriptRoot 'prepare-windows.ps1') -JdkPath $JdkPath -SdkPath $SdkPath

Write-Host "`nBuilding debug APK..." -ForegroundColor Cyan
& .\gradlew.bat :app:assembleDebug
if ($LASTEXITCODE -ne 0) { throw 'Android build failed. See Gradle output above.' }
$apk = Join-Path $PSScriptRoot 'app\build\outputs\apk\debug\app-debug.apk'
if (-not (Test-Path -LiteralPath $apk)) { throw 'Gradle finished but the expected APK was not found.' }
Write-Host "APK built: $apk" -ForegroundColor Green
if ($BuildOnly) { return }

$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
$emulator = Join-Path $env:ANDROID_HOME 'emulator\emulator.exe'
& $adb start-server
if ($LASTEXITCODE -ne 0) { throw 'ADB could not start.' }

function ConnectedDevices {
    $lines = & $adb devices
    foreach ($line in $lines) {
        if ($line -match '^([^\s]+)\s+device\s*$') { $Matches[1] }
    }
}
function ListedEmulators {
    $lines = & $adb devices
    foreach ($line in $lines) {
        if ($line -match '^(emulator-\d+)\s+(?:device|offline)\s*$') { $Matches[1] }
    }
}
function EmulatorName([string]$id) {
    try {
        $name = & $adb -s $id emu avd name 2>$null | Select-Object -First 1
        if ($LASTEXITCODE -eq 0 -and $name) { return $name.Trim() }
    } catch { }
    return '' 
}

if ($Serial) {
    if ($Serial -notin @(ConnectedDevices)) { throw "Device $Serial is not connected/authorized. Run adb devices and approve USB debugging if needed." }
} else {
    $running = @(ListedEmulators)
    if ($AvdName) {
        $running = @($running | Where-Object { (EmulatorName $_) -eq $AvdName })
    }
    if ($running.Count -gt 0) {
        $Serial = $running[0]
        Write-Host "Using existing emulator: $Serial"
    } else {
        if (-not (Test-Path -LiteralPath $emulator)) { throw 'Android Emulator not installed. Use Android Studio SDK Manager > SDK Tools.' }
        $avds = @(& $emulator -list-avds | Where-Object { $_ -and $_.Trim() } | ForEach-Object { $_.Trim() })
        if ($LASTEXITCODE -ne 0 -or $avds.Count -eq 0) { throw 'No Android Virtual Device found. Create one in Android Studio > Device Manager, then run again. Your APK has already been built.' }
        if ($AvdName -and $AvdName -notin $avds) { throw "AVD '$AvdName' not found. Available: $($avds -join ', ')" }
        if (-not $AvdName) { $AvdName = $avds[0] }
        Write-Host "Starting emulator: $AvdName" -ForegroundColor Cyan
        Start-Process -FilePath $emulator -ArgumentList @('-avd', ('"{0}"' -f $AvdName)) | Out-Null
        # Wait for the selected AVD, not a random connected phone.
        $deadline = (Get-Date).AddMinutes(5)
        do {
            Start-Sleep -Seconds 3
            foreach ($id in @(ConnectedDevices | Where-Object { $_ -match '^emulator-' })) {
                if ((EmulatorName $id) -eq $AvdName) { $Serial = $id; break }
            }
        } until ($Serial -or (Get-Date) -ge $deadline)
        if (-not $Serial) { throw 'Emulator did not connect to ADB. Open Device Manager and start it manually, then run again.' }
    }
}

Write-Host "Waiting for Android to finish booting: $Serial" -ForegroundColor Cyan
$deadline = (Get-Date).AddMinutes(5)
$booted = $false
do {
    if ($Serial -in @(ConnectedDevices)) {
        try {
            $boot = & $adb -s $Serial shell getprop sys.boot_completed 2>$null
            if ($LASTEXITCODE -eq 0 -and (($boot -join '').Trim() -eq '1')) { $booted = $true; break }
        } catch { }
    }
    Start-Sleep -Seconds 3
} until ((Get-Date) -ge $deadline)
if (-not $booted) { throw 'Android did not finish booting. Check the emulator window and run again.' }

Write-Host "Installing APK on $Serial..." -ForegroundColor Cyan
& $adb -s $Serial install -r $apk
if ($LASTEXITCODE -ne 0) { throw 'APK installation failed. If the existing app has a different signing key, uninstall it manually only if you are okay with losing its local data.' }
$launch = & $adb -s $Serial shell am start -W -n 'com.brewpos.mobile/.MainActivity'
$launchCode = $LASTEXITCODE
$launch | Write-Host
if ($launchCode -ne 0 -or ($launch -match 'Error:|Exception|Status: timeout' )) { throw 'APK installed but launching MainActivity failed. Open Brew POS from the app drawer.' }
Write-Host "Brew POS installed and launch requested successfully on $Serial." -ForegroundColor Green
