#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
mkdir -p build/check
javac -d build/check app/src/main/java/com/ksu/phonegames/fp_key_hunt/Vault.java tests/VaultTest.java
java -cp build/check com.ksu.phonegames.fp_key_hunt.VaultTest
