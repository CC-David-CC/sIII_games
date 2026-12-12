#!/usr/bin/env bash
# Usage and evidence details in tests/DRIVER.md. Only clear the .tour sandbox.
set -euo pipefail
cd "$(dirname "$0")/.."
pkg=com.ksu.phonegames.game42.tour
runner=$pkg.test/android.test.InstrumentationTestRunner
apk=app/build/outputs/apk
case ${1:-} in
  build)
    ./gradlew --max-workers=3 -PtourTest :app:assembleDebug :app:assembleDebugAndroidTest
    python3 - "$apk" "$pkg" <<'PY'
from pathlib import Path
import json,sys
root=Path(sys.argv[1])
for directory,suffix in (("debug",""),("androidTest/debug",".test")):
    if json.loads((root/directory/"output-metadata.json").read_text())["applicationId"]!=sys.argv[2]+suffix:
        raise SystemExit("Unexpected package in "+directory)
PY
    adb install -r "$apk/debug/app-debug.apk"
    adb install -r "$apk/androidTest/debug/app-debug-androidTest.apk"
    exit ;;
  touch|campaign|high|bench|smoke) test_name=$1 ;;
  *) echo "Usage: $0 build | {smoke|touch|campaign|high|bench} NEW_DIR [MODE [SECONDS [WARMUP [QUALITY]]]]" >&2;exit 2;;
esac
out=${2:?Choose a new evidence directory}
mode=${3:-finished}
case "$mode" in road|wire|collision|finished) ;; *) echo "Unknown view $mode" >&2;exit 2;;esac
if [[ "$test_name" == bench ]];then seconds=${4:-900};warm=${5:-120}
else seconds=${4:-47};warm=${5:-3};fi
[[ "$seconds" =~ ^[1-9][0-9]*$ && "$warm" =~ ^[0-9]+$ ]] || exit 2
if [[ "$test_name" == high && $((seconds+warm)) -gt 63 ]];then
    echo 'High Road lasts about 65 s. Use bench for longer runs.' >&2; exit 2
fi
mkdir -p "$(dirname "$out")"
mkdir "$out"
run_test(){
    adb shell am instrument -w "$runner" | tee "$out/$1.log"
    grep -Eq 'OK \([0-9]+ tests?\)' "$out/$1.log"
}
adb shell pm clear "$pkg" | grep -q Success
adb shell run-as "$pkg" mkdir -p cache
adb shell run-as "$pkg" touch "cache/$mode" "cache/$test_name"
if [[ "$test_name" == high || "$test_name" == bench ]];then
    adb shell "echo $((seconds+warm+2)) | run-as $pkg tee cache/length"
    run_test "$test_name" &
    pid=$!
    rc=0
    python3 tests/perf/capture.py "$out/perf" --tour --marked --mode "$mode" \
        --seconds "$seconds" --warmup "$warm" --apk "$apk/debug/app-debug.apk" \
        --quality "${6:-default}" || rc=$?
    wait "$pid"
    exit "$rc"
fi
run_test "$test_name"
if [[ "$test_name" == touch ]];then
    for shot in lesson touch-result;do
        adb exec-out run-as "$pkg" cat "cache/$shot.png" > "$out/$shot.png"
    done
    adb shell am force-stop "$pkg"
    adb shell run-as "$pkg" rm -f cache/touch
    adb shell run-as "$pkg" touch cache/restore
    run_test restore
    adb shell run-as "$pkg" rm -f cache/restore
fi
adb logcat -d -s RoadTest:I | tail -100 > "$out/driver.log"
