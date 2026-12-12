# Kart Time Trial checks

From this game directory, run the simulation with JDK 17.

```sh
src=app/src/main/java/com/ksu/phonegames/kart_time
out=$(mktemp -d)
javac -d "$out" "$src/Circuit.java" "$src/KartRace.java" tests/KartRaceTest.java
java -cp "$out" com.ksu.phonegames.kart_time.KartRaceTest
```

The deterministic driver samples the on-screen recommendations every 150 ms, then with five seeds at intervals between 175 and 242 ms. Every run uses the same digital inputs and simulation as a race. Separate unit cases set up reverse and skipped crossings. Random driving checks distance to actual rail segments for 60,000 ticks per circuit.

For an automated touchscreen run, connect the unlocked portrait S III at 720 × 1280. The test uses a separate application ID to keep test times out of the player's records.

```sh
./gradlew -PtourTest :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.ksu.phonegames.kart_time.tour.test/android.test.InstrumentationTestRunner
adb logcat -d -s KartTime:I TourInput:I
```

TouchTour reads the accessible text equivalent of the mint bars. It taps the visible race and next buttons and sends Android finger events to the steering and brake buttons. It has no physics access. Inspect logcat for lap times, cumulative impacts, combined steering and braking, and five-second render samples. Screenshots and input instrumentation may introduce stalls. This does not establish human comfort or enjoyment.

### Reacting to a cue

The delay test samples the visible recommendations every 100, 150 or 200 ms and adds a separate 0, 100, 150, 200 or 250 ms before each command reaches the kart. Each pairing must finish three laps per course with legal rail clearance. The upper banner previews the road ahead. The mint bars indicate the keys to hold now and account for steering already in progress. These tests do not measure a human reaction distribution.
