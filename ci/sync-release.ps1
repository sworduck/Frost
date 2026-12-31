# Mirror a published GitHub release into the project. Never copy signing material.
#Requires -Version 7.3
$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
Set-Location "$PSScriptRoot/.."
$version=(Get-Content version.properties -Raw | ConvertFrom-StringData).versionName
if($version -notmatch '^\d+\.\d+\.\d+$'){throw 'Invalid version'}
$tag="v$version"
$gh=if (Test-Path .git/frost-tools/gh.exe) {(Resolve-Path .git/frost-tools/gh.exe).Path} else {'gh'}
$info=& $gh release view $tag --json assets,isDraft | ConvertFrom-Json
if ($info.isDraft) {throw 'Expected a published release'}
$files=@("Frost-$version.apk","org.snowdial.Frost-$version-1.aarch64.rpm","org.snowdial.Frost-$version-1.x86_64.rpm","SHA256SUMS.txt")
$stage="build/verified-$tag"
New-Item $stage -ItemType Directory -Force | Out-Null
foreach ($file in $files) {
    $expected=($info.assets | Where-Object name -eq $file).digest
    if ($expected -notmatch '^sha256:[0-9a-f]{64}$') {throw "Missing checksum for $file"}
    $local="dist/$tag/$file"
    if ((Test-Path $local) -and "sha256:$((Get-FileHash $local).Hash)" -eq $expected) {
        Copy-Item $local "$stage/$file" -Force
    } else {
        & $gh release download $tag --pattern $file --dir $stage --clobber
    }
    if ("sha256:$((Get-FileHash "$stage/$file").Hash)" -ne $expected) { throw "Mismatch for $file" }
    Write-Host "Verified $file"
}
New-Item release -ItemType Directory -Force | Out-Null
foreach ($file in $files) { Copy-Item "$stage/$file" "release/$file" -Force }
