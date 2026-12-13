# Checking Sudoku

Run these commands from `gles2-games` with Java 17, SDK 36 and the authorized portrait S III.

```sh
python3 check_models.py 51 -v
python3 verify_tour.py 51 --fresh --runs 2 --output "$(mktemp -d)"
python3 verify_restore.py 51 --output "$(mktemp -d)"
cd 51-sudoku
./gradlew :app:assembleDebug
```

The Android commands target the isolated `.tour` package. Build the normal APK without the test flag before installing it.

- BookCheck independently counts solutions with exact cover. It rejects zero and multiple solutions, checks clue immutability and completes every puzzle through real hint steps.
- SessionCheck checks peer collisions, zero and F, automatic note removal, undo and redo across process saves, edit branches, checksum failures, truncation, stale identities, 512-step history rollover and 15,000 seeded actions.
- SudokuTour uses Android pointer events and on-screen labels. It plays recorded entries on the first puzzle of each size at Gentle, Steady and Tricky difficulty and tests cancellation, clues, conflicts, erase, undo, redo, notes, zoom, restart and progress. It also requests a hint on puzzle 270 and verifies reopening wins does not inflate completion counts. It has no direct board writes. Check the captured screens for visibility and contrast.
- The process replacement check enters 1 in row 1 column 4, adds a pencilled 0 in row 3 column 5 and backgrounds the game. Compare the resumed board with the earlier image. The timer should remain frozen while paused.

## Rebuilding the book

The checked-in text file has one row-major puzzle per line. A dot represents a blank. Never change the lines in place in a published book without a save migration. The seed is fixed and the generator runs on the host. From `51-sudoku` run the following.

```sh
out=$(mktemp -d)
javac -d "$out" app/src/main/java/com/ksu/phonegames/sudoku/Puzzle.java tests/tools/MakeBook.java
java -Xmx192m -cp "$out" com.ksu.phonegames.sudoku.MakeBook "$out/puzzles.txt"
cmp "$out/puzzles.txt" app/src/main/res/raw/puzzles.txt
```

Each grid begins with a valid permutation and balanced swaps. Removing a clue requires a chain of forced singles that completes the grid. A single is either the only candidate in a cell or the only place in a row, column or box for a symbol. Tricky puzzles require a unit deduction in that chain. Difficulty describes the construction, and players may find different shortcuts. Recreate the four original audio cues with `python3 tests/tools/Chimes.py`.
