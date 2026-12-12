#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
mkdir -p build/check
javac -d build/check app/src/main/java/com/ksu/phonegames/shadow_patrol/Gallery.java tests/GalleryTest.java
java -cp build/check com.ksu.phonegames.shadow_patrol.GalleryTest
