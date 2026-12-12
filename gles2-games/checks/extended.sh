#!/usr/bin/env bash
# After the numbered tours. All target packages are the separate, disposable .tour builds.
set -euo pipefail
cd "$(dirname "$0")"/..
export ANDROID_SERIAL=${1:?Provide the S III serial}
out=$(realpath -m "${2:?Provide a new output directory}")
mkdir -p "$(dirname "$out")"
mkdir "$out"
[[ $(adb shell getprop ro.product.model) == SPH-L710 ]]
for pkg in keeper41 game42 secondshift; do
    adb shell pm path "com.ksu.phonegames.$pkg.tour.test" | grep -q package:
done
run_check() {
    local label=$1
    shift
    echo "$(date -u) starting $label"
    if "$@" >"$out/$label.log" 2>&1; then
        echo "$label OK" | tee -a "$out/results.txt"
    else
        echo "$label FAILED" | tee -a "$out/results.txt"
        tail -12 "$out/$label.log"
    fi
}

gear() {
    local pkg=com.ksu.phonegames.$1.tour
    adb shell pm clear "$pkg" | grep -q Success || return 1
    adb shell run-as "$pkg" mkdir -p cache || return 1
    adb shell run-as "$pkg" touch cache/gear || return 1
    adb shell am instrument -w -e class "com.ksu.phonegames.game42.$2" \
        "$pkg.test/android.test.InstrumentationTestRunner" | tee "$out/$1-gear.txt" || return 1
    grep -q 'OK (1 test)' "$out/$1-gear.txt" || return 1
    adb exec-out run-as "$pkg" cat cache/reverse.png >"$out/$1-reverse.png"
}
run_check 42-gear gear game42 RoadTour
run_check 43-gear gear secondshift ShiftTour
(
    cd 43-second-shift
    for mode in collision interrupt campaign art; do
        run_check "43-$mode" tests/extra.sh "$mode" "$out/43-$mode"
    done
)
(
    cd 42-game-42
    for mode in touch campaign; do
        run_check "42-$mode" tests/device.sh "$mode" "$out/42-$mode"
    done
)
(
    cd 41-the-fourth-keeper
    for mode in restore campaign pace; do
        run_check "41-$mode" python3 -u tests/run41.py --installed --mode "$mode" --output "$out/41-$mode"
    done
)
(
    cd 42-game-42
    run_check 42-pace tests/device.sh bench "$out/42-pace" finished 900 120
)
(
    cd 43-second-shift
    run_check 43-pace tests/profile.sh full "$out/43-pace"
    run_check 43-activity python3 tests/perf/decisions.py "$out/43-pace" "$out/43-pace"
)
! grep -q FAILED "$out/results.txt"
