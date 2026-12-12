#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
mkdir -p build/check
javac -d build/check app/src/main/java/com/ksu/phonegames/one_button_platformer/Run.java tests/RunTest.java
java -cp build/check com.ksu.phonegames.one_button_platformer.RunTest
