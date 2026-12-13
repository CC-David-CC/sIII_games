# Galaxy S III game qualification

## Collection update

The [51-game device report](checks/showcase/README.md) supersedes older results for the current builds. It separates the physical S III test runs, measured pacing and remaining checks for human players. The [two-week playtest kit](checks/README.md) is set up for one person to play and return the phone. Its workbook is optional. Earlier evidence below records prior versions.

## 51 · Sudoku

The [Sudoku review](51-sudoku/REVIEW.txt) covers all 270 solution counts, 16,140 forced entries, two fresh touch replays and a qualification replay. On the SPH-L710 the interrupted board [before backgrounding](checks/showcase/51-sudoku/51-before.png) matched the [resumed board](checks/showcase/51-sudoku/51-resumed.png) after process replacement. The regular build was added to Ages 13+ after rechecking all 50 existing packages. Long sessions and human comfort with the [magnified Hex controls](checks/showcase/51-sudoku/zoom.png) remain open.

## Earlier qualifications

The original 40-game qualification run has S III device results for games 01–40. Games 41–43 have separate entries below. See the table for individual rebuild commits and the follow-up entries for later corrections. The phone is a Samsung SPH-L710 running Android 7.1.2, API 25, at 720 × 1280. Games use hardware-accelerated Canvas or OpenGL ES 2.0.

