# Stack the Skyline

With a JDK 17 and a portrait S III

```sh
javac -d build/tower app/src/main/java/com/ksu/phonegames/stack_skyline/Tower.java tests/TowerTest.java
java -cp build/tower com.ksu.phonegames.stack_skyline.TowerTest
python3 ../verify_tour.py 27 --offline --output "$(mktemp -d)"
```

The Java test samples 1,000 full towers per approach using uniform timing errors of ±120 ms. It also checks early taps, misses, half-width trimming, unaffected depth and three-drop restoration. The phone test taps on the visible alignment cue, exercises a miss, pause and retry, and builds each skyline. FPS counts actual GL draws requested by the HUD while a tower is live.

For a human check, compare the two alignment bars with the visible overhang. Try tapping one floor early, then get three clean placements and check that lost width returns. Verify that a complete miss offers retry on the same tower.
