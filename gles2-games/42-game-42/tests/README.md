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
