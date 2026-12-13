# Tap-to-Dodge checks

From this directory with JDK 17 installed, run the deterministic checks.

```sh
out=$(mktemp -d)
javac -d "$out" app/src/main/java/com/ksu/phonegames/tap_to_dodge/Run.java tests/RunTest.java
java -cp "$out" com.ksu.phonegames.tap_to_dodge.RunTest
```

The runner waits 420 ms after clearance before switching, including at maximum endless speed. It verifies complete obstacle clearance, both paces of every route, 40,000 endless obstacles, a full-window time step, and a switch 1 ms before clearance.

On an unlocked S III at 720 × 1280, install the separate instrumentation build.

```sh
./gradlew -PtourTest :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.ksu.phonegames.tap_to_dodge.tour.test/android.test.InstrumentationTestRunner
adb logcat -d -s Arcade:I Dodge:I DodgeTour:I
```

The test holds through one switch, misses the next, retries, pauses, resumes, follows visible switch prompts through all three routes and samples endless mode. It uses normal touchscreen events. Timing measures Android draw callbacks during play and excludes menus and countdowns.

On a fresh tour the final flight must set a positive Night shift record
when paused. Check the overall best covers that score and the same record
survives returning to Routes. Practice never awards a record or an unlock.
