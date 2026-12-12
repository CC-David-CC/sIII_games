# Game 42 • driving and measurement

Start in gles2-games using Java 17 and Android SDK 36.

```sh
python3 check_models.py 42 -v
python3 verify_tour.py 42 --fresh --runs 2 --output "$(mktemp -d)"
cd 42-game-42
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The test APK has its own package suffix and saves. Only the Android test APK contains the reference input streams. To reproduce the six-drive campaign after installing the two test packages, run the following on an unlocked SPH-L710. Only the isolated save is reset.

```sh
pkg=com.ksu.phonegames.game42.tour
adb shell pm clear "$pkg"
adb shell run-as "$pkg" mkdir -p cache
adb shell run-as "$pkg" touch cache/campaign
adb shell am instrument -w "$pkg.test/android.test.InstrumentationTestRunner"
```

The campaign uses menu taps and recorded analog commands sampled at the fixed tick. It tests independent simulation of the same city on the phone. It cannot establish human comfort. See [reference runs](../evidence/tapes/reference.csv) and [event routes](../EVENTS.md).

The first [moving graybox trace](../evidence/proof/high-road/summary.json) on High Road missed the p95 and p99 goals. The trace retains the original APK hash and indicates that development changes were present. The [earlier roof](../evidence/proof/roof-before.png) was coplanar with the cabin. Lowering the cabin mesh and adjusting the camera restored a [solid roof and unobstructed tail](../evidence/proof/roof-after.png).

## Host physics and timing

[Dynamics and measurements](DYNAMICS.md) lists the JVM commands, tolerances and [recorded handling data](../evidence/handling.csv). Run the model checks with assertions enabled. A failing stress seed saves the input tape in `build/failures`. Repeat that seed by passing its number to `StressTest`.

## Matched inspection views

With both isolated packages installed and the display unlocked in portrait, run the optional survey separately from the timing workload.

```sh
python3 tests/survey.py build/survey
python3 tests/survey.py build/survey --verify-only
```

Choose a fresh directory for each capture. The script sets the isolated `cache/survey` marker and removes it on exit. It leaves ordinary saves alone. Allow about eight minutes. RoadTour taps Free Drive and supplies the same analog commands as the performance driver. It pauses, taps Freeze & inspect and advances one tick at a time to isolate four moments on one continuous drive. The first two show the upper and lower roads at Sail Bridge. The third catches the transition out of flight at the dock ramp. The last records a side contact with the ferry wall.

For each pose the test taps Road test, Wireframe, Collision and Finished. It checks the same tick, state digest, camera and interpolation value after every capture. The output includes sixteen 720 × 1280 PNGs, `survey.csv`, the instrumentation log and the installed APK hash. Compare the wheels and deck edges in each group, then the wall and contact normals. The report verifies the capture sequence and state equality. A person still needs to inspect rendering and label readability.

See [Driving and medals](DRIVER.md) for the two-thumb tour and workload runner.
The geometry, light and trim folders in [render](../evidence/render/) contain
full-size phone images and matching one-minute diagnostic workload traces.
Replay the analyses with the following commands.

```sh
for result in evidence/render/*/perf; do python3 tests/perf/analyze.py "$result"; done
```

The two initial screenshots for each revision use the same launch and four
seconds of straight acceleration. Android shell input and asynchronous capture
can shift the moving position slightly. These are scene comparisons. For exact
matches across views use the frozen survey above. No screenshots are taken
while collecting display intervals.

A sustained floor of 24 FPS is evaluated in *all* one-second windows. A separate
interval counter measures individual gaps above 1/24 s. At 60 Hz an interval
of three refreshes is close to 50 ms and misses that tighter limit even when
every one-second window contains at least 29 distinct buffers. The original
30 FPS contract and its stricter percentiles stay in every pacing verdict.

## Manual gear selection

With both isolated APKs installed, repeat the [reverse test](../evidence/phone/gear.txt) on a test save. This clears the tour package only.

```sh
pkg=com.ksu.phonegames.game42.tour
adb shell pm clear "$pkg"
adb shell run-as "$pkg" mkdir -p cache
adb shell run-as "$pkg" touch cache/gear
adb shell am instrument -w -e class com.ksu.phonegames.game42.RoadTour "$pkg.test/android.test.InstrumentationTestRunner"
adb exec-out run-as "$pkg" cat cache/reverse.png > /tmp/reverse42.png
```

Injected touches select [reverse](../evidence/phone/reverse.png), accelerate, try to shift while moving, hold the brake, pause, resume and explicitly select drive. Both the speed badge and the selector show the current gear. Brake never selects a gear. Tap the selector below 0.30 m/s (about 1 km/h) to switch. The white reversing lights use the engaged gear. Existing long frame profiles predate this UI change.
