# The Lantern Map

From gles2-games, with an authorized S III for the last two commands

```sh
python3 check_models.py 50 -v
logs=$(mktemp -d)
python3 verify_tour.py 50 --fresh --output "$logs"
python3 verify_restore.py 50 --output "$logs/restore"
```

The JVM test checks all six endings, all search permutations, misses, the order of each song, construction steps, bookmarks and invalid data. The isolated Android test sends touchscreen events at known picture coordinates. It plays all six tunes and endings, checks the result through accessibility descriptions, deliberately tries a wrong note and pauses mid-song. Compare the final map with the empty map. The restore test finds one acorn, sends the game Home and replaces the background process. Check the new process opens paused with one acorn found and that resuming keeps the other two in their original positions.

From this folder, use `python3 tests/audio.py` to regenerate the sound resources and `./gradlew --offline :app:assembleDebug` for the independent APK without instrumentation. For a human test, try an entire route muted without giving instructions. Ask which part of the story a different choice might change. Watch for accidental presses on the map or the wrong note after a repeated symbol.
