#Requires -Version 7.3
param([switch]$Offline)
$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
Set-Location "$PSScriptRoot/.."
$version=(Get-Content version.properties -Raw | ConvertFrom-StringData).versionName
if ($version -notmatch '^\d+\.\d+\.\d+$') {throw 'Bad version'}
$android=$env:ANDROID_HOME ?? "$env:LOCALAPPDATA/Android/Sdk"
$env:ANDROID_HOME=$android
$tools="$android/build-tools/36.0.0"
$keydir=$env:FROST_SIGNING_DIR ?? "$HOME/.android/frost-local"
foreach ($item in 'release.p12','password.txt') {
    if (!(Test-Path "$keydir/$item")) { throw "Missing $item in signing directory" }
}
$tasks=@(':core:jvmTest',':app:lintRelease',':app:assembleRelease',
    ':core:linkReleaseSharedLinuxX64',':core:linkReleaseSharedLinuxArm64')
if($Offline){ $tasks+='--offline' }
& ./gradlew.bat @tasks
if ($LASTEXITCODE) {throw 'Gradle failed'}
& ./aurora/build.ps1
if ($LASTEXITCODE) {throw 'Aurora packaging failed'}
$apk="dist/Frost-$version.apk"
& "$tools/apksigner.bat" sign --ks "$keydir/release.p12" --ks-pass "file:$keydir/password.txt" --out $apk app/build/outputs/apk/release/app-release-unsigned.apk
if ($LASTEXITCODE) {throw 'APK signing failed'}
& "$tools/apksigner.bat" verify --verbose --print-certs $apk
if ($LASTEXITCODE) {throw 'APK verification failed'}
& "$tools/zipalign.exe" -c 4 $apk
python ci/verify.py $apk
$folder="dist/v$version"
New-Item $folder -ItemType Directory -Force | Out-Null
$packages=@($apk,"dist/org.snowdial.Frost-$version-1.aarch64.rpm","dist/org.snowdial.Frost-$version-1.x86_64.rpm")
foreach ($file in $packages) {
    Copy-Item $file $folder -Force
}
$lines=$packages | ForEach-Object { "$((Get-FileHash $_).Hash.ToLowerInvariant())  $(Split-Path $_ -Leaf)" }
($lines -join "`n") + "`n" | Set-Content "$folder/SHA256SUMS.txt" -Encoding ascii -NoNewline
docker run --rm -v "${PWD}/${folder}:/out:ro" -w /out aurora-build-tools:5.2.1.200 sha256sum -c SHA256SUMS.txt
Write-Host "Release prepared in $folder"
