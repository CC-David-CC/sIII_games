# Memory Pairs verification

Run from the game directory with JDK 17.

```sh
out=$(mktemp -d)
javac -d "$out" app/src/main/java/com/ksu/phonegames/memory_pairs/Board.java tests/BoardTest.java
java -cp "$out" com.ksu.phonegames.memory_pairs.BoardTest
python3 ../verify_tour.py 05 --output /tmp/reef
```

The JVM suite checks 9,000 shuffled deals across all board sizes, including preview, repeat and third taps, serializing a pending mismatch, wins and exhausting air. The S III tour reads visible faces via accessibility after flipping cards. It remembers previous picks, pauses after a first pick, attempts extra taps, matches all three boards, then repeats a known mismatch to exhaust air and retries. It runs under a separate application ID.

After losing the Air challenge, the phone test remembers the eight cards
in the visible preview, waits for the shells to close and completes the
new deal in four turns. Each miss costs one unit of air.

The tour then chooses Next twice. Each time it reads the new four-second
preview, checks that every card is hidden before playing, and clears the
12- and 16-card boards in six and eight turns respectively.
