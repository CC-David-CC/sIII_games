# Galaxy S III playtest results

This is a candidate for a two-week human playtest. No game has independent first-player acceptance yet. The first 43 games were checked at the previous handoff, `72e95d1`. Games 44–50 were added in `86101aa`. Game 51 was added to the `92f38ad` handoff and is identified by its input and APK hashes in the inventory. The test phone was an SPH-L710 with Android 7.1.2, a 720 × 1280 display and Adreno 225 graphics.

[Per-game phone results](phones.csv)  ·  [Source and test instructions](../README.md)  ·  [Workbook guide](../START-HERE.txt)  ·  [JVM results](models.txt)

## What changed

- [Games 01–14](../../01-tap-to-dodge/SHOWCASE.md) include new court surfaces, two queued turns in Orchard Snake, rescue from unsolvable crate positions and clearer practice feedback.
- [Games 15–29](../../15-river-crossing/SHOWCASE.md) include linked beat cues, a new activity and collectibles for Willow, construction previews, bank-shot aids and tilt calibration checks.
- [Games 30–41](../../30-first-person-key-hunt/SHOWCASE.md) include kart corner signs, stronger directional cues, clue tracking, puzzle hints and a guide that follows actual keeper orders.
- [Game 42](../../42-game-42/tests/RENDER.md) and [Game 43](../../43-second-shift/tests/CITY.md) share new harbor detail and car paint. Free drive identifies the road and surface. Second Shift improves pedestrian routing, arrival prompts and replay accuracy.
- [Games 44–50](../../FAMILY.md#picture-play-and-making-things) add shape sorting, animal calls, painting, counting, a vehicle workshop, a musical playground and three illustrated stories.

- [Game 51](../../51-sudoku/GOALS.txt) adds 270 Sudoku puzzles. The two clean touch runs and the qualification run each completed the first Gentle board at all three sizes. See [the library](51-sudoku/menu.png), [enlarged pencil marks](51-sudoku/zoom.png), [a Hex win](51-sudoku/hexwin.png) and [the restoration check](51-sudoku/51.txt).

## Evidence and limits

| Check | Result | Scope |
|---|---|---|
| Production models | Passed | 74 checks across all 51 games, including randomized and scripted cases. |
| Android instrumentation | Passed, 60 methods across 51 titles | The isolated test package for each game used automated controls. Some tests read screen labels, use memorized input or play model recordings. |
| Process recreation | Passed, 51/51 | A separate pass opened each isolated game, tapped into play, sent it Home, killed that UID's background process and relaunched. We compared the two captures. This tests a specific early state per title. |
| Regular apps | 51 installed hashes, one new launch and 50 prior launches | See the [APK inventory](builds.csv). The expansion checked the prior signed inventory before adding any apps. |
| Human testing | Pending | First impressions, enjoyment, accessibility, speaker latency, real tilt, multi-day progress and live presentation need people. The workbook begins with zero human credits. |

The 51-game host suite ran together. Games 01–50 retain earlier isolated tours and process checks. The Sudoku handoff verified their input fingerprints and hashes and left their saves alone. See the [picture game evidence](picture/README.md) and [Sudoku review](../../51-sudoku/REVIEW.txt). The workbook is optional for a single tester.

The phone table marks **Review** for follow-up even when the automated route passed. The time column counts Android test execution and excludes builds and process checks. FPS samples in that file come from individual games' own logs. They can include pauses or menus. They do not measure unique screen presentations. Blank fields mean no sample. The captures included here and in the gallery were taken on the physical S III in isolated packages.

## Issues that changed the release

- [Paddle Duel](extended/duel-first.txt) reached the 160-second limit against Nico. The repeated shot pattern produced unusually long rallies. Nico now changes his return width, a preview teaches aimed shots, and the controller plays to open space. All 2,000 seeded JVM matches and the [three-rival device replay](extended/duel-after.txt) finished within the unchanged limits.
- [Parade Pals](extended/parade-first.txt) hit 19 of 20 notes on song five after the target began lighting earlier. The tour now aims near the center of the beat instead of pressing immediately. The requirement is still a full score. The [retest](extended/parade-after.txt) logged all 64 notes on the beat, including 20/20 on the finale.
- Stack the Skyline logged [23–27 draws/s](extended/sky-before.txt) with new per-pixel office lighting. A small repeating window texture and three visible cube faces brought the [same five towers](extended/sky-after.txt) to 58–60 draws/s. All five completed on the phone.
- [Beat Lanes](extended/beats.txt) played all eight scores, calibration, intentional misses and slow two-thumb rehearsal. [Kart Time Trial](extended/kart.txt) finished all nine laps without a rail hit. A driver following a recommendation is evidence that a line is possible. Ask a newcomer how well the hairpin reads at speed.
- In [Second Shift](../../43-second-shift/trainer/showcase.txt), deployed weights with the new rules completed 30/30 host cases and missed two of 1,140 walking goals. The [fresh fit](../../43-second-shift/trainer/showcase-candidate.txt) missed five and had fewer impacts. We kept the deployed policies. Seven [SQLite tests](ledger.txt) passed with 98 simulated campaign events accepted.

## Extended S III checks

| Game | Observed on the phone |
|---|---|
| 41 | [Screen taps](extended/touch-campaign.txt) completed every floor, including the [three-echo ending](extended/won-12.png) at tick 613. A [second process](extended/touch-restore.txt) restored the interrupted final floor. |
| 42 | [Injected touches](extended/touch.log) covered two thumbs, the lesson, settings and [Stop Line](extended/touch-result.png). The [relaunch](extended/restore.log) checked the saved record. [Six timed routes](extended/campaign.log) used recorded controls. [Reverse](extended/game42-reverse.png) required a near-stop gear change. |
| 43 | [City campaign](extended/campaign.txt) ran all 12 shifts on Android with real SQLite commits and reloads. This used a scripted controller. [Contacts](extended/collision.txt), [audio interruption](extended/interrupt.txt) and [reverse](extended/secondshift-reverse.png) were separate tests. Compare the same view at [flat](extended/quality0.png), [shop](extended/quality1.png) and [finished](extended/quality2.png) settings. |

## Display timing

Each measured run followed two minutes of warmup. The table uses the physical phone's presentation timestamps. The floor of 24 frames in a sliding second allows individual slow frames. The original stricter tests also check frame spacing and long interruptions.

| Game | Measured time | Displayed FPS | Slowest 1 s | Worst 10 s | First / last | p95 / p99 / longest gap (ms) |
|---|---|---|---|---|---|---|
| [41](extended/41/summary.json) | 10 min | 30.16 | 27 | 29.5 | 30.15 / 30.13 | 49.66 / 66.17 / 82.86 |
| [42](extended/42/summary.json) | 15 min | 30.21 | 26 | 29.9 | 30.20 / 30.22 | 49.72 / 49.87 / 117.14 |
| [43](extended/43/summary.json) | 15 min | 30.20 | 26 | 29.8 | 30.20 / 30.21 | 49.69 / 66.20 / 86.49 |

First and last cover two minutes for 41 and five minutes for 42 and 43. The 10-second window slides continuously for 41 and in one-second increments for 42 and 43. See phone metadata for [41](extended/41/meta.json), [42](extended/42/meta.json) and [43](extended/43/meta.json).

All three cleared the revised sliding-second floor. **All three missed the original 35 ms p95 target**, and 41 and 43 also exceeded 51 ms at p99. Game 42 had a single 117 ms presentation gap at 257.49 seconds despite no dropped simulation time. Those misses are still open. Equivalent long presentation traces for 01–40 are unverified.

Second Shift's [first run](extended/43/first-summary.json) flagged a duplicate pose, so its pacing verdict was unverified. The GL request change folds delayed callbacks into one draw of the latest state. The full repeat had zero duplicated pose clocks and zero dropped simulation time. Its [activity log](extended/43/activity.json) observed 87 identities running policies and a median of 86 active per sampling interval. Peak sampled PSS was 65,272 KiB. The reverse and art captures predate this scheduling change. The repeated play tour, gear, collision, campaign, audio and pacing checks used the updated renderer.

The [workload checklist](extended/completed.txt) records whether a test finished successfully. The timing verdict is separate. The first-pass failures and the repeat results are retained. Match the exact regular APK used by testers through the build inventory. The benchmark metadata identifies the isolated packages.

## Screens from the phone

<table><tr><td><a href="01.png"><img src="01.png" width="145" alt="Tap to Dodge" /></a><br/>01 · Tap to Dodge</td><td><a href="02.png"><img src="02.png" width="145" alt="Clockwork Workshop" /></a><br/>02 · Clockwork Workshop</td><td><a href="03.png"><img src="03.png" width="145" alt="Paddle Duel" /></a><br/>03 · Paddle Duel</td><td><a href="04.png"><img src="04.png" width="145" alt="Orchard Snake" /></a><br/>04 · Orchard Snake</td></tr></table>

<table><tr><td><a href="05.png"><img src="05.png" width="145" alt="Memory Pairs" /></a><br/>05 · Memory Pairs</td><td><a href="06.png"><img src="06.png" width="145" alt="Brick Breaker" /></a><br/>06 · Brick Breaker</td><td><a href="07.png"><img src="07.png" width="145" alt="Sliding Picture" /></a><br/>07 · Sliding Picture</td><td><a href="08.png"><img src="08.png" width="145" alt="Crate Keeper" /></a><br/>08 · Crate Keeper</td></tr></table>

<table><tr><td><a href="09.png"><img src="09.png" width="145" alt="Pocket Nonogram" /></a><br/>09 · Pocket Nonogram</td><td><a href="10.png"><img src="10.png" width="145" alt="Word Trail" /></a><br/>10 · Word Trail</td><td><a href="11.png"><img src="11.png" width="145" alt="Golf Solitaire" /></a><br/>11 · Golf Solitaire</td><td><a href="12.png"><img src="12.png" width="145" alt="Gem Swap" /></a><br/>12 · Gem Swap</td></tr></table>

<table><tr><td><a href="13.png"><img src="13.png" width="145" alt="One-Button Platformer" /></a><br/>13 · One-Button Platformer</td><td><a href="14.png"><img src="14.png" width="145" alt="Top-Down Space Shooter" /></a><br/>14 · Top-Down Space Shooter</td><td><a href="15.png"><img src="15.png" width="145" alt="River Crossing" /></a><br/>15 · River Crossing</td><td><a href="16.png"><img src="16.png" width="145" alt="Flick Curling" /></a><br/>16 · Flick Curling</td></tr></table>

<table><tr><td><a href="17.png"><img src="17.png" width="145" alt="Beat Lanes" /></a><br/>17 · Beat Lanes</td><td><a href="18.png"><img src="18.png" width="145" alt="Shadow Patrol" /></a><br/>18 · Shadow Patrol</td><td><a href="19.png"><img src="19.png" width="145" alt="Pocket Pet" /></a><br/>19 · Pocket Pet</td><td><a href="20.png"><img src="20.png" width="145" alt="Switchyard" /></a><br/>20 · Switchyard</td></tr></table>

<table><tr><td><a href="21.png"><img src="21.png" width="145" alt="Garden Defense" /></a><br/>21 · Garden Defense</td><td><a href="22.png"><img src="22.png" width="145" alt="Island Tactics" /></a><br/>22 · Island Tactics</td><td><a href="23.png"><img src="23.png" width="145" alt="Lantern Dungeon" /></a><br/>23 · Lantern Dungeon</td><td><a href="24.png"><img src="24.png" width="145" alt="Tile Town" /></a><br/>24 · Tile Town</td></tr></table>

<table><tr><td><a href="25.png"><img src="25.png" width="145" alt="Hill Climb" /></a><br/>25 · Hill Climb</td><td><a href="26.png"><img src="26.png" width="145" alt="Pocket Pinball" /></a><br/>26 · Pocket Pinball</td><td><a href="27.png"><img src="27.png" width="145" alt="Stack Skyline" /></a><br/>27 · Stack Skyline</td><td><a href="28.png"><img src="28.png" width="145" alt="Marble Maze" /></a><br/>28 · Marble Maze</td></tr></table>

<table><tr><td><a href="29.png"><img src="29.png" width="145" alt="Mini Golf 3D" /></a><br/>29 · Mini Golf 3D</td><td><a href="30.png"><img src="30.png" width="145" alt="Key Hunt" /></a><br/>30 · Key Hunt</td><td><a href="31.png"><img src="31.png" width="145" alt="Kart Time Trial" /></a><br/>31 · Kart Time Trial</td><td><a href="32.png"><img src="32.png" width="145" alt="Thermal Glider" /></a><br/>32 · Thermal Glider</td></tr></table>

<table><tr><td><a href="33.png"><img src="33.png" width="145" alt="Last Train Home" /></a><br/>33 · Last Train Home</td><td><a href="34.png"><img src="34.png" width="145" alt="Whistle Woods" /></a><br/>34 · Whistle Woods</td><td><a href="35.png"><img src="35.png" width="145" alt="Otter Rapids" /></a><br/>35 · Otter Rapids</td><td><a href="36.png"><img src="36.png" width="145" alt="Parking Picnic" /></a><br/>36 · Parking Picnic</td></tr></table>

<table><tr><td><a href="37.png"><img src="37.png" width="145" alt="Moon Bounce" /></a><br/>37 · Moon Bounce</td><td><a href="38.png"><img src="38.png" width="145" alt="Parade Pals" /></a><br/>38 · Parade Pals</td><td><a href="39.png"><img src="39.png" width="145" alt="Tinker Treehouse" /></a><br/>39 · Tinker Treehouse</td><td><a href="40.png"><img src="40.png" width="145" alt="Firefly Choir" /></a><br/>40 · Firefly Choir</td></tr></table>

<table><tr><td><a href="41.png"><img src="41.png" width="145" alt="Game 41 • The Fourth Keeper" /></a><br/>41 · Game 41 • The Fourth Keeper</td><td><a href="42.png"><img src="42.png" width="145" alt="Game 42 • Harbor drive" /></a><br/>42 · Game 42 • Harbor drive</td><td><a href="43.png"><img src="43.png" width="145" alt="Game 43 • Second Shift" /></a><br/>43 · Game 43 • Second Shift</td></tr></table>

<table><tr><td><a href="44.png"><img src="44.png" width="145" alt="Shape Harbor" /></a><br/>44 · Shape Harbor</td><td><a href="45.png"><img src="45.png" width="145" alt="Hide and Peep" /></a><br/>45 · Hide and Peep</td><td><a href="46.png"><img src="46.png" width="145" alt="Paint Puddle" /></a><br/>46 · Paint Puddle</td><td><a href="47.png"><img src="47.png" width="145" alt="Snack Safari" /></a><br/>47 · Snack Safari</td></tr></table>

<table><tr><td><a href="48.png"><img src="48.png" width="145" alt="Button Buggy" /></a><br/>48 · Button Buggy</td><td><a href="49.png"><img src="49.png" width="145" alt="Pocket Band" /></a><br/>49 · Pocket Band</td><td><a href="50.png"><img src="50.png" width="145" alt="The Lantern Map" /></a><br/>50 · The Lantern Map</td><td><a href="51.png"><img src="51.png" width="145" alt="Sudoku" /></a><br/>51 · Sudoku</td></tr></table>
