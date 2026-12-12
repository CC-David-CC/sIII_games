#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
mkdir -p build/check
javac -d build/check app/src/main/java/com/ksu/phonegames/island_tactics/Race.java tests/RaceTest.java
java -cp build/check com.ksu.phonegames.island_tactics.RaceTest
