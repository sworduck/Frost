$ErrorActionPreference='Stop'
$root=(Get-Location).Path
$version=(Get-Content version.properties -Raw | ConvertFrom-StringData).versionName
if ($version -notmatch '^\d+\.\d+\.\d+$') {throw 'Bad version'}
$stage="$root/build/aurora-$version"
New-Item -ItemType Directory -Force "$stage/src/assets/skins","$stage/output","$root/dist" | Out-Null
Copy-Item aurora/main.cpp,aurora/cover.h,aurora/*.pro,aurora/*.desktop "$stage/src"
Copy-Item aurora/rpm "$stage/src" -Recurse -Force
$spec="$stage/src/rpm/org.snowdial.Frost.spec"
[IO.File]::WriteAllText($spec,([IO.File]::ReadAllText($spec) -replace "`r","" -replace "(?m)^Version: .+$","Version: $version"))
Copy-Item assets/*.ogg,assets/click.wav "$stage/src/assets"
Copy-Item assets/skins/*.png "$stage/src/assets/skins"
foreach ($size in 86,108,128,172) {
    $dir="$stage/src/icons/${size}x$size"
    New-Item -ItemType Directory -Force $dir | Out-Null
    ffmpeg -y -v error -i assets/icon.png -vf "scale=${size}:$size" "$dir/org.snowdial.Frost.png"
    if ($LASTEXITCODE) {exit 1}
}
foreach ($pair in @("linuxX64:x86_64","linuxArm64:aarch64")) {
    $target,$arch=$pair.Split(':')
    New-Item -ItemType Directory -Force "$stage/src/$arch" | Out-Null
    Copy-Item "core/build/bin/$target/releaseShared/libfrost*" "$stage/src/$arch"
}
docker run --rm --cap-add=SYS_ADMIN --security-opt apparmor:unconfined -v "${stage}:/workspace" -w /workspace/src aurora-build-tools:5.2.1.200 apptool build --x64 --arm64
if ($LASTEXITCODE) {exit 1}
foreach ($arch in 'x86_64','aarch64') {
    $package="org.snowdial.Frost-$version-1.$arch.rpm"
    Copy-Item -LiteralPath "$stage/src/RPMS/$package" -Destination "dist/$package"
}
