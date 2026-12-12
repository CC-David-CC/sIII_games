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
