#!/bin/bash
# Requires current isolated target + test APKs from verify_tour.py.
set -eu
pkg=com.ksu.phonegames.secondshift.tour
out=${2:?supply evidence directory}
case "$1" in
  collision|campaign|interrupt) markers="$1";;
  art) markers='bench art';;
  *) exit 2;;
esac
mkdir -p "$out"
adb shell pm clear "$pkg"
adb shell run-as "$pkg" mkdir -p cache
for m in $markers; do adb shell run-as "$pkg" touch "cache/$m";done
adb shell am instrument -w -e class com.ksu.phonegames.game42.ShiftTour "$pkg.test/android.test.InstrumentationTestRunner" | tee "$out/$1.txt"
if [ "$1" = campaign ];then
  adb logcat -d -v brief -s ShiftTrip:I | tail -14 >>"$out/$1.txt"
fi
if [ "$1" = art ];then
  for q in 0 1 2; do
    adb exec-out run-as "$pkg" cat cache/quality$q.png >"$out/quality$q.png"
  done
fi
grep -q 'OK (1 test)' "$out/$1.txt"
