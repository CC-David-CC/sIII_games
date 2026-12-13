#!/bin/bash
# SPDX-License-Identifier: GPL-2.0-only
set -eu
cd "$(dirname "$0")"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
mode=ordinary
arg=()
testarg=()
if [[ "${1:-}" = "--tour" ]]; then
  mode=tour
  arg=(-PtourTest)
  testarg=(--tour)
  shift
fi
if [[ $# -ne 0 && "$*" != "--install" ]]; then
  echo "Usage: $0 [--tour] [--install]" >&2
  exit 2
fi
javac -d build/host app/src/main/java/com/ksu/cartridge/Save.java tests/Saves.java
java -cp build/host com.ksu.cartridge.Saves
./gradlew --max-workers=3 :app:assembleDebug "${arg[@]}"
python3 tests/check_apks.py "${testarg[@]}"
mkdir -p "build/$mode"
for f in $(cut -f1 cartridges.tsv); do
  cp "app/build/outputs/apk/$f/debug/app-$f-debug.apk" "build/$mode/$f.apk"
done
if [[ "${1:-}" == "--install" ]]; then
  if [[ "$(adb get-serialno)" != 751ddf46 || "$(adb shell getprop ro.product.model | tr -d '\r')" != SPH-L710 ]]; then
    echo "Astra cartridge installation is restricted to the development S III." >&2
    exit 2
  fi
  for f in $(cut -f1 cartridges.tsv); do
    adb install -r "build/$mode/$f.apk"
  done
  python3 tests/check_apks.py "${testarg[@]}" --phone
fi
