# Run from the repository root with Docker Desktop, ffmpeg and the Aurora SDK installed.
$ErrorActionPreference = 'Stop'
& C:\AuroraOS\bin\sfdk.exe emulator start --headless
if ($LASTEXITCODE) {exit 1}
.\gradlew.bat :core:linkReleaseSharedLinuxX64
if ($LASTEXITCODE) {exit 1}
New-Item -ItemType Directory -Force build | Out-Null
ffmpeg -v error -f lavfi -i anullsrc=r=44100:cl=mono -t 4 -y build/silence.wav
if ($LASTEXITCODE) {exit 1}
$opts=@('-i','C:\AuroraOS\vmshare\ssh\private_keys\sdk','-o','UserKnownHostsFile=build/aurora_hosts','-o','StrictHostKeyChecking=accept-new','-o','BatchMode=yes','-o','ConnectTimeout=6'); $dest='defaultuser@127.0.0.1'; ssh @opts -p 2223 $dest 'mkdir -p ~/frost-probe'
if ($LASTEXITCODE) {exit 1}
docker run --rm -v "${PWD}:/src:ro" -v "${PWD}/build:/out" -w /src aurora-build-tools:5.2.1.200 sh -ec 'dir=core/build/bin/linuxX64/releaseShared; g++ -std=c++14 -fPIC aurora/probe/main.cpp -I$dir -L$dir -lfrost $(pkg-config --cflags --libs Qt5Quick Qt5Multimedia) -o /out/probe'
if ($LASTEXITCODE) {exit 1}
scp -O @opts -P 2223 build/probe build/silence.wav core/build/bin/linuxX64/releaseShared/libfrost.so aurora/probe/Probe.qml "${dest}:frost-probe/"
if ($LASTEXITCODE) {exit 1}
ssh @opts -p 2223 $dest 'cd frost-probe && chmod +x probe && LD_LIBRARY_PATH=. ./probe'
if ($LASTEXITCODE) {exit 1}
scp -O @opts -P 2223 "${dest}:frost-probe/probe.png" build/probe.png
exit $LASTEXITCODE
