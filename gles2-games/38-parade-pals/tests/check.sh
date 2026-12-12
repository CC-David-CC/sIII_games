#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
mkdir -p build/check
javac -d build/check app/src/main/java/com/ksu/phonegames/parade_pals/March.java tests/MarchTest.java
java -cp build/check com.ksu.phonegames.parade_pals.MarchTest
