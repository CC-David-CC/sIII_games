# Prism walls

From the game directory with JDK 17 and an unlocked S III in portrait, run

```sh
out=$(mktemp -d)
javac -d "$out" app/src/main/java/com/ksu/phonegames/brick_breaker/Wall.java tests/WallTest.java tests/ReturnTime.java
java -cp "$out" com.ksu.phonegames.brick_breaker.WallTest
java -cp "$out" com.ksu.phonegames.brick_breaker.ReturnTime
python3 ../verify_tour.py 06 --output /tmp/prism-run
```

The JVM suite isolates a fast shot at a seam, a preserved gap, a side contact, a shot from above and a late paddle. It also plays 1,500 whole walls with varied launch points, frame lengths and paddle errors of up to 22 logical pixels. The full runs only use the landing cue, drag and launch. Edge-case fixtures are collision tests.

The phone tour launches, deliberately misses and serves through the same column. It loses all lives and retries. It then plays the five normal walls using the visible landing arrow's position from accessibility. The agent waits before sliding the paddle along the bottom strip. It never sets brick state or changes the ball. It also pauses a live shot, resumes and tests a missed practice ball. The touch test checks whether those actions work. Human control comfort and challenge remain subjective.

ReturnTime adds 500 scored runs per wall at 60 Hz. A simulated player waits 18 ticks for the landing cue and then targets it with normally distributed error (standard deviation 15 logical pixels). At maximum vertical velocity the cue appears 264 logical pixels before the paddle, giving roughly 695 ms at the first wall and 496 ms at the last, less one frame of display quantization. The model checks the game allows a reaction delay, without claiming a human success rate.

The practice check loses a ball, serves again and clears the entire
unranked wall using the same touch controller as the five ranked walls.
