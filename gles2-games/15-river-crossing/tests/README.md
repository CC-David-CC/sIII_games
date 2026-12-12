# River Crossing checks

From this folder, run the deterministic JVM tests without Android dependencies.

```sh
mkdir -p build/model
javac -d build/model app/src/main/java/com/ksu/phonegames/river_crossing/Crossing.java tests/CrossingTest.java
java -cp build/model com.ksu.phonegames.river_crossing.CrossingTest
./gradlew --offline :app:assembleDebug
```

With an unlocked S III at 720 × 1280, use a new output directory for each invocation.

```sh
python3 ../verify_tour.py 15 --offline --output build/phone-run
```

MarshTour uses the isolated .tour package, standard touchscreen events and the on-screen status read through Accessibility. Keep the device untouched during the run. It plays each crossing with swipes or button taps, checks the visible results, then tests missed logs, drifting out, three traffic hits, recovery, pause, restart, log displacement, bank dismount and a slower practice crossing. These are memorized routes, so they measure timing and input reliability on hardware. A human player still needs to assess how easily the routes can be learned.

To regenerate the original WAV files run `python3 tests/audio.py`.
