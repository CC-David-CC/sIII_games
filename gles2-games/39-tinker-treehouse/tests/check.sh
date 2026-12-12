#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
mkdir -p build/check
javac -d build/check app/src/main/java/com/ksu/phonegames/tinker_treehouse/Workshop.java tests/WorkshopTest.java
java -cp build/check com.ksu.phonegames.tinker_treehouse.WorkshopTest
