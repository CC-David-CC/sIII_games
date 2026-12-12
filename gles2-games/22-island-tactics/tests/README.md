# Island Tactics verification

Run from 22-island-tactics.

* `sh tests/check.sh` compiles the production rules with Java 17 and searches normal legal moves for a win against each solo captain. It prints moves as source and destination cell numbers, 0–35 in reading order. The test compares the actual reachable set with an independent cost calculation in 480 seeded games, validates the two-step waypoints and bot moves, restores a saved position, rewinds practice and replays a first-to-two cup plus a repetition draw.
* `./gradlew --offline :app:assembleDebug` builds the regular application.
* `python3 ../verify_tour.py 22 --offline --output /tmp/islands-run` builds and installs an isolated package on an unlocked 720 × 1280 S III. Use a new output directory each time. The tour sends ordinary taps to scout and tile centers, reads screen descriptions and records screenshots. It covers an illegal hill, opponent selection, pause and resume, practice undo, a loss and retry, all six solo wins and a three-round cup. Inspect the records after relaunch.
* `python3 tests/music.py` recreates the original soundtrack and cues.

All these checks are automated. The route tests can establish feasibility and explore balance, but human feedback on strategic depth and a longer device run are still useful.
