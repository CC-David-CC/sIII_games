# Moon Bounce verification

From this directory with JDK 17 and the Android SDK configured, run the physics tests and regular build.

```sh
mkdir -p app/build/check
javac -d app/build/check app/src/main/java/com/ksu/phonegames/moon_bounce/Circus.java tests/CircusTest.java
java -cp app/build/check com.ksu.phonegames.moon_bounce.CircusTest
./gradlew --offline :app:assembleDebug
```

Run the automated touchscreen tour on an unlocked 720 × 1280 Galaxy S III with a separate application ID.

```sh
python3 ../verify_tour.py 37 --offline --output "$(mktemp -d)"
```

MoonTour uses visible buttons and ordinary gestures. It cancels a drag, intentionally misses a gentle landing, recovers on the same flight, pauses, resumes and restarts. It plays a complete gentle act, loses three hearts, retries and performs all six shows using memorized landing locations. It reads the visible star and treat counters and waits 350 ms before each new swipe.

For a human check, use the large green arrow and touch the dot under the stage. Move it under the glowing ring each time the mice trade places. Compare a centered catch with one near the edge during a treat flight. Try both modes and check records after relaunch.
