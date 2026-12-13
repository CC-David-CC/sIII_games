#!/bin/bash
set -eu
cd "$(dirname "$0")/../.."
src="$PWD/tests/touch"
sdk="${ANDROID_HOME:-$HOME/Android/Sdk}"
tools="$sdk/build-tools/35.0.0"
android="$sdk/platforms/android-36/android.jar"
mkdir -p build/touch/classes
cd build/touch
javac -source 8 -target 8 -Xlint:-options -classpath "$android" -d classes "$src/Touch.java"
"$tools/d8" --min-api 25 --lib "$android" --output . classes/com/ksu/carttouch/*.class
"$tools/aapt" package -f -M "$src/AndroidManifest.xml" -I "$android" -F test.apk
"$tools/aapt" add test.apk classes.dex
"$tools/apksigner" sign --ks "$HOME/.android/debug.keystore" --ks-pass pass:android --key-pass pass:android --ks-key-alias androiddebugkey test.apk
test "$(adb get-serialno)" = 751ddf46
adb install -r test.apk
