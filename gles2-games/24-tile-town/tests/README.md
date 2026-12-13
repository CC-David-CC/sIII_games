# Checking Tile Town

Run from this directory.

```sh
mkdir -p build/model
javac -d build/model app/src/main/java/com/ksu/phonegames/tile_town/Town.java tests/TownTest.java
java -cp build/model com.ksu.phonegames.tile_town.TownTest
./gradlew --offline :app:assembleDebug
```

For an unlocked S III at 720 × 1280 use a fresh output directory.

```sh
python3 ../verify_tour.py 24 --offline --output build/phone-run
```

The isolated .tour package accepts normal taps. TownTour cancels a preview, builds one disconnected home, joins it to the hall and adds a second road frontage. It checks each tax payment, reverses the last day and placement, misses a deadline, retries, clears the five sites and builds freely in practice. Keep the device untouched. This checks known plans. It does not assess how readily a new player will discover them.

Run `python3 tests/audio.py` to generate the WAV files.

## Keeping a free build

Turn on free building, select Rocky Knoll and add homes at (1,1) through
(1,5), counting from zero. Leave and restart, choose Free build and return
to that site. The last home should identify itself as disconnected. Undo it,
put a park there and visit another site. The park should still be present
when you come back. Try Clear site in Pause and select Keep building.

Each of the five sites saves its own versioned placement list and selected
tool. Replaying the list recreates Undo and connections. A checksum,
length limit and the normal building rules reject incomplete or impossible
layouts. The old challenge records use different keys. Previously unsaved
free builds cannot be reconstructed from challenge times.
