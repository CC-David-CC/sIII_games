# Shadow Patrol verification

Run from 18-shadow-patrol with Java 17.

* `sh tests/check.sh` compiles the production Gallery and a stand-alone verifier. Breadth-first search explores tile, patrol phase and seal possession using ordinary game actions. U, R, D and L are adjacent tiles. W waits on the same tile. The verifier exercises cover, contact and movement rules, both alarm causes, undo, recovery and serialization. It reports two shortest routes for each room, one with an optional seal and one with the seal required.
* `./gradlew --offline :app:assembleDebug` builds the regular app.
* `python3 ../verify_tour.py 18 --offline --output /tmp/patrol-run` builds the isolated tour package, installs it on an unlocked 720 × 1280 S III and collects screenshots, instrumentation results and telemetry. Choose a fresh output directory for each repeat. The script sends taps at the visible tile centers and buttons, reads screen descriptions and takes screenshots. It first tries invalid moves, a preview, pause and resume, both alarm types, retry and practice undo. It then finishes Pillar Hall without a seal, all six seal routes, reopens the game and enters Moon Vault. Inspect the records screenshot after relaunch.
* `python3 tests/music.py` regenerates the original audio assets.

The scripted tour demonstrates repeatable ordinary input. Human difficulty, touch comfort, audio mix and extended performance need separate assessment.
