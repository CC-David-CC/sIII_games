# Whistle Woods checks

From this folder with JDK 17 on PATH and the Android SDK configured, run the following commands.

```sh
mkdir -p build/model
javac -d build/model app/src/main/java/com/ksu/phonegames/whistle_woods/Woods.java tests/WoodsTest.java
java -cp build/model com.ksu.phonegames.whistle_woods.WoodsTest
./gradlew --offline :app:assembleDebug
```

For the unlocked S III at 720 × 1280, choose a new output directory for each run.

```sh
python3 ../verify_tour.py 34 --offline --output build/phone-run
```

ForestTour uses ordinary taps and one drag in a separate .tour sandbox. It plays every route, checks undo and a suggested track, pauses, resumes, rides the train, toggles the speed control and checks the stars. Avoid touching the device during the test. This is a scripted route check. A first-time child playtest still matters.

Run `python3 tests/audio.py` to regenerate the original WAV files.
