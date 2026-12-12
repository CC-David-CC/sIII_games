#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
mkdir -p build/check
javac -d build/check app/src/main/java/com/ksu/phonegames/pocket_pinball/Pin.java tests/PinTest.java
java -cp build/check com.ksu.phonegames.pocket_pinball.PinTest
