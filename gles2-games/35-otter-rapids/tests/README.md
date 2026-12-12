# Otter Rapids checks

Use a JDK 17 environment and the configured Android SDK in this directory.

```sh
mkdir -p app/build/check
javac -d app/build/check app/src/main/java/com/ksu/phonegames/otter_rapids/River.java tests/RiverTest.java
java -cp app/build/check com.ksu.phonegames.otter_rapids.RiverTest
./gradlew --offline :app:assembleDebug
python3 ../verify_tour.py 35 --offline --output "$(mktemp -d)"
```

The S III tour uses normal drag and tap controls in the isolated package. It opens steering setup, chooses drag, cancels, waits beside the first duckling, pauses, resumes, collects it and restarts. It plays a full gentle trip, an intentionally unsuccessful run and all six Rapids stretches including every star.

For a physical tilt check, open Drag / tilt, hold the S III in its comfortable portrait position, choose Set tilt center, launch Gentle and touch the steering strip. Lower the right edge to move right and the left edge to move left. Return to center, pause and open Map. Select Use drag in steering setup and check that device motion no longer steers.
