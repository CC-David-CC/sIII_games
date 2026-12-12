# Galaxy S III arcade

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

Use an unlocked, idle phone in portrait and a fresh output directory. The test installs separate app and runner packages, drives ordinary touchscreen events and saves screenshots and telemetry. Rebuild without `-PtourTest` before installing the regular APK again. Automated play verifies specific routes and input behavior. Comfort, enjoyment and sound quality still need human feedback.

## 01–06 · First games

| Game | What you do | Technical focus |
| --- | --- | --- |
| [01. Tap-to-Dodge](01-tap-to-dodge/GOALS.txt) | Dodge hazards on three courier routes. | Touch events, elapsed time, and collision |
| [02. Clockwork Workshop](02-clockwork-workshop/GOALS.txt) | Tap out gears and buy an automatic press. | Timed production and saved progress |
| [03. Paddle Duel](03-paddle-duel/GOALS.txt) | Drag a paddle and beat a computer opponent. | Touch coordinates and rebounds |
| [04. Orchard Snake](04-orchard-snake/GOALS.txt) | Collect apples across three orchards. | Fixed movement ticks and grid occupancy |
| [05. Memory Pairs](05-memory-pairs/GOALS.txt) | Match four, six or eight pairs of sea creatures. | Sprite sheets and reveal timing |
| [06. Brick Breaker](06-brick-breaker/GOALS.txt) | Clear a wall of bricks with three balls. | Ball collision and brick drawing |

## 07–12 · Boards, cards, and words

| Game | What you do | Technical focus |
| --- | --- | --- |
| [07. Sliding Picture](07-sliding-picture/GOALS.txt) | Reassemble a picture by sliding its tiles. | Texture coordinates and solvable shuffles |
| [08. Crate Keeper](08-crate-keeper/GOALS.txt) | Deliver two crates in each of nine rooms. | Layered tile maps and undo |
| [09. Pocket Nonogram](09-pocket-nonogram/GOALS.txt) | Solve twelve stitched pictures up to seven by seven. | Clue layout and precise grid input |
| [10. Word Trail](10-word-trail/GOALS.txt) | Trace the hidden words through adjacent letters. | Drag paths and word lookup |
| [11. Golf Solitaire](11-golf-solitaire/GOALS.txt) | Clear seven columns onto a single discard pile. | Card piles, draw order, and move rules |
| [12. Gem Swap](12-gem-swap/GOALS.txt) | Clear twenty gems within ten swaps. | Match detection and cascades |

## 13–18 · Action, sports, and rhythm

| Game | What you do | Technical focus |
| --- | --- | --- |
| [13. One-Button Platformer](13-one-button-platformer/GOALS.txt) | Time jumps along an auto-scrolling course. | Gravity, landings, and a scrolling camera |
| [14. Top-Down Space Shooter](14-top-down-space-shooter/GOALS.txt) | Steer a ship through three waves of drones. | Sprite batching and bullet reuse |
| [15. River Crossing](15-river-crossing/GOALS.txt) | Hop across traffic and ride logs to the far bank. | Moving platforms and relative motion |
| [16. Flick Curling](16-flick-curling/GOALS.txt) | Take turns sliding stones toward the center of a target. | Touch aiming, friction, and circle contact |
| [17. Beat Lanes](17-beat-lanes/GOALS.txt) | Learn four lanes, rehearse slowly and play eight songs. | Audio timing and touch timestamps |
| [18. Shadow Patrol](18-shadow-patrol/GOALS.txt) | Slip past two guards and reach the exit. | Line of sight and translucent geometry |

## 19–24 · Strategy, exploration, and simulation

| Game | What you do | Technical focus |
| --- | --- | --- |
| [19. Pocket Pet](19-pocket-pet/GOALS.txt) | Feed, play with, and settle a small creature. | Timed state changes and sprite animation |
| [20. Switchyard](20-switchyard/GOALS.txt) | Route trains through junctions to their matching depots. | Track graphs and switch occupancy |
| [21. Garden Defense](21-garden-defense/GOALS.txt) | Place sprinklers to protect a seed vault from beetles. | Waypoints, targeting, and wave budgets |
| [22. Island Tactics](22-island-tactics/GOALS.txt) | Outmaneuver another player on a small island. | Movement costs and turn ownership |
| [23. Lantern Dungeon](23-lantern-dungeon/GOALS.txt) | Find a key and escape a different dungeon each run. | Seeded maps, reachability, and turn order |
| [24. Tile Town](24-tile-town/GOALS.txt) | Grow a connected settlement within a building budget. | Grid connectivity and simulation ticks |

## 25–28 · Physics and the first 3D scenes

| Game | What you do | Technical focus |
| --- | --- | --- |
| [25. Hill Climb Trial](25-hill-climb-trial/GOALS.txt) | Drive a two-wheel buggy over a bumpy course. | Terrain sampling and chassis motion |
| [26. Pocket Pinball](26-pocket-pinball/GOALS.txt) | Keep a ball in play with two thumb-operated flippers. | Multitouch and fast moving collisions |
| [27. Stack the Skyline](27-stack-the-skyline/GOALS.txt) | Stop sliding blocks to build a ten-floor tower. | A first 3D scene with depth testing |
| [28. 3D Marble Maze](28-3d-marble-maze/GOALS.txt) | Tilt a board to roll a marble to the exit. | Accelerometer input and perspective rendering |

## 29–32 · 3D courses and exploration

| Game | What you do | Technical focus |
| --- | --- | --- |
| [29. Mini Golf 3D](29-mini-golf-3d/GOALS.txt) | Putt through three compact holes in as few strokes as possible. | Picking a point on a 3D playing surface |
| [30. First-Person Key Hunt](30-first-person-key-hunt/GOALS.txt) | Explore a small building and unlock the exit. | First-person camera and wall collision |
| [31. Kart Time Trial](31-kart-time-trial/GOALS.txt) | Race a single kart against its best lap. | Chase camera and ordered checkpoints |
| [32. Thermal Glider](32-thermal-glider/GOALS.txt) | Ride rising air through five rings and land. | 3D flight and a bounded terrain budget |
