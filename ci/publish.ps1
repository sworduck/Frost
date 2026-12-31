#Requires -Version 7.3
# Run only from a trusted checkout. Builds and delivers Android + both Aurora RPMs.
param([switch]$Publish,[switch]$Offline)
$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
Set-Location "$PSScriptRoot/.."
$version=(Get-Content version.properties -Raw | ConvertFrom-StringData).versionName
$tag="v$version"
$gh=if (Test-Path .git/frost-tools/gh.exe) {(Resolve-Path .git/frost-tools/gh.exe).Path} else {'gh'}
$head=git rev-parse HEAD
if (git status --porcelain) {throw 'Commit changes before publishing'}
$repo=& $gh repo view --json nameWithOwner -q .nameWithOwner
function Confirm-FrostHead {
    $sha=& $gh api "repos/$repo/commits/main" --jq .sha
    if ($sha -ne $head) {throw 'Expected origin/main at local HEAD'}
}
Confirm-FrostHead
& ./ci/build.ps1 -Offline:$Offline
if($LASTEXITCODE) {throw 'Build failed'}
$run=& $gh run list --workflow android.yml --branch main --commit $head --limit 1 --json databaseId -q '.[0].databaseId'
if(!$run) {throw 'No CI run for current commit'}
& $gh run watch $run --exit-status --interval 15
if($LASTEXITCODE) {throw 'CI failed'}
Confirm-FrostHead
$files=@("dist/$tag/Frost-$version.apk","dist/$tag/org.snowdial.Frost-$version-1.aarch64.rpm","dist/$tag/org.snowdial.Frost-$version-1.x86_64.rpm","dist/$tag/SHA256SUMS.txt")
$argsList=@('release','create',$tag,'--target',$head,'--title',"Frost $version",'--notes-file','store/ru/changes.txt')
if(!$Publish) { $argsList+='--draft' }
& $gh @argsList @files
if ($Publish) { & ./ci/sync-release.ps1 }
