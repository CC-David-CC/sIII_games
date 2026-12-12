# Lantern Dungeon

From this project with JDK 17 and an unlocked 720 × 1280 S III, run

```sh
javac -d build/model app/src/main/java/com/ksu/phonegames/lantern_dungeon/Crypt.java tests/CryptTest.java
java -cp build/model com.ksu.phonegames.lantern_dungeon.CryptTest
python3 ../verify_tour.py 23 --offline --output "$(mktemp -d)"
```

The JVM searches tile and patrol phase together. It checks every floor tile for a damage-free route from spawn, then replays a path via the heart, crystal, key and exit. The routes are printed as up, right, down, left, wait (0 to 4). The device test uses those fixed routes via visible buttons after swipe, wall, practice, pause, loss and retry checks. These runs know the layout. They do not measure how easily a new player can discover it.

Try a seed twice. Walk toward a marked tile, then wait before entering it. Check that the ghost moves as indicated, walls cost no turns and dim visited rooms retain their landmarks. Practice contact costs no hearts and awards no records.
