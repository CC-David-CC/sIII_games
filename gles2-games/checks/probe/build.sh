#!/bin/bash
# This builds a local helper. Installation is separate from compilation.
set -euo pipefail
cd "$(dirname "$0")/../.."
src="$PWD/checks/probe"
out="$PWD/build/playcheck"
sdk="${ANDROID_HOME:-$HOME/Android/Sdk}"
tools="$sdk/build-tools/35.0.0"
api="$sdk/platforms/android-36/android.jar"
mkdir -p "$out/classes"
cd "$out"
javac -source 8 -target 8 -Xlint:-options -classpath "$api" -d classes "$src/Probe.java"
"$tools/d8" --min-api 25 --lib "$api" --output . classes/com/ksu/arcade/playcheck/*.class
"$tools/aapt" package -f -M "$src/AndroidManifest.xml" -I "$api" -F check.apk
"$tools/aapt" add check.apk classes.dex
"$tools/apksigner" sign --ks "$HOME/.android/debug.keystore" --ks-pass pass:android --key-pass pass:android --ks-key-alias androiddebugkey check.apk
"$tools/apksigner" verify check.apk
