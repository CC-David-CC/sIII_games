# Parking Picnic checks

With the Android SDK configured and JDK 17 on PATH, run from this directory.

```sh
mkdir -p build/model
javac -d build/model app/src/main/java/com/ksu/phonegames/parking_picnic/Picnic.java tests/PicnicTest.java
java -cp build/model com.ksu.phonegames.parking_picnic.PicnicTest
./gradlew --offline :app:assembleDebug
```

For the unlocked 720 × 1280 Galaxy S III use a new output folder.

```sh
python3 ../verify_tour.py 36 --offline --output build/phone-run
```

PicnicTour starts with tap selection, then uses normal drags to clear every lot. It checks a long drag stopped by another car, undo, hints, pause, resume, departure and stars. The .tour app has separate records. Keep the device untouched during the script. A first-time child playtest is still needed to measure comprehension.

To regenerate the WAV files run `python3 tests/audio.py`.
