#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
ndk=${ANDROID_NDK_HOME:-"${ANDROID_HOME:-$HOME/Android/Sdk}/ndk/27.3.13750724"}
if [ -d build/android-ndk-r27d ]; then ndk=$PWD/build/android-ndk-r27d; fi
mkdir -p build/probes
"$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin/armv7a-linux-androideabi25-clang++" \
    -Ibuild/core/libgambatte/libretro-common/include -O3 -std=c++17 -static-libstdc++ \
    benchmark/probe.cpp -o build/probes/probe -ldl -lEGL -lGLESv2
