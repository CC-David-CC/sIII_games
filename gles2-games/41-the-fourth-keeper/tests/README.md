# Game 41 verification

## Host JVM

Use JDK 17. Run these from `gles2-games`.

```sh
python3 check_models.py 41 -v
cd 41-the-fourth-keeper
tests/replay.sh suite --quiet
tests/replay.sh 2 tests/solutions/02.tape --compare tests/fixtures/late.tape
tests/replay.sh tests/fixtures/west-window.room tests/fixtures/west-window.tape
```

[Room format and field notes](ROOMS.md) includes all floor plans, the hand-counted opening, named replays, margins and failure cases. The checks compile production Java without Android. The test scenarios use these entry points.

| Program | Evidence |
| --- | --- |
| Discovery | Hash the same incomplete tape under early, late and absent help. Compare blocked duration, work, power and finish. |
| OrdersTest | Cut, Wait, interrupted routes, threshold clearance, occupancy, latch boundaries, final tick, clock, slots, branch and versioned saves. |
| CampaignTest | Canonical and alternate routes, schedule variations, every-tick seeks, 24 actor permutations and missing final operators. |
| Replay | Trace a command stream, compare the first field difference or check the suite. |
| WeatherTest | Validate malformed fixtures. Run 1,200 seeded attempts. Write the first failing seed and history up to failure to build/first-failure.txt. |

To rerun one seed from this directory, replace 73 with its number.

```sh
classes="$(mktemp -d)"
javac -encoding UTF-8 -d "$classes" app/src/main/java/com/ksu/phonegames/keeper41/*.java tests/*.java
java -ea -cp "$classes" com.ksu.phonegames.keeper41.WeatherTest 73
```

The original sound resources are checked in. Run `python3 tests/audio.py` to regenerate them locally.

## Touchscreen instrumentation

Use an authorized, unlocked 720 × 1280 portrait device with immersive mode available. Select one using `ANDROID_SERIAL` or `--serial`. From the game folder, the repository entry point is

```sh
(cd .. && python3 verify_tour.py 41 --fresh --runs 2 --output "$(mktemp -d)")
```

[KeeperTour](../app/src/androidTest/java/com/ksu/phonegames/keeper41/KeeperTour.java) injects Android touchscreen events and Back. It reads current screen geometry, simulation ticks and outcomes for timing and assertions. The tour calls no solver and writes no game state directly. The campaign reads the repository schedules as instrumentation-only assets and taps the same controls a player uses. The device may deliver orders a few ticks later than the host schedule. Each touch trace records the actual issued tick.

The individual workload driver builds and installs both isolated APKs, checks their hashes, clears only `com.ksu.phonegames.keeper41.tour` and writes results to an empty output directory. Pass `--installed` to use the installed pair again. Use the same pair for matched captures. Replace `tour` with the desired mode.

```sh
python3 tests/run41.py --mode tour --output "$(mktemp -d)"
```

| Mode | Checks |
| --- | --- |
| tour | Cancel, second pointer, Back, paused clock, blocked winch, late and early pressure, full timeout, timeline drag off the ruler, assisted correction, separate records, three echoes on the final floor, beam, review and activity recreation. |
| campaign | Tap through all 12 schedules and capture each win. |
| restore | Pause mid-loop on floor 12. Stop the tour process and start a second instrumentation run. Check the saved tick, paused state, echoes and finish. |
| screen | Send Home, restore the task, turn the display off, wake it, verify no catch-up. Use only when ready to unlock within 30 seconds if prompted. |
| still | Review floor 12 at ticks 150, 375, 525 and 540. Repeat with `--quality flat`, `--quality iron` and `--quality full`. |
| pace | Four active keepers, default sound, repeated lens latches and immediate Retry rewinds with no menu. Default 120 s warmup, 600 s measurement and 1 s tail. |
| seek | 100 distinct ruler taps on the 900-tick floor 12 attempt with at least 265 ms between releases. |
| drag | 100 gestures of 15 rapid moves, then a settled final move. Check the selected tick 135 ms after release. Compare 1,700 submitted positions to drawn updates. Report final move to draw latency and reject stale draws after a matching selection. These are draw callbacks only. |
| memory | Compare the same empty room before and after 100 cycles, each including Keep, Review, edit, retry and room reset. |

The [performance collector](perf/README.md) handles presentation attribution, pacing thresholds and memory evidence in the output directory's `perf` subfolder. A short diagnostic with `--warmup 5 --seconds 45` cannot qualify the full ten-minute run. Screenshot runs are separate. Injected touches, host orders and observation of first-time human players are distinct kinds of evidence.

After test builds, regenerate the ordinary application with `./gradlew :app:assembleDebug` without `-PtourTest`. Check the identity in `app/build/outputs/apk/debug/output-metadata.json` and hash `app/build/outputs/apk/debug/app-debug.apk`.
