# Crate Keeper checks

From this directory, with Python 3.9+ and JDK 17

```sh
python3 tests/rooms.py --check
out=$(mktemp -d)
javac -d "$out" app/src/main/java/com/ksu/phonegames/crate_keeper/Depot.java tests/DepotTest.java
java -cp "$out" com.ksu.phonegames.crate_keeper.DepotTest
python3 ../verify_tour.py 08 --output /tmp/keeper-run
```

The two crates are interchangeable for solving. For each possible keeper position with both crates delivered, the reverse search explores every predecessor that could have stepped or pushed into that position. The asset contains the 8 × 8 room, then a byte per combination of keeper and ordered crate cells. Zero denotes an unreachable goal. Otherwise the byte stores the minimum remaining steps plus one. Use `--generate` after changing rooms.

The JVM suite walks every route by hint, undoes and redoes each move, checks blocked pushes and a deadlock, then stresses the bounded 4,095-move undo history. The phone test uses a memorized route with swipes in odd rooms and buttons in even rooms. It separately checks the first delivery and undo, a blocked push, redo, a stuck crate, a hint, and restart. No forced levels or direct state changes are used.
