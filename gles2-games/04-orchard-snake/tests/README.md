# Orchard Snake checks

Use JDK 17 in the game directory.

```sh
out=$(mktemp -d)
javac -d "$out" app/src/main/java/com/ksu/phonegames/orchard_snake/Orchard.java tests/OrchardTest.java
java -cp "$out" com.ksu.phonegames.orchard_snake.OrchardTest
```

The test replays one legal turn per tick and checks all three goals, growth, reversal, a second input in one tick, fence, tree, body and moving tail, plus 5,000 shuffled openings. The authored paths are examples for testing. A player's detour may place their own tail on the next fruit position, in which case an unoccupied cell is selected.

Use the unlocked S III in portrait with the separate instrumentation application.

```sh
python3 ../verify_tour.py 04 --output /tmp/orchard-check
```

The tour tests a reversal, fruit, fence loss, retry, pause, resume, swipes and direction keys. It reads the current move number from the accessible equivalent of the HUD to time a memorized route. This tests timing and control handling on known paths, without forcing fruit or manipulating the snake.