The [baseline](https://github.com/CC-David-CC/sIII_games/commit/881f807) covered basic launch and input for the original 32. The original run covered later rebuilds and eight additions. GOALS.txt, REVIEW.txt and older FIXLOG.md files preserve earlier designs. The [catalog](README.md) and [family guide](FAMILY.md) cover the current collection.

The original device runs use scripted Android touch events. Some read on-screen cues and others know the solutions. Frame rates are samples during play. A range of five-second averages can hide individual slow frames. A passed run shows that a route worked on the test device. Human enjoyment, first-time difficulty and long sessions in individual games remain open.

## Device results

| Game | Stage | Problems and scope | Gameplay, art and audio | Device and levels | Performance | Remaining work | Commit |
| --- | --- | --- | --- | --- | --- | --- | --- |
| [01-tap-to-dodge](01-tap-to-dodge/GOALS.txt) | Device tested | See audit below | Courier runs, trains, drones, practice, audio | 3 routes plus endless sample | 59.6–60.5 FPS | Soak, restoration, human feedback | [c51c6c1](https://github.com/CC-David-CC/sIII_games/commit/c51c6c1) |
| [02-clockwork-workshop](02-clockwork-workshop/GOALS.txt) | Device tested | See audit below | Assembly, timed crafting, brass workshop, audio | 5 shifts and time trial | 59.8–60.5 FPS production | Soak and human feedback | [a5fb59d](https://github.com/CC-David-CC/sIII_games/commit/a5fb59d) |
| [03-paddle-duel](03-paddle-duel/GOALS.txt) | Device tested | See audit below | Serve and rebound physics, opponents, Cup, audio | Three opponents, Cup and practice loss | 59.6–60.5 FPS | Soak and human feedback | [350d081](https://github.com/CC-David-CC/sIII_games/commit/350d081) |
| [04-orchard-snake](04-orchard-snake/GOALS.txt) | Device tested | See audit below | Swipe, keys, routes, shuffle, new art and audio | Three rounds plus loss | 60.2–60.4 FPS | Soak, randomized mode, human feedback | [bc300a9](https://github.com/CC-David-CC/sIII_games/commit/bc300a9) |
| [05-memory-pairs](05-memory-pairs/GOALS.txt) | Device tested | Stretched symbols, no progression feedback | Sea creature atlas, flips, sound, preview and air | All sizes, challenge loss | 59.6–60.4 FPS | Challenge win, longer soak, human feedback | [f21ccbd](https://github.com/CC-David-CC/sIII_games/commit/f21ccbd) |
| [06-brick-breaker](06-brick-breaker/GOALS.txt) | Device tested | Seam ties, straight shots, score exploit | Sweep, landing cue, blast, five glass walls, music | 5 clears plus loss and practice | 59.6–60.4 FPS | Soak, human feedback | [c2726ee](https://github.com/CC-David-CC/sIII_games/commit/c2726ee) |
| [07-sliding-picture](07-sliding-picture/GOALS.txt) | Device tested | Identical tiles, missing final piece | Illustration gallery, optimal hints, sound and practice | Lesson, three optimal solves, preview | 60.2–60.5 FPS | Longer soak and human feedback | [63decab](https://github.com/CC-David-CC/sIII_games/commit/63decab) |
| [08-crate-keeper](08-crate-keeper/GOALS.txt) | Device tested | Hidden deliveries, no deadlock warning | Nine rooms, artwork, solver, undo and redo, audio | Nine optimal solves, stuck recovery | 60.0–60.2 FPS | Soak, human feedback | [6fea4a6](https://github.com/CC-David-CC/sIII_games/commit/6fea4a6) |
| [09-pocket-nonogram](09-pocket-nonogram/GOALS.txt) | Device tested | No introduction or undo | Twelve patterns, strokes, hints, album and music | All boards twice, cancel, continue | 60.2–60.4 FPS | Soak, human feedback | [cea4e83](https://github.com/CC-David-CC/sIII_games/commit/cea4e83) |
| [10-word-trail](10-word-trail/GOALS.txt) | Device tested | Ambiguous path errors | 12 boards, backtracking, practice, art and music | All 36 words plus practice | 60.4 FPS sample | Soak, human feedback | [126c92f](https://github.com/CC-David-CC/sIII_games/commit/126c92f) |
| [11-golf-solitaire](11-golf-solitaire/GOALS.txt) | Device tested | [Audit and plan](11-golf-solitaire/tests/AUDIT.md) | Readable cards, fairway artwork, six deals, undo, practice and audio | See results below | 59.0–60.4 FPS | Soak and human testing | [f6a3abe](https://github.com/CC-David-CC/sIII_games/commit/f6a3abe) |
| [12-gem-swap](12-gem-swap/GOALS.txt) | Device tested | [Audit and plan](12-gem-swap/tests/AUDIT.md) | Eight mines, combos, animated gems and chimes | See results below | 59.6–60.5 FPS | Soak and human testing | [4d544e4](https://github.com/CC-David-CC/sIII_games/commit/4d544e4) |
| [13-one-button-platformer](13-one-button-platformer/GOALS.txt) | Device tested | [Audit and plan](13-one-button-platformer/tests/AUDIT.md) | Red panda courier, cached mountain art, flower launches and synth loop | See results below | 59.8–60.4 FPS | Soak and human testing | [826fbdc](https://github.com/CC-David-CC/sIII_games/commit/826fbdc) |
| [14-top-down-space-shooter](14-top-down-space-shooter/GOALS.txt) | Device tested | See audit below | Pixel fleet, telegraphed formations, guardian, practice and synth cues | Five waves and practice loss | 60.0–60.4 FPS | Soak and human testing | [0fc4db7](https://github.com/CC-David-CC/sIII_games/commit/0fc4db7) |
| [15-river-crossing](15-river-crossing/GOALS.txt) | Device tested | [Audit and plan](15-river-crossing/tests/AUDIT.md) | Animated frog, logs, fireflies, new score and six sounds | See results below | 54.6–59.7 FPS | Soak and human testing | [511760b](https://github.com/CC-David-CC/sIII_games/commit/511760b) |
| [16-flick-curling](16-flick-curling/GOALS.txt) | Device tested | [Audit and plan](16-flick-curling/tests/AUDIT.md) | Stone physics, granite art, trajectory guide and impact sounds | See results below | 58.0–61.0 FPS | Soak and human testing | [fbf1584](https://github.com/CC-David-CC/sIII_games/commit/fbf1584) |
| [17-beat-lanes](17-beat-lanes/GOALS.txt) | Device tested | Rushed opener, conflicting clocks, false finale | Count-in, rehearsal, lesson, linked notes, backing and timing | All eight tracks plus failure, calibration and practice | 60.0–60.5 FPS | Listening, soak and human comfort | [a496bfd](https://github.com/CC-David-CC/sIII_games/commit/a496bfd) |
| [18-shadow-patrol](18-shadow-patrol/GOALS.txt) | Device tested | [Audit and plan](18-shadow-patrol/tests/AUDIT.md) | Owls and light cones, six galleries, optional seals and original score | See results below | 57.5–59.8 FPS | Soak and human testing | [b3dd643](https://github.com/CC-David-CC/sIII_games/commit/b3dd643) |
| [19-pocket-pet](19-pocket-pet/GOALS.txt) | Device tested | See audit below | New kitten sprite sheet, snack and yarn games, room palettes and purr cues | See results below | 60.0–60.5 FPS | Soak and human testing | [5acf6a6](https://github.com/CC-David-CC/sIII_games/commit/5acf6a6) |
| [20-switchyard](20-switchyard/GOALS.txt) | Device tested | [Audit and plan](20-switchyard/tests/AUDIT.md) | Illustrated mountain railway, symbol-coded trains, switch locks, sounds and slower practice | See results below | 60.2–60.5 FPS | Soak and human testing | [a182939](https://github.com/CC-David-CC/sIII_games/commit/a182939) |
| [21-garden-defense](21-garden-defense/GOALS.txt) | Device tested | [Audit and plan](21-garden-defense/tests/AUDIT.md) | Three gardens, range preview, rain, beetle art and spray effects | See results below | 60.0–60.4 FPS | Soak and human testing | [a873833](https://github.com/CC-David-CC/sIII_games/commit/a873833) |
| [22-island-tactics](22-island-tactics/GOALS.txt) | Device tested | [Audit and plan](22-island-tactics/tests/AUDIT.md) | Six maps, terrain art, local cup and sound cues | See results below | 59.8–60.4 FPS | Soak and human testing | [568f19a](https://github.com/CC-David-CC/sIII_games/commit/568f19a) |
| [23-lantern-dungeon](23-lantern-dungeon/GOALS.txt) | Device tested | See audit below | Six seeds, ghost previews, treasure, torchlight and chamber music | See results below | 57.3–60.2 FPS | Soak and human testing | [e278115](https://github.com/CC-David-CC/sIII_games/commit/e278115) |
| [24-tile-town](24-tile-town/GOALS.txt) | Device tested | [Audit and plan](24-tile-town/tests/AUDIT.md) | Five building sites, road networks, animated river, town square tune | See results below | 59.2–60.0 FPS | Soak and human testing | [1b48eed](https://github.com/CC-David-CC/sIII_games/commit/1b48eed) |
| [25-hill-climb-trial](25-hill-climb-trial/GOALS.txt) | Device tested | [Audit and plan](25-hill-climb-trial/tests/AUDIT.md) | Suspension, pitch, jumps, illustrated courses and audio | See results below | 60.2–60.4 FPS | Soak and human testing | [35cf8fc](https://github.com/CC-David-CC/sIII_games/commit/35cf8fc) |
| [26-pocket-pinball](26-pocket-pinball/GOALS.txt) | Device tested | [Audit and plan](26-pocket-pinball/tests/AUDIT.md) | Five orbital tables, animated flippers, gold ring and synth cues | See results below | 59.8–60.4 FPS | Soak and human testing | [3458323](https://github.com/CC-David-CC/sIII_games/commit/3458323) |
| [27-stack-the-skyline](27-stack-the-skyline/GOALS.txt) | Device tested | See audit below | Five motion patterns, illuminated building faces, alignment gauge, streak repair and chimes | See results below | 44.0–50.0 FPS | Soak and human testing | [87a0a79](https://github.com/CC-David-CC/sIII_games/commit/87a0a79) |
| [28-3d-marble-maze](28-3d-marble-maze/GOALS.txt) | Device tested | See audit below | Corrected tilt projection, 3D wooden boards, live neutral indicator and chimes | See results below | 59.0–60.0 FPS | Soak and human testing | [8f8c3f6](https://github.com/CC-David-CC/sIII_games/commit/8f8c3f6) |
| [29-mini-golf-3d](29-mini-golf-3d/GOALS.txt) | Device tested | [Audit and plan](29-mini-golf-3d/tests/AUDIT.md) | Nine greens, trajectory previews, timber rails and original cup sounds | See results below | 59.0–61.0 FPS | Soak and human testing | [26a73dc](https://github.com/CC-David-CC/sIII_games/commit/26a73dc) |
| [30-first-person-key-hunt](30-first-person-key-hunt/GOALS.txt) | Device tested | [Audit and plan](30-first-person-key-hunt/tests/AUDIT.md) | Six stone courtyards, auto-facing movement, manual look, map and key chimes | See results below | 59.3–60.6 FPS | Soak and human testing | [00bac80](https://github.com/CC-David-CC/sIII_games/commit/00bac80) |
| [31-kart-time-trial](31-kart-time-trial/GOALS.txt) | Device tested | See audit below | Rebuilt tracks, physics, UI, sound | Three laps per circuit via touchscreen | 59.7–60.6 FPS retest | Long soak and human feedback | [ee03a72](https://github.com/CC-David-CC/sIII_games/commit/ee03a72) |
| [32-thermal-glider](32-thermal-glider/GOALS.txt) | Device tested | See audit below | New routes, stick, sailplane, sound | Six flights twice via touch | 58.2–60.5 FPS | Soak and human feedback | [e5ddf01](https://github.com/CC-David-CC/sIII_games/commit/e5ddf01) |
| [33-last-train-home](33-last-train-home/GOALS.txt) | Device tested | [Audit and plan](33-last-train-home/tests/AUDIT.md) | Three mysteries, six portraits, 27 exhibits, six endings and an original nocturne | See results below | 32.0–59.4 FPS | Soak and human testing | [bff0b2e](https://github.com/CC-David-CC/sIII_games/commit/bff0b2e) |
| [34-whistle-woods](34-whistle-woods/GOALS.txt) | Device tested | [Audit and plan](34-whistle-woods/tests/AUDIT.md) | Sliding tracks, animal passengers, animated train rides, illustrated forest and whistle cues | See results below | 60.0–60.2 FPS | Soak and human testing | [5929e6f](https://github.com/CC-David-CC/sIII_games/commit/5929e6f) |
| [35-otter-rapids](35-otter-rapids/GOALS.txt) | Device tested | [Audit and plan](35-otter-rapids/tests/AUDIT.md) | Six illustrated rivers, duckling rescues, forgiving Gentle mode, drag or tilt and river music | See results below | 60.0–60.6 FPS | Soak and human testing | [e78e5d3](https://github.com/CC-David-CC/sIII_games/commit/e78e5d3) |
| [36-parking-picnic](36-parking-picnic/GOALS.txt) | Device tested | [Audit and plan](36-parking-picnic/tests/AUDIT.md) | Sixteen picnic lots, illustrated vehicles, tap or drag, hints, undo and audio | See results below | 60.3–60.4 FPS | Soak and human testing | [3f3aadb](https://github.com/CC-David-CC/sIII_games/commit/3f3aadb) |
| [37-moon-bounce](37-moon-bounce/GOALS.txt) | Device tested | [Audit and plan](37-moon-bounce/tests/AUDIT.md) | Two circus mice, seesaw landings, star rescues, optional treats and gentle play | See results below | 60.0–60.4 FPS | Soak and human testing | [96380a7](https://github.com/CC-David-CC/sIII_games/commit/96380a7) |
| [38-parade-pals](38-parade-pals/GOALS.txt) | Device tested | [Audit and plan](38-parade-pals/tests/AUDIT.md) | Four animal musicians, five original marches, large shape pads, optional letters and rehearsal | See results below | 59.6–60.5 FPS | Soak and human testing | [8a37567](https://github.com/CC-David-CC/sIII_games/commit/8a37567) |
| [39-tinker-treehouse](39-tinker-treehouse/GOALS.txt) | Device tested | [Audit and plan](39-tinker-treehouse/tests/AUDIT.md) | Ten chain reaction machines, creative workshop, illustrated squirrel, acorn trails and music | See results below | 48.3–60.0 FPS | Soak and human testing | [864a96f](https://github.com/CC-David-CC/sIII_games/commit/864a96f) |
| [40-firefly-choir](40-firefly-choir/GOALS.txt) | Device tested | [Audit and plan](40-firefly-choir/tests/AUDIT.md) | Four animated singers, free recording, duet, two speeds and untimed pattern play | See results below | 60.2–60.5 FPS | Soak and human testing | [2ebb2e4](https://github.com/CC-David-CC/sIII_games/commit/2ebb2e4) |
| [41-the-fourth-keeper](41-the-fourth-keeper/GOALS.txt) | [Host checks](41-the-fourth-keeper/evidence/models.txt) and [touch tour](41-the-fourth-keeper/tests/README.md) | [Room plans and replays](41-the-fourth-keeper/tests/ROOMS.md) | Order recordings, review and assisted edits | All 12 floors on JVM. Injected touches on floors 2 and 12. | — | First-time player test | — |
| [42-game-42](42-game-42/GOALS.txt) | [Driving tests](42-game-42/tests/README.md) | [Road layout](42-game-42/tests/WORLD.md) | Free Drive, timed events and ghosts | [Six recorded routes](42-game-42/evidence/medals.csv). The phone campaign uses menu taps and recorded analog commands. | — | Human driving feedback | — |
| [43-second-shift](43-second-shift/GOALS.txt) | [Host and phone tests](43-second-shift/tests/README.md) | [Street Replay and local records](43-second-shift/STORAGE.md) | [12 harbor shifts](43-second-shift/tests/CITY.md), independent policies and two bridge levels | [Campaign trace](43-second-shift/evidence/models.txt) | [30.20 FPS, minimum 28 frames per second, p95 49.69 ms](43-second-shift/STATUS.md) | Pedestrian routing and frame pacing | 242f8de |

## 31 · Kart Time Trial

### Baseline audit and plan

On the S III the original oval loop repeatedly put the kart back at gates after driving through guardrails. The renderer draws walls at 1.75 units from the centerline but the only enforcement was teleportation at 3.6. Brake cancels steering, steering ignores dragging, and a 1.34-unit hairpin radius competes with a 3.64-unit full-speed turn radius. The earlier AI crossed the curb. Gate scoring used distance and heading, permitting credit without a crossing. The camera sees little road ahead. A solid block represents the kart. No audio, corner guidance or circuit selection.

1. Rebuild circuits from measured straights and arcs. Put a wider, slower U-turn after a braking straight. Use the exact visible rails for physical contact, bounded steps, a kart-sized footprint, shoulder drag and speed loss. Validate ordered directional gate crossings and reject reversal or skipped gates. Preserve old records separately for the original layouts.
2. Allow simultaneous steering and braking. Offer an approachable assisted drive and a manual time trial, touch feedback, a practice lap, restart and selection. Add advance cues, route overview, lap times and mastery targets.
3. Build an original open-wheel kart with wheels, driver and spoiler. Add distinct track scenery, curb and finish markings, a follow camera that sees around bends and persistent audio options.
4. Run repeatable JVM checks against production physics and recorded input, then drive through the public controls on the S III. Inspect barriers, visibility, braking, recovery, every circuit over consecutive laps, records, pause and return, sustained frame times and memory. Preserve evidence and identify automated versus human checks.

### First track rebuild and device runs

- Three circuits share sampled arc geometry between the camera, minimap, renderer, rails and simulation. With a 0.65 m swept clearance radius and 0.10 m maximum tick distance, the center has about 2.4 m of room on either side. Shoulder drag starts when the outer wheel reaches the shoulder. An idle phone initially completed Canyon by bouncing off 14 rails. Repeated impacts now stall the kart with a specific steering prompt.
- At 12 m/s the grip limit gives a 9.6 m turn radius. Braking to 7.5 m/s takes 3.66 m, giving a 3.75 m radius inside the new 5 m hairpin. The 22 m approach, turn warnings and suggested controls give time to slow down. Recovery returns to the previous gate and voids the lap record. Legacy times are separate because all layouts changed.
- New garage, route maps, practice, three-lap runs, split times, medals, automatic pause, persisted bests and audio toggles. Authored low-poly kart and driver, circuit-specific scenery, overhead lighting, colored curbs and timing strips, original PCM effects and optional looping music.
- [Test procedures](31-kart-time-trial/tests/README.md) include 54 manual-physics laps with 150–242 ms control sampling, 180,000 random driving ticks, idle stalls, clearance, reverse and skipped crossings, recovery and practice. All passed. Three consecutive laps per course without contact in the fixed 150 ms case. Variable intervals sometimes produced contact, with every run finishing.
- [First device tour](31-kart-time-trial/evidence/tour.txt) used the visible steering hints and touchscreen events. Canyon 13.90 / 12.85 / 12.48 s, two contacts total. Forest 15.87 / 14.65 / 14.43 s, Harbor 13.40 / 12.52 / 12.59 s, neither with contact. 55 samples with simultaneous steering and braking. Five-second averages 56.7–60.5 FPS. Process PSS samples 42,775 / 44,420 / 44,038 KiB. Guided Canyon finished in 14.30 s. The test records were moved out of player preferences. Subsequent instrumentation uses an isolated install.
- Another run reproduced a 234 ms frame with a 203 ms render lock wait coinciding with audio device startup. Moved playback to a sound thread. Follow-up timing, extended soak, interruption and human comfort testing remain open. All results so far are automated.

### Kart follow-up

The audio thread in [ee03a72](https://github.com/CC-David-CC/sIII_games/commit/ee03a72) brought the [repeat tour](31-kart-time-trial/evidence/audio-retest.txt) to 59.7–60.6 FPS in 22 five-second windows. Ten of 6,649 measured frames exceeded 34 ms, maximum 39 ms. No rail contacts across nine laps. All three tours together covered 27 laps in about seven minutes of instrumented play, with a fresh process for each tour. This is a short stability check. A long thermal soak and hands-on player feedback remain open.

Extracted the same audio playback and mesh code into core for subsequent games. On the normal install, verified automatic pause, persisted music switch, gate recovery, restart, garage navigation and the unattended rail stop. Background process termination changed PID from 17123 to 17627. Relaunch restored the paused race, then resume showed the previous timer, position and rejoin prompt. [Screenshots](31-kart-time-trial/evidence/) include each finish, the hairpin, a stop, recovery and restoration.

## 32 · Thermal Glider

### Baseline audit and plan

The earlier rebuild introduced five flights and oriented crossings. On the S III a bank in lesson one left the next ring off camera with no heading or altitude cue. The only view was open water until a crash at (−70.0, −42.9). The failure message lists coordinates. There is no route selection, progress saving, visible stick, objective pointer, or sound. Drawn hoop radius is 1.0, scoring radius 1.8 and glider half-span 1.1. Crossings allow reverse credit and miss exact plane hits. Holding pitch can climb indefinitely without lift. The last south ring sits 8 units high at the beginning of an 8-unit runway. Even full dive loses only 3.3 units along the runway. The old landing drill bypasses the route. Geometry is rebuilt each frame.

1. Keep two training flights and three complete routes. Add an approach lesson. Reauthor with wide five-ring routes, spaced turns, useful lift, a long descent from the last ring, and aligned marked runways. Use forward swept crossings with shared rendered radius and wing clearance. Enforce sink outside thermals, smooth bank and pitch, lift limits, safe landing attitude and meaningful go-around or retry advice.
2. Show the next target, altitude difference, heading and thumb controls, with guidance for missed approaches. Persist unlocked routes, performance and audio preferences. Allow practice, pause, restart and return. Give each flight a clear brief and a mastery score.
3. Build a shaped sailplane, island coastlines, ground landmarks, visible lift and ring depth using static GPU geometry, flight instruments and original audio. Keep the portrait view clear of controls.
4. Exercise normal-input trajectories with delayed control samples, ring edges, missed crossings, loss of height, thermals, landings and crashes. Repeat the campaign via touch events on the S III. Capture screenshots, frame pacing, lifecycle and memory observations.

### Flight rebuild

- First Bank, Rising Air and Final Approach teach steering, circling in lift and touchdown. Coral Coast, Sunset Ridge and Twin Capes each require five directional hoop crossings and a landing. Persisted scores, flight selection and unlocks. The flight guide repeats the orange target above the stick. Sink is unavoidable outside lift. Each final approach has 18 m to the threshold plus a 36 m marked runway.
- Shaped glider, banking and pitch, daylight and sunset, layered island coastlines, runway markings and upward chevrons. Static GLES meshes are culled by view. Original launch, lift, hoop, landing and failure cues and optional music use the shared playback thread. Early S III screenshots showed striped water and beaches. Separating ground layers fixed the flicker. Increased first-turn spacing and moved the auxiliary stick indicator after reviewing phone screenshots.
- [Flight tests](32-thermal-glider/tests/README.md) passed 246 simulated flights, including noisy delayed input, plus landing, sink and clearance checks. The [initial phone run](32-thermal-glider/evidence/first-tour.txt) used ordinary Android drag events with visible stick prompts and cleared every flight. PSS at the landing lesson was 43,372 KiB. Scores made on the regular install are preserved separately from trials. Follow-up added oblique wing projection, improved camera framing, pause, resume and failure coverage. One test run tapped above Resume and stayed paused. Corrected the test coordinate.
- [Repeat touchscreen campaign](32-thermal-glider/evidence/campaign.txt) passed pause, resume, an intentional miss and all six flights. Scores 987, 1000, 995, 979, 953 and 943. Five-second averages 58.2–60.5 FPS, maximum 48 ms frame. Process PSS 43,968 KiB on Coral Coast and 45,063 KiB on Twin Capes. [Screen captures](32-thermal-glider/evidence/) include lift, landing, missed gate, pause, progress and the final result. A longer soak, process death test and human handling feedback remain open.

## 01 · Tap-to-Dodge

### Audit and plan

Baseline on S III. A held press switched once, one block scored, the second killed the player and retry reset the counter. The warning sits above the top edge under the HUD, the game-over message appears twice, and the lanes are invisible. Collision uses 0.6 units on both sides while the art extends 0.67 ahead and 0.57 behind including the block. No movement feedback, authored rhythm beyond repeats, level selection, persistent unlocks or sound. The renderer constructs boxed arrays and float buffers every frame.

1. Turn the triangle into a striped courier ship racing down two illuminated rails. Distinguish cargo, paired hazards, long hazards and lane-changing drones. Animate engine trails and impacts. Put warnings below the score. Use original music and effects with saved toggles.
2. Keep one tap per press and immediate lane changes. Use timed approach windows with the same obstacle sizes for drawing and collision. Score on trailing-edge clearance. Offer a practice pace, three progressively harder authored routes and an endless remix with permanent records and unlocks. Preserve the old best.
3. Test every transition with reaction delay, repeated holds, near misses, collision boundaries, failure, quick retry and pause. Play all routes on the S III through the touchscreen interface. Save captures and measure frame pacing.

### Courier rebuild

The 2D game uses a shared hardware-accelerated Android Canvas view instead of rebuilding GLES vertex arrays. The S III verified hardware acceleration. New continuous collision intervals, trains, crossing drones, immediate steering trails, visible rails, ship art, music, sound effects and persistent unlocks. Three routes, practice and endless mode. Fixed a misleading prompt during countdown and removed a repeated score after review.

[Regression tests](01-tap-to-dodge/tests/README.md) passed delayed switches for every route and 40,000 endless obstacles. The [touchscreen run](01-tap-to-dodge/evidence/tour.txt) held for 800 ms, switched once, scored one, crashed, retried, paused, resumed and cleared 8, 12 and 16 hazards. Endless was still running after 26 seconds. [Captures](01-tap-to-dodge/evidence/) include paired cargo, drone crossover, completion and failure. The normal install also ran practice through an impact. Draw callback averages 59.6–60.5 FPS, PSS 29,585 KiB during endless play. Longer endurance, human feedback and process restoration testing remain open.

## 02 · Clockwork Workshop

### Audit and plan

On the original install the workshop contained 226 gears, enough to finish every shift without touching a machine. One bench tap produced 227. Back paused. A flat brown block represents each station. Status text overlays the delivery gauge. Buying controls have unexplained costs and the second upgrade occupies a narrow unlabeled slot. Failed purchases are silent. Balance and purchases persist, elapsed fractional production does not. Input and GL update the same inventory from different threads. Finishing the last order can silently erase the workshop on the next menu tap.

1. Retain all old saves including machines, tier, order and completion. Make production and purchasing deterministic on a single thread. Save fractional production, upgrade inventory and assembled items. Pause when interrupted. Keep a replay slot separate from campaign progress.
2. Author five short commissions, introducing a five-gear press, gear-speed decisions, springs, clock faces and a final assembly. Make the delivery and crafting choices explicit. Add an optional timing bonus, personal records and shift replay. Keep orders solvable by hand with no dead ends.
3. Draw a brass and enamel workshop with meshing wheels, press, order ticket, visible stock and an animated timing gauge. Add original clicks, bells and optional music. Exercise every shift, purchase, pause, failed action and relaunch including press production on phone and deterministic stock tests.

### Workshop rebuild

Preserved the original press and inventory keys and added partial production, timed crafting, springs, dials and separate time trials. Production uses the full foreground interval. Commission records survive delivery. Hardware Canvas draws the moving press, toothed wheels, order gauge, timing bar and receipt. Original effects and looping music have independent toggles.

[Deterministic checks](02-clockwork-workshop/tests/README.md) finished every order without upgrades and verified costs, rates and duplicate delivery. [S III runs](02-clockwork-workshop/evidence/orders.txt) confirmed rejection at zero gears, a five-gear purchase, automatic production, relaunch with press, both speed upgrades, double die and all five deliveries. Trials started empty. A screenshot-heavy run had a 183 ms frame. After reducing allocations and removing the update time cap for production, a trial produced exactly 31 gears in 31 seconds, with 59.8–60.5 FPS, max 39 ms, PSS 26,154 KiB. [Screenshots](02-clockwork-workshop/evidence/) include the restored campaign, errors, production and final receipt. Long soak and human evaluation remain open.

## 03 · Paddle Duel

### Audit and plan

S III baseline opens with Veteran instead of Rookie. Holding far left missed four serves in a row. Moving back near center produced increasingly straight returns without further input. The dot preview uses the raw angle but the actual lateral slope is only 0.367 times that value. Each serve can travel less than a paddle half-width from center. Collisions allow a paddle to grab a ball already past its front. A move gesture can start the next match. The scoreboard nearly overlaps the border. No audio or opponent selection.

1. Keep first to five, best of three and existing records. Add individual practice, three opponents with different anticipation, pace and attack choices, rally records, a useful serve path, placement feedback, pause and quick rematches.
2. Use a bounded step, a circular ball and rounded paddle ends. Return according to offset, clamp speed, preserve wall overshoot, award one point per miss and prevent late saves. Show the same projected path for serves and a landing marker for learning.
3. Build a summer court with striped paddles, woven net, ball trail, original percussion and match sounds. Reserve the bottom area for drag control. Test with imprecise delayed reactions and normal drag events on the phone, including edge returns, misses, victory, loss and match progression.

### Paddle rebuild

Replaced the serve slope mismatch with a shared trajectory projection. Added a circular ball, rounded paddles, offset steering, preserved wall overshoot and a 180 Hz simulation. Added drag space, marked landing positions, practice, solo matches, a best-of-three Cup and opponents that chase, guard center or predict. Keeps existing wins and losses, adds opponent, rally and Cup records. Hardware Canvas renders three courts, net, striped paddles, serve dots and a ball trail. New music and hit sounds. An initial phone crash on serve exposed missing audio entries. Added explicit event mappings before the retest.

[Desktop checks](03-paddle-duel/tests/README.md) covered 1,000 serve trajectories, centered and edge hits, missed shots, single score accounting, 300 unattended losses and 120 wins with 200–322 ms input intervals. The [touchscreen Cup](03-paddle-duel/evidence/cup.txt) finished 2–1 including an intentional loss to play the decider. Longest rally was 25. PSS samples of 28,490 KiB in Cup and 27,912 KiB in solo. The test harness had to clear the previous foreground task between cases and wait for the accessible pause label.

[Phone retests](03-paddle-duel/evidence/rivals.txt) also beat each solo rival with public drags, paused, resumed and missed five consecutive practice serves for one 0–5 loss. Draw rates 59.6–60.5 FPS across the measured five-second windows. These are separate automated cases, with the corrected pause test rerun independently. Check [screenshots](03-paddle-duel/evidence/) for the Cup, practice, loss and gameplay. Longer soak and human difficulty feedback remain open.

## 04 · Orchard Snake

### Audit and plan

The existing 9 × 9 game has three disconnected-looking squares and a square apple, no cell lines or indication of a queued turn. The side fence is partly outside the viewport. The head starts moving immediately. A rightward swipe on the S III continued into the fence. Failure reports the apple count but gives no cause. A pending turn can be overwritten on release, and forced head and level extras can bypass normal play.

1. Preserve the three orchard concepts and 8 / 10 / 12 targets. Add learnable fruit routes with a few obvious opening moves, an optional shuffle challenge and a slower practice mode. Measure personal bests in moves. Keep tail-vacating logic, check spawn clearance and prove each route by legal swipes.
2. Add a visible field, wooden fencing, orchard trees, rounded snake, fruit, step indicator, clear queued-turn feedback and big direction keys. Accept swipes immediately on a movement threshold, at most one turn per tick. Preserve records. Add individual selection, pause, retry, saved preferences, music and effects.
3. Exercise eating, reversal, rapid turn inputs, tail, body, fences, every orchard and return to menu on the phone. Record timings and evidence.

### Orchard rebuild

Shaped snake and apples, checkerboard cells, blush-colored blossom trees, visible boundaries and timing bar. Both key presses and threshold swipes lock one turn per tick. Slow practice, optional shuffled fruit, saved best move counts and preserved win/loss totals. Original chimes and music. Removed forced intents.

The [JVM tests](04-orchard-snake/tests/README.md) cover legal fruit paths, growth, spawn clearance, reversal, competing inputs, body, tail, trees and fences. [First S III run](04-orchard-snake/evidence/tour.txt) ate one apple and hit a fence after an attempted reversal, then retried, paused, resumed and won all three rounds with 8 / 10 / 12 apples and 11 / 13 / 15 segments. Swipes on rounds one and three, direction keys on two. 60.2–60.4 FPS across five-second draw windows. Replaced dark green trees after a screenshot showed they resembled body segments. Longer soak, human testing and randomized mode coverage remain open.

[Repeat tour](04-orchard-snake/evidence/telemetry.txt) with the new art passed in 57 seconds at 60.0–60.4 FPS. The longest sampled frame took 33 ms. Battery temperature rose from 32.8 to 33.2 °C. PSS sample 29,609 KiB.

## 05 · Memory Pairs

### Audit and plan

The S III first board is clustered near the top with an empty lower half. The red circle is an oval, and the triangle points down because texture coordinates flip the atlas. A mismatch showed both cards for two seconds. There is no flip animation, matched status, board selection, sound or saved streak. Hidden symbols are logged on every shuffle. Input and the reveal timer mutate the same state across threads.

1. Preserve three sizes and per-board personal bests. Use a centered four-column layout, equal aspect artwork from one atlas, hand-drawn themed icons and decorative backs. Add clear matched feedback, smooth flips, soft card sounds, optional music, practice and a replay challenge.
2. Put input and time on the same thread. Guard face-up, matched and pending pairs. Preserve in-progress turns over pauses and Android recreation. Add a board picker and meaningful campaign result.
3. Test every size, rapid third taps, mismatch delay, pause, replay, completion and saved scores with simulated taps and physical S III instrumentation using only visible faces.

### Reef tour

Single-threaded card input, atlas animation and timers. Optional study peek, four-second air challenge preview and limited misses, mode-specific records, original chimes and underwater theme. Preserved the existing five-turn best on the phone. [JVM suite](05-memory-pairs/tests/README.md) passed 9,000 deals including serialization during a mismatch. [S III touch tour](05-memory-pairs/evidence/telemetry.txt) solved all sizes using visible picks in 5 / 9 / 12 turns, including pause, rapid third picks, matched taps and air loss then retry. PSS sample 29,627 KiB. Two sampled frames exceeded 34 ms, worst 39 ms. Also tested eight-pair practice preview separately. Shortened music to 16 seconds after the tour to fit SoundPool. Challenge victory on hardware, extended soak, listening and human feedback remain open.

## 17 · Beat Lanes

### Audit and plan

Moved forward after the player's feedback about the start and missing practice. The S III showed WRONG LANE over incoming notes and an overlapping music label. Taps outside a timing window also report the wrong lane. A two-second lead goes straight to 550 ms beats and 275 ms pairs on the first song. Drums pulse every second on every track. The last song bypasses the pass check, retrying a passed song adds the score twice, stray taps can still earn a full combo, music toggle restarts play, calibration and drills require extras.

1. Make the first four notes a slow, repeatable lesson from the front screen. Offer a slow rehearsal of each song with no progression or high scores. Count in each run, introduce single taps before alternating rhythms and chords, and warn players what is coming.
2. Use one chart clock for percussion, note positions and event timestamps. Preserve chords, expose calibration, give lane-specific visual feedback and a clear timing hint. Ensure pause stops audio, restored runs resume at the right beat, and practice cannot overwrite records.
3. Test early, late, wrong, double and missed inputs, every pass gate, and pause on the fourth lesson note. Exercise all eight tracks with ordinary touchscreen instrumentation including actual two-pointer gestures. Check frame pacing, screenshots and audio-clock behavior on the S III.

### Beat Lanes rebuild

The opening menu now offers a four-note lesson at 1.6-second intervals, a four-beat count-in, a one-note-per-second first track and a two-thirds-speed rehearsal for each of eight songs. Linked rings teach the two-thumb patterns. Music and hit sounds are independent. Drum, bass and melody timing comes from the same chart as the notes. A playback head clock and event timestamps drive grading. Timing calibration uses the median of at least four taps, capped at ±180 ms. Song records use accuracy and extra taps cost points. No rehearsal or lesson can change a personal best.

[Timing checks](17-beat-lanes/tests/README.md) cover timing tolerance, scoring, missed notes, split chords, empty runs, calibration and 12,000 runs with jitter. The S III campaign used a memorized score timed to the visible count-in. All 154 notes registered across eight tracks including two-pointer chords. PSS samples ranged from 28,827 to 29,680 KiB during that run.

A replay of the finale recorded 0/34 hits and correctly offered another attempt. Although the script sent no lane presses on that replay, telemetry recorded six extra taps of unknown origin. The lesson registered the first and fourth taps, including a pause before the last note, and reported two misses and one extra tap.

The slow rehearsal of Two thumbs recorded 18/18 hits at 98% without a campaign pass. The calibration screen registered all ten taps. The [195-second tour](17-beat-lanes/evidence/telemetry.txt) sampled 60.0–60.5 FPS with one 36 ms frame. Battery temperature started at 32.7 °C. Longer soak, actual speaker latency and human learning curve remain open.

[Separate repeat of Night train](17-beat-lanes/evidence/empty.png) recorded 34 misses and zero extra taps. It offered slow practice, replay and track selection. The six stray taps did not recur.

## 06 · Brick Breaker

### Audit and plan

On the S III the opening serve almost on the central seam broke the left brick despite starting to the right. Moving away cost a life and correctly kept the gap, but left a square ball, a plain line paddle and no guidance for reaching the other edge. Source review found row-order penetration checks, straight repeated serves, variable speed after paddle contact, a paddle that can rescue a shot from below, cumulative points on retry, and forced single-brick intents in the earlier evidence.

1. Preserve the five wall patterns and three lives. Use swept collision against the actual square gem, wall edges, bricks and paddle top. Preserve speed and reflect at contact, stop immediately on the last brick and keep broken gaps after a loss. Cache the wall drawing from the same geometry.
2. Add a launch guide, a thumb strip below the paddle and a landing cue. Reward central catches with a blast and help steer toward the last few bricks. Use a slower practice mode and separate per-wall scores. Create luminous glass tile artwork, a drone paddle, particle effects, brick chimes and optional music.
3. Test seams, sides, fast shots, corners, paddle misses and returns, preserving holes and immediate victory. Clear every wall from its full starting layout, test loss and replay, and check frame time on the S III.

### Prism walls rebuild

Swept square against expanded brick faces, seam ties resolved by distance, constant-speed paddle rebounds and a top-only catch. Five original masks feed collision and a cached bitmap of beveled tiles drawn by hardware Canvas. This replaces the prototype's explicit GL vertex buffer. A launch guide shows the first target, a landing arrow gives 496–695 ms before a vertical return, and the paddle fits above the drag strip. Center hits charge a cross blast. Two empty returns or three remaining tiles enable aim assistance. Original effects, optional music, personal bests, wall selection and slower unlimited practice.

[Collision tests](06-brick-breaker/tests/README.md) include 1,500 full regular and practice walls at varied frame lengths. Another 2,500 scored runs allowed 300 ms to react with noisy paddle positioning. All cleared. These estimates use an automated player. Human reliability and comfort remain unmeasured.

[108-second S III run](06-brick-breaker/evidence/telemetry.txt) lost all lives, served through a gap, paused a live shot and cleared all five full walls with 12, 15, 10, 10 and 10 returns. Also tested a missed practice ball. 59.6–60.4 FPS in five-second samples, worst individual frame 47 ms. Active PSS samples 30,010–31,514 KiB. Longer soak remains open.

## 07 · Sliding Picture

### Audit and plan

The original S III tray accepted a neighbor and ignored a distant corner. Two identical gradient sky pieces give no clue about order. The slide is instantaneous. The hold preview still omits the ninth piece, the end overlay covers the restored picture and all three puzzles share one best despite differing minimum move counts.

1. Retain the three boards and check their shortest solutions independently. Give each a detailed, full-bleed square illustration with landmarks in every region. Reveal all nine regions on solve and preview. Add optional numbers, a one-slide lesson, a gallery picker and practice shuffles by difficulty.
2. Animate accepted slides once, guard animation and preview against extra touches, show invalid input, offer an optional optimal hint and separate assisted results from personal records. Keep the old unassigned record. Add tile sounds and music.
3. Verify minimum solutions from the complete reachable state space, illegal taps, previews and hints. Play the lesson and all three boards through touch and inspect artwork, results and frame pacing on hardware.

### Gallery rebuild

[Three illustrated scenes](07-sliding-picture/tests/ART.md) replace repeated tiles. Hardware Canvas crops each tile by identity. The one-move lesson, gold hint, optional numbers, animation and full nine-region preview sit alongside separate personal bests. The old ten-move record remained visible under Previous edition. Assisted solves and practice do not overwrite tour scores. Added original woodblock tones and a looping tune. [Solver tests](07-sliding-picture/tests/README.md) confirmed the 10, 18 and 26 move minima and verified 3,000 shuffled practice boards at depths 4, 8 and 12.

[33-second S III touch tour](07-sliding-picture/evidence/telemetry.txt) ignored a distant tap, cleared the lesson and three gallery boards at par, held preview, paused, resumed and requested a practice hint with numbers. 60.2–60.5 FPS, 27 ms worst sampled frame and 35,354 KiB active PSS. Human image recognition and extended soak remain open.

## 08 · Crate Keeper

### Audit and plan

The S III accepted right, up, up and one undo in the first room. The target and keeper returned correctly, but a placed crate is indistinguishable from an unplaced one. The keeper is a blue square. No animation, blocked feedback or deadlock warning. Any swipe advances results and a shared five-move best is misleading for harder rooms.

1. Preserve the original rooms, add new layouts that require a change of approach, order them by shortest path, and use reverse reachability to flag deadlocks accurately. Keep reversible push and walk history, add redo, reset and optional next-step hints.
2. Offer swipes and tap directions, animate a small helmeted keeper, wooden crates, target rings, lit deliveries and warehouse walls. Give distinct sound feedback and optional music. Preserve the legacy best and track rooms individually.
3. Validate every room from start to finish, undo on marked tiles, blocked pushes, deadlock recovery and restart. Use ordinary touch controls with the S III to replay all solutions.

### Warehouse rebuild

Nine hand-built rooms, with the three originals in slots 1, 3 and 5. The illuminated robot, wood crates and hazard-striped pads animate on a hardware Canvas. Delivered crates change to mint with a check mark. Swipe or tap an arrow. Undo and redo keep the last 4,095 steps, including combined walks and pushes. Separate records ignore hinted runs and preserve the old shared best. Step, push, delivery, undo and blocked cues accompany an optional tune.

[Room compiler and tests](08-crate-keeper/tests/README.md) derive reverse distances from every legal solved configuration. Hints choose a shortest next step. A warning appears if the current state has no path to a solution. The JVM verified optimal play, undo, redo, divergence, deadlock recovery, blocked pushes and the history bound.

[67-second S III tour](08-crate-keeper/evidence/telemetry.txt) verified delivery and undo, blocked pushes, deadlock recovery, hints, restart, nine unassisted optimal routes (5 / 6 / 9 / 15 / 17 / 18 / 23 / 24 / 38 steps) and records. Five-second windows averaged 60.0–60.2 FPS, worst frame 46 ms. Active PSS samples 29,717–30,102 KiB. Extended soak and human difficulty feedback remain open.

## 09 · Pocket Nonogram

### Audit and plan

The top left and bottom right selections registered accurately on the S III. The orange mode bar is detached from the grid. There is no undo, drag input, worked example, saved gallery or named picture reveal. The original three puzzles have different clue patterns but identical dimensions. Rendering also recalculates clues and builds boxed geometry every frame.

1. Retain the original trio and expand to twelve pictures up to 7 × 7. Check each has exactly one solution using clue-only deduction. Add a worked full-run example, a hint showing a forced cell and its source clue, and visible contradiction and completion feedback.
2. Separate fill and cross, support straight-line strokes, erase, cancellation, undo and optional marks. Add a stitched fabric theme, colorful picture reveals, music and soft stitching sounds. Save puzzle progress and personal bests.
3. Check every solution, corner hit tests, marks, undo, hint, interrupted strokes and replay. Use ordinary taps and drags on the S III. Measure frame pacing and see whether small clues and mode indicators stay legible.

### Stitched album

Twelve pictures including the original three, worked first row, clue completion and contradiction colors, straight-line drag with cancellation and whole-stroke undo. Crosses are optional. A saved tray per picture retains time and assisted status across visits. A stitched picture appears on completion and in the album. Original stitch tones and optional music. [Deduction checks](09-pocket-nonogram/tests/README.md) forced all 440 cells from clues without guessing. Revised the sailboat design after an initial version required guesses.

Both S III campaigns solved twelve pictures. The tests also exercised corner cells, a cancelled stroke, undo, hints, restarting, continuing a saved grid and leaving blank cells unmarked. Replaced X-shaped highlights inside filled squares after inspection. The [repeat run](09-pocket-nonogram/evidence/telemetry.txt) measured 60.2 FPS on the final pattern, worst frame 29 ms, with active PSS samples of 28,549 and 29,449 KiB. A [separate drag check](09-pocket-nonogram/evidence/drag-samples.txt) before that adjustment sampled 60.3–60.4 FPS. Longer soak and human testing remain open.

## 10 · Word Trail

### Audit and plan

Two swipes across ACE on the S III correctly counted once. The word just disappears from the tiny target list. There is no visible duplicate or invalid feedback. A line covers the letters, most of the screen outside the grid is empty, no record or practice is available and jump samples can be ignored while an earlier valid prefix still scores. Motion history, backtracking and ownership of the original finger need work. Prior proofs relied on forced rounds.

1. Preserve four boards and grow to twelve with themed sets of longer paths. Verify every target by search and add a practice mode with guided traces and saved unassisted times.
2. Use generous center zones, historical samples, diagonal clearance and immediate reversal to correct mistakes. Reject jumps and invalid reuse, keep the word above the finger and show a clear reason when an attempt misses. Add trail map and forest art, layered wooden letter buttons, musical feedback and optional music.
3. Test actual drags through bends, diagonals, repeats, fast strokes, outside touches, skips, cancellation, assistance, pause and every board on the S III.

### Forest trail rebuild

A forest map, wooden tiles, a spelling readout above the finger, guided practice, explicit invalid and duplicate feedback, personal bests and original sounds. Twelve boards span 36 targets, ending with six-letter routes. Tracing reads event history, accepts a one-step reversal, rejects skipped or reused cells and clears cancelled paths. Removed forced-round and word-entry intents.

[Layout and input tests](10-word-trail/tests/README.md) cover each route with 29 offsets. The [47-second S III test](10-word-trail/evidence/telemetry.txt) cleared guided practice, rejected a jump after a valid prefix, checked cancellation, backtracking, duplication and pause, then completed all twelve normal boards with zero errors. Active PSS samples 30,080 and 30,088 KiB.

The short rounds ended too soon for a five-second sample. [Additional drags](10-word-trail/evidence/drag.txt) in guided practice sampled 60.4 FPS. Longer soak and human testing remain open.

## 14 · Top-Down Space Shooter

### Audit and plan

A drag toward the right on the S III let the trackers line up in the automatic fire and wave two began without another input. An aimed hit took a life. The empty black field, tiny triangle, brief flash and identical red enemies offer little warning. Drones escaping or colliding count as cleared, a last-contact loss can be overwritten by victory, and steering teleports the ship through danger. Forced wave and loss extras bypass the game.

1. Preserve three lives, automatic fire, pursuit, aimed warnings and shifting formations. Add returning attack runs and a multi-hit final guardian. Require actual clears. Keep each challenge selectable for practice. Balance speed, contact, recovery and clear danger signals.
2. Place a drag strip beneath a visible ship core. Bound travel speed and advance in small fixed steps. Use pooled shots and effects, an original sprite atlas, scrolling starlight, warning lines, shields, sound cues, music and saved bests.
3. Check real restarts, missed drones, a simultaneous final hit, pool reuse, reaction times and feasible controls in simulation. Beat each wave on the S III with ordinary drags and test loss, pause and practice.

## 11 · Golf Solitaire

[Audit, plan and changes](11-golf-solitaire/tests/AUDIT.md) and [checks](11-golf-solitaire/tests/README.md). The 73-second S III tour cleared all six holes in 3 / 5 / 5 / 10 / 12 / 13 stock draws. It exercised an empty-stock finish, a stuck hand, retry, hints, undo, random play and the short lesson. Random deals may be unwinnable. [Device telemetry](11-golf-solitaire/evidence/telemetry.txt). 59.0–60.4 FPS in five-second samples. Longest sampled frame 51 ms. PSS samples 28,865–29,677 KiB. Extended soak and human playtesting remain open.

## 12 · Gem Swap

[Audit, plan and changes](12-gem-swap/tests/AUDIT.md) and [checks](12-gem-swap/tests/README.md). All eight mines cleared by touch, with the opening cascade, invalid swap reversal, pause and resume, final-move loss, retry and unlimited practice checked in 118 seconds. No hints in the eight campaign wins. [Device telemetry](12-gem-swap/evidence/telemetry.txt). 59.6–60.5 FPS in five-second samples. Longest sampled frame 37 ms. PSS samples 29,496–29,846 KiB. Extended soak and human playtesting remain open.

### Space Shooter results

[Checks](14-top-down-space-shooter/tests/README.md) and [S III telemetry](14-top-down-space-shooter/evidence/telemetry.txt). Automated touch steering cleared five waves with three lives intact, after a stationary practice loss, restart and pause. JVM sweep tests cleared the campaign at 16 of 17 steering speeds after tuning the guardian. Five-second samples measured 60.0–60.4 FPS with a 32 ms maximum frame and active PSS around 29,000 KiB. The campaign is short. Human difficulty feedback and extended soak remain open.

## 19 · Pocket Pet audit and plan

The S III resumed an orange disk in bed at energy 82. It hit 100 while still resting, with three apparently live buttons doing nothing, a largely empty room and meters under the HUD. The source lets rapid taps interrupt actions, and one routine largely repeats with different starting numbers. The earlier fixes added prerequisites and foreground saves but left little interaction.

Build a ginger kitten with a cached expressive animation sheet and a furnished window seat. Give it a visible food request to match, a moving yarn ball to catch and a bedtime ritual. Vary the order, portions and motion over six days. Let misses be recoverable and reward careful play with ribbons and selectable room themes. Show why early bedtime fails. Following the user’s direction, start with a new kitten and leave legacy data unused. Freeze on interruption and verify full days, recovery, sleep and replay with JVM and phone tests. Add purr, bounce and bedtime cues and optional music.

## 16 · Flick Curling

[Audit, plan and changes](16-flick-curling/tests/AUDIT.md) and [checks](16-flick-curling/tests/README.md). Six drills, canceled gestures, pause in motion and a shared three-end match including a blank, takeouts and a 1–1 tie passed with automated touches. Timing sampled per throw. [Device telemetry](16-flick-curling/evidence/telemetry.txt). 58.0–61.0 FPS during active gameplay. Longest sampled frame 39 ms. PSS samples 28,137–28,479 KiB. Extended soak and human playtesting remain open.

## 23 · Lantern Dungeon audit and plan

On the S III two swipes moved the yellow block out and back. The player resembles the key and the HUD gives no route or threat cues. Source review found an incorrect visited index at the start of reachability tests, overlap with creatures, damage after stair victory, unbounded generation retries and floor seed drift after death. The old scripted check only proves individual routes.

Use a finite seeded room and corridor generator, a lantern-bearing explorer, readable key and stairs, fog memory, telegraphed creature movement and safe exits. Give players a wait action, optional treasure, selectable expeditions, repeatable retries and a practice mode. Test normal movement and turn rules, solve all selectable floors and exercise phone swipes, walls, defeat and recovery. Add animated torchlight and chamber sounds.

## 15 · River Crossing

[Audit, plan and changes](15-river-crossing/tests/AUDIT.md) and [checks](15-river-crossing/tests/README.md). Automated touch cleared five crossings, checked traffic and water failures, drift, pause and a practice run. JVM jitter trials also reached each flag at ±100 ms. [Device telemetry](15-river-crossing/evidence/telemetry.txt). 54.6–59.7 FPS during active gameplay. Longest sampled frame 72 ms. PSS samples 29,310–29,881 KiB. Extended soak and human playtesting remain open.

## 18 · Shadow Patrol

[Audit, plan and changes](18-shadow-patrol/tests/AUDIT.md) and [checks](18-shadow-patrol/tests/README.md). Automated touch collected all six seals. Preview, pause, both alarms, practice undo and record persistence passed. [Device telemetry](18-shadow-patrol/evidence/telemetry.txt). 57.5–59.8 FPS during active gameplay. Longest sampled frame 40 ms. PSS samples 29,065–30,305 KiB. Extended soak and human playtesting remain open.

## 13 · Mountain Mail

[Audit, plan and changes](13-one-button-platformer/tests/AUDIT.md) and [checks](13-one-button-platformer/tests/README.md). All six normal courses and practice recovery passed on automated touch. Cached scenery after [initial run](13-one-button-platformer/evidence/before-cache.txt) around 39–44 FPS. Retested the night course after adding a contrast panel. [Device telemetry](13-one-button-platformer/evidence/telemetry.txt). 59.8–60.4 FPS during active gameplay. Longest sampled frame 34 ms. PSS samples 31,761–32,481 KiB. Extended soak and human playtesting remain open.

## 27 · Stack the Skyline audit and plan

The S III showed side-on bars against black, with the moving floor clipped at the right. Two ordinary drops left a thin slab with no clear indication of depth. The renderer computes the camera but uploads the model alone. Touch mutates the render thread lists directly. Several patterns start aligned and reward rapid taps, perfect drops still shrink the tower, and the result hard-codes ten floors.

Use a real orthographic view and indexed building mesh with windows, lighting and skyline silhouettes. Center the camera on the supporting block, alternate approach directions, vary motion patterns, enforce a fresh approach after every drop and match the overlap gauge to world coordinates. Snap near-perfect placements and reward streaks with visible restoration. Separate slower practice, records and level choice. Test timing jitter, trims, loss, pause and all routes on the phone.

## 21 · Garden Defense

[Audit, plan and changes](21-garden-defense/tests/AUDIT.md) and [checks](21-garden-defense/tests/README.md). Automated touch cleared all twelve waves with full vaults and exercised failed defense, retry, pause and rain. JVM tests verified two winning build orders per garden. [Device telemetry](21-garden-defense/evidence/telemetry.txt). 60.0–60.4 FPS during active gameplay. Longest sampled frame 42 ms. PSS samples 31,986–32,535 KiB. Extended soak and human playtesting remain open.

## 19 · Willow’s Window

[Checks](19-pocket-pet/tests/README.md). Six routines, incorrect snack, early bedtime, sleep interruption and relaunch, album and palette selection passed on automated touch. Corrected a missed menu tap in the first test and reran all six. The legacy pet save is intentionally unused. [Device telemetry](19-pocket-pet/evidence/telemetry.txt). 60.0–60.5 FPS during active gameplay. Longest sampled frame 35 ms. PSS samples 39,243–41,205 KiB. Extended soak and human playtesting remain open.

## 23 · Lantern Dungeon

[Checks](23-lantern-dungeon/tests/README.md). Automated swipes checked wall turns. After a deliberate loss and retry, ordinary movement buttons collected the crystal and escaped with four hearts on each floor. The scripted paths know the layout. Increased contrast of explored corridors after inspecting the captured map. [Device telemetry](23-lantern-dungeon/evidence/telemetry.txt). 57.3–60.2 FPS during active gameplay. Longest sampled frame 54 ms. PSS samples 30,993–31,255 KiB. Extended soak and human playtesting remain open.

## 28 · Marble Maze audit and plan

On the S III the close edge is cropped, the HUD wraps after reset and the hole with negative world X appears on the right. The player reported inverted tilt. With a camera at negative Z, screen right is negative X, while the sensor path assumed positive X. Variable damping, expanded square corners, unconstrained speeds and duplicate sphere geometry on GL recreation add more risks.

Put the camera at positive Z with positive X to screen right and positive Z down. Map the gravity component to negative accelerometer X and positive accelerometer Y after neutral, show a live direction indicator and offer a dedicated reset plus an optional touch stick. Keep the 3D board, use fixed physics steps, cap speed and resolve circle contacts. Build six routes with different choices, safe practice, medals, distinct materials and audio. Verify realistic sensor signs on both axes, dead zone, imperfect inputs, GL restoration, and ordinary touchscreen routes. A person holding the device still needs to confirm tilt feel.

## 22 · Island Tactics

[Audit, plan and changes](22-island-tactics/tests/AUDIT.md) and [checks](22-island-tactics/tests/README.md). Automated touch covered six solo wins, defeat, practice and a three-round local cup. Fixed solo score retention on retry and cached the terrain after initial 49–51 FPS readings. The repeat passed and the evidence was recovered directly from the runner cache and logcat after the host process stopped. [Device telemetry](22-island-tactics/evidence/telemetry.txt). 59.8–60.4 FPS during active gameplay. Longest sampled frame 41 ms. PSS samples 31,205–31,609 KiB. Extended soak and human playtesting remain open.

## 25 · Hill Climb Trial

[Audit, plan and changes](25-hill-climb-trial/tests/AUDIT.md) and [checks](25-hill-climb-trial/tests/README.md). Six timed routes cleared using ordinary phone touches. The test covered both pedals, cancellation, a deliberate rollover, retry and slower practice. Simulations exercised 150 response delay combinations. [Device telemetry](25-hill-climb-trial/evidence/telemetry.txt). [Before caching](25-hill-climb-trial/evidence/before-cache.txt) the game ran at 25.9–30.6 FPS. Caching terrain, scenery and the elevation chart brought the repeat to 60.2–60.4 FPS. Longest sampled frame 36 ms. Active PSS samples 42,235–43,461 KiB. Initial rebuild a15fd72. Extended soak and human playtesting remain open.

## 26 · Pocket Pinball

[Audit, plan and changes](26-pocket-pinball/tests/AUDIT.md) and [checks](26-pocket-pinball/tests/README.md). Automated touch won on five tables, including a gold ring bonus. Also checked loss and simultaneous flippers. JVM trials tested 285 hold timings and 800 randomized traces. [Device telemetry](26-pocket-pinball/evidence/telemetry.txt). 59.8–60.4 FPS during active gameplay. Longest sampled frame 36 ms. PSS samples 28,593–29,009 KiB. Extended soak and human playtesting remain open.

## 28 · Marble Maze

[Checks](28-3d-marble-maze/tests/README.md). Sensor calibration passed. Touch stick cleared six mazes without falls, including an extra practice shortcut after deliberate pit losses and retry. JVM checks passed both sensor directions and 1,200 routes within ±100 ms. Human tilt direction and feel remain to be confirmed. [Device telemetry](28-3d-marble-maze/evidence/telemetry.txt). PSS samples 40,670–41,184 KiB. Extended soak and human playtesting remain open.

## 33 · Last Train Home

[Audit, plan and changes](33-last-train-home/tests/AUDIT.md) and [checks](33-last-train-home/tests/README.md). New standalone game. The S III tour inspected all exhibits, tested wrong deductions, hints, pause and resume, and solved all three cases. JVM checks covered 792 combinations and six endings. The tour knows the answers. Human reading pace and difficulty are unmeasured. [Device telemetry](33-last-train-home/evidence/telemetry.txt). 32.0–59.4 FPS during active gameplay. Longest sampled frame 131 ms. PSS samples 41,427–65,720 KiB. Extended soak and human playtesting remain open.

## 24 · Tile Town

[Audit, plan and changes](24-tile-town/tests/AUDIT.md) and [checks](24-tile-town/tests/README.md). All five towns cleared via automated touch. Also checked preview cancellation, undo, disconnected tax, deadline failure, retry and free building. [Device telemetry](24-tile-town/evidence/telemetry.txt). 59.2–60.0 FPS during active gameplay. Longest sampled frame 42 ms. PSS samples 30,137–31,630 KiB. Extended soak and human playtesting remain open.

## 29 · Mini Golf 3D

[Audit, plan and changes](29-mini-golf-3d/tests/AUDIT.md) and [checks](29-mini-golf-3d/tests/README.md). Ordinary touch sank all nine holes and covered practice, aiming cancellation, stroke limit, retry and scorecards. JVM trials also solved each with a second route. [Device telemetry](29-mini-golf-3d/evidence/telemetry.txt). 59.0–61.0 FPS during active gameplay. Longest sampled frame 27 ms. PSS samples 31,569–31,630 KiB. Extended soak and human playtesting remain open.

## 17-beat-lanes follow-up

Learn now opens the first song from any selection. All eight songs cleared, a deliberate miss failed, slow rehearsal covered song five and calibration returned to the first song. [S III retest](17-beat-lanes/evidence/retest/telemetry.txt) measured 60.0–60.5 FPS with scripted touch input.

## 12-gem-swap follow-up

Brighter jewel faces and markings tested across eight boards, a failed mine, retry, reversal and practice. [S III retest](12-gem-swap/evidence/retest/telemetry.txt) measured 59.8–60.4 FPS with scripted touch input.

## 16-flick-curling follow-up

Aim labels now leave the line of play clear. Retested the six drills and three ends including crowded ice, a short throw, curl and pause. [S III retest](16-flick-curling/evidence/retest/telemetry.txt) measured 60.0–61.0 FPS with scripted touch input.

## 23-lantern-dungeon follow-up

The explorer turns on a successful step, keeps facing the same way on a wait or blocked swipe, and carries the lantern on the leading side. Inspected all four direction captures. The phone run included a blocked swipe, pause, loss and six escapes with treasure. [S III retest](23-lantern-dungeon/evidence/retest/telemetry.txt) measured 59.0–60.4 FPS with scripted touch input.

## 30 · First-Person Key Hunt

[Audit, plan and changes](30-first-person-key-hunt/tests/AUDIT.md) and [checks](30-first-person-key-hunt/tests/README.md). The S III turned east on a rightward drag, kept the heading when switching modes, took two simultaneous inputs, met a locked gate, completed a guided analog route and escaped all six maps with crystals in auto-turn mode. Courtyard measured GL rendering at 59.3–60.6 FPS and Arcade measured the overlay at 60.1–60.5 FPS. [Device telemetry](30-first-person-key-hunt/evidence/telemetry.txt). 59.3–60.6 FPS during active gameplay. Longest sampled frame 59 ms. PSS samples 36,237–38,896 KiB. Extended soak and human playtesting remain open.

## 27 · Stack the Skyline

[Checks](27-stack-the-skyline/tests/README.md). Automated taps tested a miss, pause, retry, slow practice and all five completed towers from 6 to 13 floors. The initial window shader fell to 27 FPS. Simplifying the shader and scissoring the 3D view recovered 44–50 FPS in active five-second samples. [Earlier shader run](27-stack-the-skyline/evidence/window-test.txt). [Device telemetry](27-stack-the-skyline/evidence/telemetry.txt). PSS samples 40,220–40,857 KiB. Extended soak and human playtesting remain open.

## 40 · Firefly Choir

[Audit, plan and changes](40-firefly-choir/tests/AUDIT.md) and [checks](40-firefly-choir/tests/README.md). A disconnected Android automation session interrupted the first attempt. A clean scripted run recorded and replayed a tune, paused, recovered from a wrong answer, completed a duet, used the slower replay and completed all 15 echoes and 15 missing notes. [Device telemetry](40-firefly-choir/evidence/telemetry.txt). 60.2–60.5 FPS during active gameplay. Longest sampled frame 35 ms. PSS samples 38,801–40,104 KiB. Extended soak and human playtesting remain open.

## 20 · Switchyard

[Audit, plan and changes](20-switchyard/tests/AUDIT.md) and [checks](20-switchyard/tests/README.md). Scripted taps cleared all five shifts including seven deliveries in Night Freight, rejected a late switch, produced a track conflict and a wrong depot, and completed slow practice. [Before caching](20-switchyard/evidence/before-cache.txt), redrawing sleepers and scenery fell to 25 FPS. Cached scenery retained the animated trains and lights. [Device telemetry](20-switchyard/evidence/telemetry.txt). 60.2–60.5 FPS during active gameplay. Longest sampled frame 35 ms. PSS samples 34,806–35,289 KiB. Extended soak and human playtesting remain open.

## 31-kart-time-trial follow-up

The banner previews the next bend while the bars show current steering and account for wheel position. Nine consecutive race laps across the three circuits produced zero rail contacts and 74 combined brake and steering samples. [Simulated response delays](31-kart-time-trial/evidence/delayed-steering.txt) yielded legal finishes in 45 trials, with no contacts through 150 ms extra delay and 33 contacts at 200–250 ms. [S III retest](31-kart-time-trial/evidence/retest/telemetry.txt) measured 59.4–60.5 FPS with scripted touch input.

## 34 · Whistle Woods

[Audit, plan and changes](34-whistle-woods/tests/AUDIT.md) and [checks](34-whistle-woods/tests/README.md). A scripted player finished twelve routes, starting with one slide and ending with sixteen. Checked drag, tap, undo, hint, pause, speed control, passenger collection and star records. [Device telemetry](34-whistle-woods/evidence/telemetry.txt). 60.0–60.2 FPS during active gameplay. Longest sampled frame 37 ms. PSS samples 36,724–38,047 KiB. Extended soak and human playtesting remain open.

## 35 · Otter Rapids

[Audit, plan and changes](35-otter-rapids/tests/AUDIT.md) and [checks](35-otter-rapids/tests/README.md). The phone run used drag, checked cancellation and the steering menu, waited for a missed duckling, paused, recovered, retried after a loss and collected every star in six Rapids runs. Physical tilt comfort remains unverified. [Device telemetry](35-otter-rapids/evidence/telemetry.txt). 60.0–60.6 FPS during active gameplay. Longest sampled frame 45 ms. PSS samples 34,132–35,520 KiB. Extended soak and human playtesting remain open.

## 08-crate-keeper follow-up

The worker turns to follow each step including undo and redo. All nine depots cleared, with hints, a stuck crate and undo exercised. [S III retest](08-crate-keeper/evidence/retest/telemetry.txt) measured 60.1–60.2 FPS with scripted touch input.

## 18-shadow-patrol follow-up

The courier now faces each step and stays facing that way when waiting. The phone exercised alarms, preview, recovery and all six gallery escapes with seals. [S III retest](18-shadow-patrol/evidence/retest/telemetry.txt) measured 57.4–59.3 FPS with scripted touch input.

## 15-river-crossing follow-up

Frog turns with accepted hops and faces upstream on recovery. Five crossings, moving logs, drift, traffic, restarting and practice passed. [S III retest](15-river-crossing/evidence/retest/telemetry.txt) measured 55.4–59.2 FPS with scripted touch input.

## 39 · Tinker Treehouse

[Audit, plan and changes](39-tinker-treehouse/tests/AUDIT.md) and [checks](39-tinker-treehouse/tests/README.md). Corrected the expected workshop piece count in the test and enlarged the source star artwork for API 25. All ten star layouts lit their cottages. Also verified a failed build, repair, alternate solution, pause and the same eight-piece custom machine before and after relaunch. [Device telemetry](39-tinker-treehouse/evidence/telemetry.txt). 48.3–60.0 FPS during active gameplay. Longest sampled frame 62 ms. PSS samples 35,455–37,896 KiB. Extended soak and human playtesting remain open.

## 36 · Parking Picnic

[Audit, plan and changes](36-parking-picnic/tests/AUDIT.md) and [checks](36-parking-picnic/tests/README.md). The retest cleared all sixteen lots and checked both controls, a collision clamp, hint, undo, departure, pause, updated final menu and star records. Shortest solutions range from one move to twenty. [Device telemetry](36-parking-picnic/evidence/telemetry.txt). 60.3–60.4 FPS during active gameplay. Longest sampled frame 26 ms. PSS samples 42,920–43,408 KiB. Extended soak and human playtesting remain open.

## 34-whistle-woods follow-up

All twelve puzzles passed again after removing a second route selector from the final screen. Restart now spans the button row. [S III retest](34-whistle-woods/evidence/retest/telemetry.txt) measured 60.0–60.4 FPS with scripted touch input.

## 37 · Moon Bounce

[Audit, plan and changes](37-moon-bounce/tests/AUDIT.md) and [checks](37-moon-bounce/tests/README.md). The first run exposed a dropped release coordinate. [Earlier attempt](37-moon-bounce/evidence/before-release-fix.txt). Applying the final touch fixed the short swipe without widening the target. The retest recovered from a gentle miss, exercised cancel and pause, lost three hearts, retried and landed every catch in all six regular acts. The script waited 350 ms after each score change before steering. [Device telemetry](37-moon-bounce/evidence/telemetry.txt). 60.0–60.4 FPS during active gameplay. Longest sampled frame 42 ms. PSS samples 34,761–35,402 KiB. Extended soak and human playtesting remain open.

## 38 · Parade Pals

[Audit, plan and changes](38-parade-pals/tests/AUDIT.md) and [checks](38-parade-pals/tests/README.md). Rebuilt the star and heart paths at higher resolution after seeing blurred symbols on API 25. Confirmed the sharper icons on device. Checked deliberate error, rehearsal waiting, letters, pause, resume, 64 matched notes across five marches and records after relaunch. [Device telemetry](38-parade-pals/evidence/telemetry.txt). 59.6–60.5 FPS during active gameplay. Longest sampled frame 41 ms. PSS samples 32,827–34,604 KiB. Extended soak and human playtesting remain open.

## Android background process replacement

The S III opened each of these five games, entered play, returned Home and ended the background test process under its own isolated app ID. The launcher intent then reopened the same task in a new process. Each screenshot pair shows the current stage and its restored pause screen. These checks cover the shown starting states. They do not establish recovery from every later state.

| Game | Before | After process replacement |
| --- | --- | --- |
| Lantern Dungeon | [Ember Gate practice](23-lantern-dungeon/evidence/restore/before.png) | [Paused on turn zero](23-lantern-dungeon/evidence/restore/restored.png) |
| Marble Maze | [Sun Deck](28-3d-marble-maze/evidence/restore/before.png) | [Paused with zero falls](28-3d-marble-maze/evidence/restore/restored.png) |
| First-Person Key Hunt | [Courtyard Hut](30-first-person-key-hunt/evidence/restore/before.png) | [Guided practice with auto turn](30-first-person-key-hunt/evidence/restore/restored.png) |
| Kart Time Trial | [Harbor Oval countdown](31-kart-time-trial/evidence/restore/before.png) | [Pit stop on Harbor Oval](31-kart-time-trial/evidence/restore/restored.png) |
| Thermal Glider | [First Bank countdown](32-thermal-glider/evidence/restore/before.png) | [First Bank on hold](32-thermal-glider/evidence/restore/restored.png) |

After installing the isolated builds with verify_tour.py, run the following from gles2-games on an unlocked 720 × 1280 test phone. This resets each listed .tour save and ends only its background process. Compare before.png and restored.png in each output folder.

```sh
python3 verify_restore.py 23 28 30 31 32 --output "$(mktemp -d)"
```

## Extended device session

The retained battery logs include 193 readings from 30 games between 06:59 and 09:20 UTC on December 12, 2026. The Android battery sensor ranged from 32.7 to 37.2 °C. These are intermittent samples across multiple games. They do not measure GPU temperature or establish a thermal limit.

| Longer run | Active PSS after the launch sample | Frame rate |
| --- | --- | --- |
| [Beat Lanes, eight songs and practice](17-beat-lanes/evidence/retest/pss-kib.txt) | 29,210–30,106 KiB | 60.0–60.5 FPS |
| [Switchyard, five shifts and retries](20-switchyard/evidence/pss-kib.txt) | 34,806–35,289 KiB | 60.2–60.5 FPS |
| [Kart Time Trial, nine laps](31-kart-time-trial/evidence/retest/pss-kib.txt) | 43,367–44,744 KiB | 59.4–60.5 FPS |

Each row uses samples from one scripted session. No large sustained memory increase was apparent in these three runs. Longer individual runs would be needed to rule out gradual leaks. An interrupted Firefly Choir instrumentation run logged a disconnected UiAutomation session. A second run on a fresh test save completed both books and the duet.

## Final regular build checks

On December 12, 2026, the [local suite](checks/models.txt) passed 41 test programs across all 40 games. For each [installed game](checks/installed.tsv), the SHA-256 of the installed base APK matched the corresponding local debug build. The launcher intent opened the regular MainActivity and the window manager reported that package in focus. No new game crash appeared in the Android crash buffer during the launch sweep. All isolated tour and runner packages were removed. The launch check covers startup only. The gameplay runs above used the separate test packages.
