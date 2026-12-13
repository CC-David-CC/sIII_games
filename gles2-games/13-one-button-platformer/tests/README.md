# Mountain Mail checks

From the game directory with JDK 17

```sh
sh tests/check.sh
./gradlew :app:assembleDebug
python3 ../verify_tour.py 13 --output /tmp/mountain-tour
```

RunTest drives the production runner through full courses at all 57 offsets from 38 ticks before an edge to 18 ticks past it, including an extra tap 24 ticks after launch. There are also 800 runs per course varying each jump separately. One tick is 1/120 second in normal play. The resulting 467 ms cue window includes the width of the boots and a brief grace period. The simulation separately tests every sun, expired grace, the landing buffer, falls, restarting, practice checkpoints and serialization.

MailTour uses the visible jump prompt's screen-reader equivalent and normal touchscreen events. It waits before tapping, clears all six courses, checks an extra midair tap, pauses, misses a gap and retries, then misses the second gap in slow practice and retries from the previous ledge. No instrumentation commands set the runner's state. The script tests feasibility and timing. It does not measure subjective difficulty.

Use `python3 tests/music.py` to reproduce the packaged PCM clips. These effects and loop are original synthesized audio.

On the S III, select each of the six courses on the map. Capture the menu
at each of the six times of day. Relaunch with Lantern Peak selected as well.
Run `python3 tests/contrast.py /path/to/menu-*.png` with Pillow on the host.
The title and subtitle must both maintain a contrast ratio of at least 4.5
against the sign. The old dark type on the night course measured 1.41.
