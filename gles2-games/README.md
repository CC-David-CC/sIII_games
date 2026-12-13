# Galaxy S III arcade

The [latest phone run](checks/showcase/README.md) covers Games 01–51. Use the [playtest guide](checks/README.md) to build the tester archive or reproduce the checks.

Each numbered directory is an Android project. Keep the sibling `core` library in place when building. The [qualification tracker](PROGRESS.md) lists the current status, known issues, device measurements and evidence for each game. The game links below open the original design briefs.

The target is a Galaxy S III SPH-L710 running Android 7.1.2, API 25, at 720 × 1280. Renderers use OpenGL ES 2.0 or Android's hardware-accelerated Canvas. Builds use JDK 17 and Android SDK 36.

## Build one game

From this directory, with the SDK configured and an authorized phone connected

```sh
cd 17-beat-lanes
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Run the model tests

Run `python3 check_models.py` with JDK 17 to exercise the game logic across all projects. See [model checks](MODELS.md) for individual game selection and coverage.

## Reproduce a device test

For games with a tour, see the game's `tests/README.md`. For example, from the Beat Lanes directory

```sh
python3 ../verify_tour.py 17 --output /tmp/beat-check
```

Use an unlocked, idle phone in portrait and a fresh output directory. The test installs separate app and runner packages and saves screenshots and telemetry. Most tours inject touchscreen events. Game 42 also replays recorded driving commands. Rebuild without `-PtourTest` before installing the regular APK again. Automated play verifies specific routes and input behavior. Comfort, enjoyment and sound quality still need human feedback.

For repeat testing, add `--runs 2` to start the tour twice. Add `--fresh` to reset the isolated test save before each run. The regular app and its save remain separate. Screenshots from a failed run are retained when available.

## 01–06 · First games

| Game | What you do | Technical focus |
| --- | --- | --- |
| [01. Tap-to-Dodge](01-tap-to-dodge/GOALS.txt) | Dodge hazards on three courier routes. | Touch events, elapsed time, and collision |
| [02. Clockwork Workshop](02-clockwork-workshop/GOALS.txt) | Tap out gears and buy an automatic press. | Timed production and saved progress |
| [03. Paddle Duel](03-paddle-duel/GOALS.txt) | Drag a paddle and beat a computer opponent. | Touch coordinates and rebounds |
| [04. Orchard Snake](04-orchard-snake/GOALS.txt) | Collect apples across three orchards. | Fixed movement ticks and grid occupancy |
| [05. Memory Pairs](05-memory-pairs/GOALS.txt) | Match four, six or eight pairs of sea creatures. | Sprite sheets and reveal timing |
| [06. Brick Breaker](06-brick-breaker/GOALS.txt) | Break five walls using rebound angles and blast chains. | Ball collision and brick drawing |

## 07–12 · Boards, cards, and words

| Game | What you do | Technical focus |
| --- | --- | --- |
| [07. Sliding Picture](07-sliding-picture/GOALS.txt) | Restore three illustrations with sliding tiles. | Artwork, solvable shuffles and hints |
| [08. Crate Keeper](08-crate-keeper/GOALS.txt) | Deliver two crates in each of nine rooms. | Layered tile maps and undo |
| [09. Pocket Nonogram](09-pocket-nonogram/GOALS.txt) | Solve twelve stitched pictures up to seven by seven. | Clue layout and precise grid input |
| [10. Word Trail](10-word-trail/GOALS.txt) | Trace the hidden words through adjacent letters. | Drag paths and word lookup |
| [11. Golf Solitaire](11-golf-solitaire/GOALS.txt) | Clear six deals by playing the next higher or lower card. | Card piles, draw order, and move rules |
| [12. Gem Swap](12-gem-swap/GOALS.txt) | Plan swaps and cascades across eight mines. | Match detection and cascades |

## 13–18 · Action, sports, and rhythm

| Game | What you do | Technical focus |
| --- | --- | --- |
| [13. One-Button Platformer](13-one-button-platformer/GOALS.txt) | Guide a red panda across six mountain mail routes. | Gravity, landings, and a scrolling camera |
| [14. Top-Down Space Shooter](14-top-down-space-shooter/GOALS.txt) | Dodge pulses through five waves and face the guardian. | Sprite batching and bullet reuse |
| [15. River Crossing](15-river-crossing/GOALS.txt) | Ride logs and make firefly detours on five crossings. | Moving platforms and relative motion |
| [16. Flick Curling](16-flick-curling/GOALS.txt) | Try six drills or share the phone for a three-end match. | Touch aiming, friction, and circle contact |
| [17. Beat Lanes](17-beat-lanes/GOALS.txt) | Learn four lanes, rehearse slowly and play eight songs. | Audio timing and touch timestamps |
| [18. Shadow Patrol](18-shadow-patrol/GOALS.txt) | Sneak past the owl patrols to collect six seals. | Line of sight and translucent geometry |

## 19–24 · Strategy, exploration, and simulation

| Game | What you do | Technical focus |
| --- | --- | --- |
| [19. Pocket Pet](19-pocket-pet/GOALS.txt) | Feed Willow, catch yarn and unlock new rooms over six days. | Timed state changes and sprite animation |
| [20. Switchyard](20-switchyard/GOALS.txt) | Plan switch changes across five railway shifts. | Track graphs and switch occupancy |
| [21. Garden Defense](21-garden-defense/GOALS.txt) | Protect the vault through twelve waves across three gardens. | Waypoints, targeting, and wave budgets |
| [22. Island Tactics](22-island-tactics/GOALS.txt) | Race scouts across six islands or play a local cup. | Movement costs and turn ownership |
| [23. Lantern Dungeon](23-lantern-dungeon/GOALS.txt) | Find the key and a crystal in each of six seeded dungeons. | Seeded maps, reachability, and turn order |
| [24. Tile Town](24-tile-town/GOALS.txt) | Build a connected settlement on five different sites. | Grid connectivity and simulation ticks |

## 25–28 · Physics and the first 3D scenes

| Game | What you do | Technical focus |
| --- | --- | --- |
| [25. Hill Climb Trial](25-hill-climb-trial/GOALS.txt) | Manage throttle and land jumps across six courses. | Terrain sampling and chassis motion |
| [26. Pocket Pinball](26-pocket-pinball/GOALS.txt) | Catch, aim and light targets on five tables. | Multitouch and fast moving collisions |
| [27. Stack the Skyline](27-stack-the-skyline/GOALS.txt) | Stack six to thirteen floors using five approach patterns. | A first 3D scene with depth testing |
| [28. 3D Marble Maze](28-3d-marble-maze/GOALS.txt) | Roll through six mazes with tilt or a touch stick. | Accelerometer input and perspective rendering |

## 29–32 · 3D courses and exploration

| Game | What you do | Technical focus |
| --- | --- | --- |
| [29. Mini Golf 3D](29-mini-golf-3d/GOALS.txt) | Read the banks and sink putts on nine holes. | Picking a point on a 3D playing surface |
| [30. First-Person Key Hunt](30-first-person-key-hunt/GOALS.txt) | Find keys and crystals in six first-person maps. | First-person camera and wall collision |
| [31. Kart Time Trial](31-kart-time-trial/GOALS.txt) | Brake through hairpins and set lap records on three circuits. | Chase camera and ordered checkpoints |
| [32. Thermal Glider](32-thermal-glider/GOALS.txt) | Use rising air to reach the landing zone on six flights. | 3D flight and a bounded terrain budget |


## 33 · Detective stories

| Game | What you do | Technical focus |
| --- | --- | --- |
| [33. Last Train Home](33-last-train-home/GOALS.txt) | Compare testimony, tickets and physical evidence to solve three cases aboard a night train. | Evidence links, branching decisions and persistent case notes |

## 34–40 · Family games

See the [family guide](FAMILY.md) for ideas for playing together, from copying a sound to comparing puzzle solutions.

| Game | What you do | Controls |
| --- | --- | --- |
| [34. Whistle Woods](34-whistle-woods/GOALS.txt) | Connect tracks and collect woodland passengers on twelve routes. | Slide a tile, undo or ask for a hint. |
| [35. Otter Rapids](35-otter-rapids/GOALS.txt) | Bring ducklings together on six stretches of river. | Drag the raft or choose tilt. |
| [36. Parking Picnic](36-parking-picnic/GOALS.txt) | Clear a path for the food van. | Slide vehicles along their lanes. |
| [37. Moon Bounce](37-moon-bounce/GOALS.txt) | Help a pair of circus mice reach the stars. | Slide the seesaw to catch a mouse. |
| [38. Parade Pals](38-parade-pals/GOALS.txt) | Follow the band through five marches. | Echo the conductor with shape or letter pads. |
| [39. Tinker Treehouse](39-tinker-treehouse/GOALS.txt) | Trigger a chain reaction or build a machine of your own. | Arrange gadgets, run the machine and adjust. |
| [40. Firefly Choir](40-firefly-choir/GOALS.txt) | Compose a tune, copy a duet or finish a pattern. | Tap a singer and watch for its light. |

## 41–43 · The lighthouse and the waterfront

| Game | What you do | Controls |
| --- | --- | --- |
| [41. The Fourth Keeper](41-the-fourth-keeper/GOALS.txt) | Work with up to three echoes of your past decisions to light a lighthouse across twelve floors. | Tap a destination or winch, keep a recording and drag the clock in Review. |
| [Game 42](42-game-42/GOALS.txt) | Choose your own streets in Free Drive or race the clock in six city driving events. | Drag to steer with one thumb and slide between accelerator, brake and handbrake with the other. |
| [43. Second Shift](43-second-shift/GOALS.txt) | Deliver parts, ride through the harbor and see who remembers the breakdown under Sail Bridge. | Walk with the circle, drag to look, tap Enter, steer and use the pedals. [Field guide](43-second-shift/tests/CITY.md). |

## 44–50 · Picture play

The [family guide](FAMILY.md) includes age suggestions and ways to play together. Each game runs offline in its own app.

| Game | What to do | First touch |
| --- | --- | --- |
| [44. Shape Harbor](44-shape-harbor/GOALS.txt) | Help the otter captain complete 18 island pictures. | Drag the circle to its hollow or tap the two in either order. |
| [45. Hide and Peep](45-hide-and-peep/GOALS.txt) | Uncover animals in their habitats and match their calls. | Tap a hiding place. |
| [46. Paint Puddle](46-paint-puddle/GOALS.txt) | Paint, save drawings and earn stamps by mixing colors. | Draw anywhere on the paper. |
| [47. Snack Safari](47-snack-safari/GOALS.txt) | Count portions and share food with hungry animals. | Tap the elephant. |
| [48. Button Buggy](48-button-buggy/GOALS.txt) | Test a custom buggy on six trails. Adjust the parts if it stalls. | Pick parts in the workshop, then ride. |
| [49. Pocket Band](49-pocket-band/GOALS.txt) | Experiment with instruments and record a loop. | Tap a pad to play. |
| [50. The Lantern Map](50-the-lantern-map/GOALS.txt) | Help a fox find six endings in three picture stories. | Pick a friend and find three glowing objects. |

## 51 · Sudoku

| Game | What you do | Controls |
| --- | --- | --- |
| [51. Sudoku](51-sudoku/GOALS.txt) | Solve 270 puzzles on 6 × 6, 10 × 10 and 16 × 16 grids. Every grid uses zero. | Tap or slide to a cell. Use Notes, Zoom or a two-stage hint. |
