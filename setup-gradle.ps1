$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$jar = Join-Path $PSScriptRoot 'gradle\wrapper\gradle-wrapper.jar'
$expected = '81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f'
if ((Test-Path $jar) -and ((Get-FileHash $jar -Algorithm SHA256).Hash.ToLowerInvariant() -eq $expected)) { Write-Host 'Gradle wrapper verified.'; exit 0 }
# Reuse the previous project wrapper on this PC if its official hash matches.
$oldJar = Join-Path $HOME 'Downloads\BrewPOS-Mobile\BrewPOS-Mobile\gradle\wrapper\gradle-wrapper.jar'
if ((Test-Path -LiteralPath $oldJar) -and ((Get-FileHash -LiteralPath $oldJar -Algorithm SHA256).Hash.ToLowerInvariant() -eq $expected)) {
    Copy-Item -LiteralPath $oldJar -Destination $jar -Force
    Write-Host 'Reused verified Gradle wrapper from previous project.'
    exit 0
}
$tmp = "$jar.download"
try {
    try { Invoke-WebRequest -UseBasicParsing -Uri 'https://raw.githubusercontent.com/gradle/gradle/v8.13.0/gradle/wrapper/gradle-wrapper.jar' -OutFile $tmp }
    catch { Invoke-WebRequest -UseBasicParsing -Uri 'https://services.gradle.org/distributions/gradle-8.13-wrapper.jar' -OutFile $tmp }
    if ((Get-FileHash $tmp -Algorithm SHA256).Hash.ToLowerInvariant() -ne $expected) { throw 'Gradle wrapper checksum mismatch.' }
    Move-Item -Force $tmp $jar
    Write-Host 'Gradle wrapper verified. You can now open this project in Android Studio.'
} finally { if (Test-Path $tmp) { Remove-Item $tmp -Force } }
