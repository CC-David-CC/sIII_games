# Gem Swap checks

With JDK 17 and the phone unlocked in portrait, run from this directory

```sh
mkdir -p app/build/mine
javac -d app/build/mine app/src/main/java/com/ksu/phonegames/gem_swap/Mine.java tests/MineTest.java
java -cp app/build/mine com.ksu.phonegames.gem_swap.MineTest
python3 ../verify_tour.py 12 --output /tmp/gem-tour
```

The JVM simulation chooses visible matches using target and line coverage. Tests exercise a dead board, cross intersections, reversal, losing a marked round, unlimited practice, cascade serialization and the first lesson. The percentages printed represent a simulated player making 40% random legal choices across 100 seeded attempts per board. They are not human win rates.

GemTour uses only gestures and UI status. It traces memorized routes using ordinary taps and swipes. It checks above-board rejection, cancellation, an invalid swap, pausing during a cascade, the introductory six-gem double match for one move, all eight boards, exhaustion of all twelve moves in the second mine, restart and practice. The app's dead-board recovery is tested by the JVM suite separately.
