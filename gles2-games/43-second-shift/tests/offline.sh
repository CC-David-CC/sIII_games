#!/bin/bash
# Both radios must already be off on the authorized test phone.
# Read-only radio checks avoid relying on svc, absent on some S III images.
set -eu
out=${1:?provide a fresh output directory}
mkdir -p "$out"
out=$(realpath "$out")
radios(){
    for radio in wifi_on mobile_data;do
        enabled=$(adb shell settings get global "$radio" | tr -d '\r')
        echo "$radio=$enabled" >>"$out/radio.txt"
        test "$enabled" = 0
    done
}
radios
python3 ../verify_tour.py 43 --offline --fresh --runs 2 --output "$out/touch" >"$out/touch.txt" 2>&1
adb logcat -d -v brief -s CityStoreTest:I |tail -6 >"$out/device-sql.txt"
pkg=com.ksu.phonegames.secondshift.tour
adb shell am force-stop "$pkg"
adb shell am start -W -n "$pkg/com.ksu.phonegames.game42.MainActivity" >"$out/reopen.txt"
sleep 2
adb exec-out screencap -p >"$out/next-shift.png"
python3 ../verify_restore.py 43 --output "$out/process" >"$out/restore.txt"
tests/extra.sh campaign "$out"
radios
