# Switchyard checks

Run these commands in the Switchyard folder.

```sh
mkdir -p build/model
javac -d build/model app/src/main/java/com/ksu/phonegames/switchyard/Yard.java tests/YardTest.java
java -cp build/model com.ksu.phonegames.switchyard.YardTest
./gradlew --offline :app:assembleDebug
```

Connect an unlocked S III at 720 × 1280 and use a fresh output directory.

```sh
python3 ../verify_tour.py 20 --offline --output build/phone-run
```

YardTour sends timed presses through Android to the regular game inside a separate .tour sandbox. It dispatches each shift, attempts a late flip, triggers both loss types, and finishes slow practice. It also checks pause, resume and restart. All assertions read screen descriptions. Keep the screen untouched for about three minutes. This is automated input on known schedules. The tests cannot measure how quickly a new player understands the switches.

Run `python3 tests/audio.py` to regenerate the WAV files.
