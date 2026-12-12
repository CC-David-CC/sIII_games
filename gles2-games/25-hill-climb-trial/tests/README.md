# Hill Climb Trial verification

From this directory with JDK 17 and a configured Android SDK, run the physics tests and build the regular game.

```sh
mkdir -p app/build/track
javac -d app/build/track app/src/main/java/com/ksu/phonegames/hill_climb/Trial.java tests/TrialTest.java
java -cp app/build/track com.ksu.phonegames.hill_climb.TrialTest
./gradlew --offline :app:assembleDebug
```

For the isolated tour of an unlocked 720 × 1280 Galaxy S III, choose a fresh output directory.

```sh
python3 ../verify_tour.py 25 --offline --output "$(mktemp -d)"
```

HillTour sends ordinary touchscreen gestures. It presses both pedals, slides from Drive to Brake, cancels, pauses, resumes and restarts. It completes practice, intentionally rolls on Crest School and attempts all six timed courses. The driver releases Drive at the visible Coast cue and presses again at Drive. It reads those prompts through Android accessibility. Telemetry records jumps, landings, longest flight, finish distance and wheel contacts.

For a human check, crawl over the first hill by alternating Drive and Brake. Restart, then hold Drive and watch for the wheels to clear the summit. On the other courses, release Drive at the gold signs, accelerate at the green signs and use a light touch of Brake to lower the nose in the air. Compare your timed results after relaunch.
