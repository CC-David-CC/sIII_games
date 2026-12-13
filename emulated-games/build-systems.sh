#!/bin/bash
# SPDX-License-Identifier: GPL-2.0-only
set -euo pipefail
cd "$(dirname "$0")"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
mkdir -p build/host build/ports
gradle=()
check=(--copy)
if [[ "${1:-}" == --tour ]]; then
    gradle+=(-PtourTest)
    check+=(--tour)
    shift
fi
if [[ "${1:-}" == --install ]]; then
    check+=(--install)
    shift
fi
if (( $# )); then echo 'Usage ./build-systems.sh [--tour] [--install]' >&2; exit 2; fi
javac -d build/host app/src/main/java/com/ksu/cartridge/Save.java tests/Saves.java
java -cp build/host com.ksu.cartridge.Saves
./gradlew --max-workers=3 -Psystems "${gradle[@]}" :app:assembleDebug
python3 tests/systems_packages.py "${check[@]}"
