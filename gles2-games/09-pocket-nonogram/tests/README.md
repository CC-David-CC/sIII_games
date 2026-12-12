# Pocket Nonogram verification

In this game directory with JDK 17 and the S III unlocked

```sh
out=$(mktemp -d)
javac -d "$out" app/src/main/java/com/ksu/phonegames/pocket_nonogram/Pattern.java tests/PatternTest.java
java -cp "$out" com.ksu.phonegames.pocket_nonogram.PatternTest
python3 ../verify_tour.py 09 --output /tmp/stitch-run
```

For each picture, the test starts with a blank grid and enumerates line masks matching each clue. It writes a cell only if every compatible placement agrees. All 440 cells across twelve patterns were forced, establishing uniqueness because the authored pictures satisfy those clues. The suite checks contradictions, correction hints and undo, then removes all crosses to confirm that filled cells suffice.

The separate touch test traces memorized solutions, with one press or straight stroke per run. It checks corner selection, a correction, cancelled gesture, undo, clue hint, restarting and continuing after returning to the album. This demonstrates touch feasibility. It does not measure player deduction time.
