# Marble Maze

Use JDK 17 and a portrait S III.

```sh
javac -d build/roll app/src/main/java/com/ksu/phonegames/marble_maze/Roll.java tests/RollTest.java
java -cp build/roll com.ksu.phonegames.marble_maze.RollTest
python3 ../verify_tour.py 28 --offline --output "$(mktemp -d)"
```

The JVM test checks both signs of each sensor component relative to neutral, a small dead zone, containment, and 200 runs per board with up to 100 ms variation in hold time. The Android test starts in Tilt mode and sets neutral on the physical sensor, then uses ordinary touch stick presses to visit a pit, retry and play the six boards. It also attempts the center shortcut in practice. No simulated sensor injection.

For hand testing, select Tilt and Play. Hold the phone still until neutral is set. Lower its right edge and confirm the indicator and ball roll right. Lower the left edge to reverse. Lower the top edge to move upscreen and the bottom edge to roll down. Set neutral at a different comfortable angle. Verify a stationary ball, no drift after returning to the game, and a reset after a fall. Tilt feel needs a human holding the phone.
