# Thermal Glider verification

Run on JDK 17 from this directory.

```sh
src=app/src/main/java/com/ksu/phonegames/thermal_glider
out=$(mktemp -d)
javac -d "$out" "$src/Route.java" "$src/Flight.java" tests/FlightTest.java
java -cp "$out" com.ksu.phonegames.thermal_glider.FlightTest
```

The test follows the visible orange target with the same two stick axes as the player. For each flight the first run samples every 200 ms. Forty seeded runs vary sampling between 167 and 283 ms and add up to 7.5% stick error per axis. Separate unit checks exercise forward crossings at a plane endpoint, wing clearance, parallel and reverse passes, sink outside lift, and seven touchdown cases.

On an unlocked S III in portrait at 720 × 1280, use the isolated test app.

```sh
./gradlew -PtourTest :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.ksu.phonegames.thermal_glider.tour.test/android.test.InstrumentationTestRunner
adb logcat -d -s FlightInput:I Soaring:I
```

FlightTour reads the accessible labels for the on-screen guide, sends finger drags, taps through the campaign, and captures results inside the test app cache. It cannot skip a gate or advance past a failed flight. Device runs measure the control path and feasibility. They cannot establish how enjoyable a flight is to a human pilot.
