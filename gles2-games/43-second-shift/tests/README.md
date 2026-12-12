# Testing Second Shift

Use a checkout with Git symlinks enabled, JDK 17, SDK 36 and an unlocked, authorized 720 × 1280 test phone. Game 43 references the actual Java files in Game 42. Keep the two project directories and core adjacent. Both apps have their own Android IDs and independent saves. All three test commands below run from gles2-games.

```sh
python3 check_models.py 43 -v
python3 verify_tour.py 43 --fresh --runs 2 --output "$(mktemp -d)"
python3 verify_restore.py 43 --output "$(mktemp -d)"
cd 43-second-shift
python3 tests/ledger.py
```

The [play guide](CITY.md) describes all 12 shifts, the controller replay, the placement fixtures and areas where traffic can stall. [Storage](../STORAGE.md) describes the source mapping and migrations. [Trainer](../trainer/README.md) covers offline training, provenance, counterfactuals and individual updates.

## Isolated phone checks

Use these commands after verify_tour installs both test APKs. They clear only com.ksu.phonegames.secondshift.tour. The touch test uses Instrumentation.sendPointerSync, reads actual simulation ticks and uses both pointers to drive. Screenshots run separately from performance measurement. CityStoreTest exercises the phone's SQLite engine. The optional collision and campaign runs drive production Java directly in the Android VM. They have no rendered frame loop.

```sh
out=$(mktemp -d)
tests/extra.sh collision "$out"
tests/extra.sh interrupt "$out"
tests/extra.sh campaign "$out"
tests/extra.sh art "$out"
for mode in full finished flat shops sparse simple
do
    tests/profile.sh "$mode" "$out/$mode"
done
python3 tests/perf/compare.py "$out" "$out/results"
```

The full profile warms up for 120 seconds and records 900 seconds. ShiftRun is available only in the instrumentation package. It uses a fresh trial slot for each repetition, leaving simulation and GL running. It walks, boards, brakes at delivery, climbs the bridge, changes to other residents and uses their ordinary commands. It switches roles and advances some jobs to exercise duty, the second intake and ambient traffic. This is a repeatable workload with scripted controls, separate from the scored route in Trip. Check SHIFT and FOLLOW events for actual outcomes. Short controls use a three-second warmup and 60 seconds of measurement. Flat hides detail, shops adds architecture, finished enables the lamp pass, sparse starts with eight fewer occupied cars and simple uses the teacher in place of neural inference. The last two are attribution controls.

The capture reads the game SurfaceView's SurfaceFlinger latency ring. It counts distinct presentation timestamps and retains gaps, role changes and stops, including desk and walking time. The Android UI panel measures callback intervals separately. Never substitute callback or CPU time for presentation. Rolling ten-second counts advance one second. A camera switch can jump between distant residents, so distance between successive cameras is not vehicle mileage. The simple control's pass counters include teacher calls. Telemetry samples the last commit latency, queue depth and per-ID counts at roughly one-second intervals. The output folder contains compressed raw logs, polling data, memory samples and an APK hash. Re-run analysis on the same recorded frames with the following command.

```sh
python3 tests/perf/analyze.py "$out/full"
```

## Regular offline install

Rebuild after tours. This command generates the standalone APK using the packaged asset with no trainer, account, network permission or external database.

```sh
./gradlew :app:assembleDebug
sha256sum app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.ksu.phonegames.secondshift/com.ksu.phonegames.game42.MainActivity
```

Tap Start, hold the top of Move until the compact blocks your path, release and tap Enter. At the green marker brake, then tap Act. Pause and choose Street Replay. Impact jumps to the collision while it remains in the five-minute recording. Pin a participant, then choose a second one to compare memories. The records log shows the shift's intake, corrections and follow-up. Alternate-role previews keep your original shift paused and discard the preview on return.

## Optional checks

On a dedicated test phone with both Wi-Fi and mobile data turned off, run `tests/offline.sh "$(mktemp -d)"` to check the radio settings, both touch runs, force-stop, background death, Android SQL and the 12-shift control stream. This leaves the switches unchanged. Restore the original radio settings afterward.

For the opt-in lesson demonstration first run the trainer. The command `tests/lesson.sh "$(mktemp -d)"` clears only the isolated tour app, exports a short officer history, retrains that subject on the host and compares both bundles. It transfers the update to the isolated app, advances to the next shift, then rolls back at the following boundary. It checks the committed SQLite generation after each cold restart. This exercise never touches the regular app.

## Manual gear selection

With both isolated APKs installed, repeat the [reverse test](../evidence/phone/gear.txt) on a test save. This clears the tour package only.

```sh
pkg=com.ksu.phonegames.secondshift.tour
adb shell pm clear "$pkg"
adb shell run-as "$pkg" mkdir -p cache
adb shell run-as "$pkg" touch cache/gear
adb shell am instrument -w -e class com.ksu.phonegames.game42.ShiftTour "$pkg.test/android.test.InstrumentationTestRunner"
adb exec-out run-as "$pkg" cat cache/reverse.png > /tmp/reverse43.png
```

Injected touches select [reverse](../evidence/phone/reverse.png), accelerate, try to shift while moving, hold the brake, pause, resume and explicitly select drive. Both the speed badge and the selector show the current gear. Brake never selects a gear. Tap the selector below 0.30 m/s (about 1 km/h) to switch. The white reversing lights use the engaged gear. Existing long frame profiles predate this UI change.
