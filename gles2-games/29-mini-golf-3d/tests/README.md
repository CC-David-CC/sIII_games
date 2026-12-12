# Mini Golf 3D verification

Run with JDK 17 and a configured Android SDK from this directory.

```sh
mkdir -p app/build/green
javac -d app/build/green app/src/main/java/com/ksu/phonegames/mini_golf_3d/Green.java tests/GreenTest.java
java -cp app/build/green com.ksu.phonegames.mini_golf_3d.GreenTest
./gradlew --offline :app:assembleDebug
```

With the unlocked 720 × 1280 Galaxy S III attached, run the isolated automated touch tour.

```sh
python3 ../verify_tour.py 29 --offline --output "$(mktemp -d)"
```

GolfTour rejects an unrelated swipe, cancels a direct ball pull, plays a practice stroke, reaches the eight-shot limit, retries and attempts all nine championship holes via the gold pad. It pauses mid-roll and checks all three scorecards. Every shot uses ordinary gestures. The instrumentation package has separate progress.

For a human check, start the first round. Pull down and left on the gold pad so the dots lead from the white ball toward the flag. Return your finger to the start to cancel. Try hitting through the cup too fast, then sink a short putt when the ball settles. Practice the second hole by playing up the right lane, then toward the flag. Gold dots indicate a bank shot. Check a completed card after relaunch.
