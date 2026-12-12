#!/bin/bash
# Run from 43-second-shift with both -PtourTest APKs already installed.
set -eu
pkg=com.ksu.phonegames.secondshift.tour
profile=${1:-full}
out=${2:?supply new output directory}
case "$profile" in
 full) warm=120; seconds=900; markers='bench';;
 flat|shops|simple|sparse|finished) warm=3; seconds=60; markers="bench short $profile";;
 *) exit 2;;
esac
mkdir -p "$(dirname "$out")"
adb shell pm clear "$pkg"
adb shell run-as "$pkg" mkdir -p cache
for m in $markers;do adb shell run-as "$pkg" touch "cache/$m";done
python3 tests/perf/capture.py "$out" --marked --tour --warmup "$warm" --seconds "$seconds" --quality "$profile" --apk app/build/outputs/apk/debug/app-debug.apk --run adb shell am instrument -w -e class com.ksu.phonegames.game42.ShiftTour "$pkg.test/android.test.InstrumentationTestRunner"
sleep 7
adb shell run-as "$pkg" ls -l databases
