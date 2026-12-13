#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
ndk=${ANDROID_NDK_HOME:-"${ANDROID_HOME:-$HOME/Android/Sdk}/ndk/27.3.13750724"}
if [ -d build/android-ndk-r27d ]; then ndk=$PWD/build/android-ndk-r27d; fi
test -f build/core/libgambatte/libretro-common/include/libretro.h || bash native/build.sh
python3 systems.py
out=build/ports/bridge/armeabi-v7a
mkdir -p "$out"
# All three pinned engines have SONAME libretro.so and the same exported interface.
"$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin/armv7a-linux-androideabi25-clang++" \
    -Ibuild/core/libgambatte/libretro-common/include -O3 -std=c++17 -static-libstdc++ \
    -fPIC -fvisibility=hidden -shared native/console.cpp build/engines/NES/armeabi-v7a/libretro.so \
    -Wl,--no-undefined -Wl,-soname,libcartridge.so -o "$out/libcartridge.so"
