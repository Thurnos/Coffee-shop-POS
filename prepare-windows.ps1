# Run from the project directory; does not change Windows global environment.
[CmdletBinding()]
param([string]$JdkPath, [string]$SdkPath)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot

function Is-Jdk21([string]$path) {
    if (-not $path) { return $false }
    if (-not (Test-Path -LiteralPath (Join-Path $path 'bin\java.exe'))) { return $false }
    if (-not (Test-Path -LiteralPath (Join-Path $path 'bin\javac.exe'))) { return $false }
    $release = Join-Path $path 'release'
    if (-not (Test-Path -LiteralPath $release)) { return $false }
    return ((Get-Content -LiteralPath $release -Raw) -match '(?m)^JAVA_VERSION="21(?:\.|"|-)')
}

$candidates = @($JdkPath, $env:JAVA_HOME, (Join-Path $HOME '.jdks\openjdk-21.0.2'))
$roots = @((Join-Path $HOME '.jdks'), (Join-Path $HOME '.gradle\jdks'))
if ($env:ProgramFiles) {
    $roots += @((Join-Path $env:ProgramFiles 'Java'), (Join-Path $env:ProgramFiles 'Eclipse Adoptium'), (Join-Path $env:ProgramFiles 'Microsoft'), (Join-Path $env:ProgramFiles 'Amazon Corretto'))
    $candidates += (Join-Path $env:ProgramFiles 'Android\Android Studio\jbr')
}
foreach ($root in $roots) {
    if (Test-Path -LiteralPath $root) {
        $candidates += @(Get-ChildItem -LiteralPath $root -Directory -ErrorAction SilentlyContinue | Select-Object -ExpandProperty FullName)
    }
}
if ($JdkPath -and -not (Is-Jdk21 $JdkPath)) { throw "Not a Java 21 JDK: $JdkPath" }
$jdk = $candidates | Where-Object { Is-Jdk21 $_ } | Select-Object -First 1
if (-not $jdk) { throw 'Java 21 JDK not found. Install JDK 21 or pass -JdkPath "C:\path\to\jdk-21". Do not select Java 25.' }
$jdk = (Resolve-Path -LiteralPath $jdk).Path

$sdkCandidates = @($SdkPath, $env:ANDROID_HOME, $env:ANDROID_SDK_ROOT, [Environment]::GetEnvironmentVariable('ANDROID_HOME','User'), [Environment]::GetEnvironmentVariable('ANDROID_SDK_ROOT','User'), (Join-Path $env:LOCALAPPDATA 'Android\Sdk'))
# A running emulator/ADB reveals the actual SDK even when it lives on another drive.
foreach ($proc in @(Get-Process adb,emulator -ErrorAction SilentlyContinue)) {
    try { if ($proc.Path) { $sdkCandidates += (Split-Path (Split-Path $proc.Path -Parent) -Parent) } } catch { }
}
$adbCommand = Get-Command adb.exe -ErrorAction SilentlyContinue
if ($adbCommand) { $sdkCandidates += (Split-Path (Split-Path $adbCommand.Source -Parent) -Parent) }
# Recover the SDK location from existing Brew POS projects in Downloads.
$downloads = Join-Path $HOME 'Downloads'
if (Test-Path -LiteralPath $downloads) {
    foreach ($folder in @(Get-ChildItem -LiteralPath $downloads -Directory -Filter 'BrewPOS*' -ErrorAction SilentlyContinue)) {
        foreach ($candidate in @($folder.FullName) + @(Get-ChildItem -LiteralPath $folder.FullName -Directory -ErrorAction SilentlyContinue | Select-Object -ExpandProperty FullName)) {
            $props = Join-Path $candidate 'local.properties'
            if (Test-Path -LiteralPath $props) {
                $line = Get-Content -LiteralPath $props | Where-Object { $_ -match '^sdk\.dir=' } | Select-Object -First 1
                if ($line) { $sdkCandidates += ($line.Substring(8).Replace('\:', ':').Replace('\\', '\')) }
            }
        }
    }
}
if (Test-Path -LiteralPath 'local.properties') {
    $line = Get-Content -LiteralPath 'local.properties' | Where-Object { $_ -match '^sdk\.dir=' } | Select-Object -First 1
    if ($line) { $sdkCandidates += ($line.Substring(8).Replace('\:', ':').Replace('\\', '\')) }
}
if ($SdkPath -and -not (Test-Path -LiteralPath (Join-Path $SdkPath 'platform-tools\adb.exe'))) { throw "Android SDK or Platform-Tools not found: $SdkPath" }
$sdk = $sdkCandidates | Where-Object { $_ -and (Test-Path -LiteralPath (Join-Path $_ 'platform-tools\adb.exe')) } | Select-Object -First 1
if (-not $sdk) {
    Write-Host 'Open Android Studio > Tools > SDK Manager and copy Android SDK Location.' -ForegroundColor Yellow
    $entered = (Read-Host 'Paste Android SDK Location (without quotes)').Trim().Trim('"')
    if ($entered -and (Test-Path -LiteralPath (Join-Path $entered 'platform-tools\adb.exe'))) { $sdk = $entered }
    else { throw 'Invalid SDK path or missing Android SDK Platform-Tools.' }
}
$sdk = (Resolve-Path -LiteralPath $sdk).Path
if (-not (Test-Path -LiteralPath (Join-Path $sdk 'platforms\android-36\android.jar'))) { throw 'Install Android SDK Platform 36 in Android Studio > SDK Manager > SDK Platforms, then run again. An API 37 emulator can still run this application.' }

# Java properties use forward slashes; escape non-ASCII characters if needed.
function PropertyPath([string]$path) {
    $path = $path.Replace('\','/')
    return [regex]::Replace($path, '[^\x20-\x7E]', { param($m) '\u{0:x4}' -f [int][char]$m.Value })
}
New-Item -ItemType Directory -Force -Path '.gradle' | Out-Null
Set-Content -LiteralPath '.gradle\config.properties' -Value ('java.home=' + (PropertyPath $jdk)) -Encoding ASCII
Set-Content -LiteralPath 'local.properties' -Value ('sdk.dir=' + (PropertyPath $sdk)) -Encoding ASCII
# A plain local path file for gradlew.bat. This is intentionally not committed.
Set-Content -LiteralPath '.gradle\jdk-home.txt' -Value $jdk -Encoding Default
$env:JAVA_HOME = $jdk
$env:ANDROID_HOME = $sdk
$env:ANDROID_SDK_ROOT = $sdk
$env:Path = "$jdk\bin;$sdk\platform-tools;$env:Path"
Write-Host "Java 21: $jdk" -ForegroundColor Green
Write-Host "Android SDK: $sdk" -ForegroundColor Green

# Separate process because the original wrapper installer uses exit.
& powershell.exe -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'setup-gradle.ps1')
if ($LASTEXITCODE -ne 0) { throw 'Gradle wrapper setup failed. See preceding error.' }
