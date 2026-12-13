#!/bin/bash
# SPDX-License-Identifier: GPL-2.0-only
set -eu
cd "$(dirname "$0")/.."
commit=b14881d382d251c75dcf465ccc9e0f1e1bb39ca9
if [ ! -e build/core ]; then
    git init -q build/core
    git -C build/core fetch --depth=1 https://github.com/libretro/gambatte-libretro.git "$commit"
    git -C build/core checkout --detach FETCH_HEAD
fi
test "$(git -C build/core rev-parse HEAD)" = "$commit"
git -C build/core diff --quiet HEAD --
cmp app/src/main/assets/GPL-2.0.txt build/core/COPYING
ndk=${ANDROID_NDK_HOME:-"${ANDROID_HOME:-$HOME/Android/Sdk}/ndk/27.3.13750724"}
if [ -d build/android-ndk-r27d ]; then ndk=$PWD/build/android-ndk-r27d; fi
"$ndk/ndk-build" -j4 NDK_PROJECT_PATH="$PWD" APP_BUILD_SCRIPT="$PWD/native/Android.mk" \
    NDK_APPLICATION_MK="$PWD/native/Application.mk" NDK_OUT="$PWD/build/obj" NDK_LIBS_OUT="$PWD/build/libs"
