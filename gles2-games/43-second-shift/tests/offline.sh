#!/bin/bash
# On an authorized dedicated test phone only. Temporarily disables Wi-Fi and
# mobile data. Restores both switches on completion, failure or interruption.
set -eu
out=${1:?provide a fresh output directory}
mkdir -p "$out"
out=$(realpath "$out")
wifi=$(adb shell settings get global wifi_on | tr -d '\r')
data=$(adb shell settings get global mobile_data | tr -d '\r')
case "$wifi$data" in 00|01|10|11) ;; *) echo "Unknown radio state"; exit 1;; esac
restore(){
    if [ "$wifi" = 1 ];then adb shell svc wifi enable;fi
    if [ "$data" = 1 ];then adb shell svc data enable;fi
}
trap restore EXIT
trap 'exit 1' INT TERM
if [ "$wifi" = 1 ];then adb shell svc wifi disable;fi
if [ "$data" = 1 ];then adb shell svc data disable;fi
sleep 3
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
