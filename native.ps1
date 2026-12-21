$ErrorActionPreference = 'Stop'
$deps = Join-Path $PSScriptRoot '../build/frickbears3'
New-Item -ItemType Directory -Path $deps -Force | Out-Null
$bin = (Resolve-Path "$PSScriptRoot/../.tools/host-tools/cmake/data/bin").Path
$ndk = (Resolve-Path "$PSScriptRoot/../.tools/android-sdk/ndk/27.2.12479018").Path
function Get-RunnerSource($dir, $repo, $commit) {
    if (!(Test-Path "$dir/.git")) {
        git init -q $dir
        git -C $dir fetch --depth 1 "https://github.com/$repo.git" $commit
        if ($LASTEXITCODE) { throw "Unable to fetch $repo" }
        git -C $dir checkout -q --detach FETCH_HEAD
    }
    if ((git -C $dir rev-parse HEAD) -ne $commit) { throw "Unexpected revision for $repo" }
}
Get-RunnerSource "$deps/gmrunner" 'KliffDesaix/gmrunner' '4094404046e5824584c8ba171024bc9d268697d8'
Get-RunnerSource "$deps/gmrunner/third_party/SDL2" 'libsdl-org/SDL' '5d249570393f7a37e037abf22cd6012a4cc56a71'
$patch = Join-Path $PSScriptRoot 'runner.patch'
git -C "$deps/gmrunner" apply --reverse --check --quiet $patch
if ($LASTEXITCODE) {
    git -C "$deps/gmrunner" apply $patch
    if ($LASTEXITCODE) { throw "Runner patch failed" }
}
Copy-Item "$PSScriptRoot/native/ThorDeck.*" "$deps/gmrunner/src/runtime/" -Force
& "$bin/cmake.exe" -S "$deps/gmrunner" -B "$deps/native" -G Ninja "-DCMAKE_MAKE_PROGRAM=$bin/ninja.exe" `
    "-DCMAKE_TOOLCHAIN_FILE=$ndk/build/cmake/android.toolchain.cmake" -DANDROID_ABI=arm64-v8a `
    -DANDROID_PLATFORM=android-30 -DANDROID_STL=c++_static -DCMAKE_BUILD_TYPE=Release "-DCMAKE_POLICY_VERSION_MINIMUM=3.5"
if ($LASTEXITCODE) { throw 'Configure failed' }
& "$bin/cmake.exe" --build "$deps/native" --target main -j 10
if ($LASTEXITCODE) { throw 'Native build failed' }
