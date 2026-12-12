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

# On a long USB session exec-out can truncate a captured PNG. Check its
# complete chunk sequence, including CRCs, and retry before clearing the cache.
capture() {
    local pkg=$1 name=$2 dest=$3
    for attempt in 1 2 3; do
        if adb exec-out run-as "$pkg" cat "cache/$name.png" >"$dest" &&
            PYTHONPATH="$root" python3 -c 'import sys, pathlib, verify_tour; sys.exit(not verify_tour.valid_capture(pathlib.Path(sys.argv[1]).read_bytes()))' "$dest"; then
            return 0
        fi
    done
    return 1
}

root=$PWD
gear() {
    local pkg=com.ksu.phonegames.$1.tour
    adb shell pm clear "$pkg" | grep -q Success || return 1
    adb shell run-as "$pkg" mkdir -p cache || return 1
    adb shell run-as "$pkg" touch cache/gear || return 1
    adb shell am instrument -w -e class "com.ksu.phonegames.game42.$2" \
        "$pkg.test/android.test.InstrumentationTestRunner" | tee "$out/$1-gear.txt" || return 1
    grep -q 'OK (1 test)' "$out/$1-gear.txt" || return 1
    capture "$pkg" reverse "$out/$1-reverse.png"
}
run_check 42-gear gear game42 RoadTour
run_check 43-gear gear secondshift ShiftTour
(
    cd 43-second-shift
    for mode in collision interrupt campaign art; do
        run_check "43-$mode" tests/extra.sh "$mode" "$out/43-$mode"
    done
    for quality in 0 1 2; do
        run_check "43-quality$quality" capture com.ksu.phonegames.secondshift.tour "quality$quality" "$out/43-art/quality$quality.png"
    done
)
(
    cd 42-game-42
    run_check "42-touch" tests/device.sh touch "$out/42-touch"
    for shot in lesson touch-result; do
        run_check "42-$shot" capture com.ksu.phonegames.game42.tour "$shot" "$out/42-touch/$shot.png"
    done
    run_check "42-campaign" tests/device.sh campaign "$out/42-campaign"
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
