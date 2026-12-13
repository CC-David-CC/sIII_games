# Golf Solitaire verification

Use JDK 17 from this directory.

```sh
mkdir -p build/model
javac -d build/model app/src/main/java/com/ksu/phonegames/golf_solitaire/Hand.java tests/HandTest.java
java -cp build/model com.ksu.phonegames.golf_solitaire.HandTest
python3 ../verify_tour.py 11 --offline --output /tmp/fairway-run
```

HandTest searches legal column plays and draws to find a route within the target for each hole. Digits 0 through 6 indicate columns from the left, and d draws a card. The deck checks count every card across live pile segments, remaining stock and discard. The short lesson uses a deliberate subset.

The separate S III test uses memorized routes with ordinary presses on exposed card bounds. It checks covered taps, a six on five, a king rejected on an ace, a winning run with no stock, a no-moves ending, undo, pause, retry, all six deals, a shuffle and the hint button. Scores and settings are isolated from the normal app. Audio assets are reproducible with `python3 tests/audio.py`.

The extra shuffle uses visible card counts after each attempted tap.
The test tries exposed columns from left to right, drawing if none moves.
The only accepted endings are an empty tableau or no legal moves.
A shuffled deck has no guaranteed solution.
