# Pocket Pinball checks

From 26-pocket-pinball run `sh tests/check.sh` under Java 17. This compiles the real Pin rules and replays all five tables, including three ordinary drains and a separate gold shot per table. Every winning path is run for each of 57 hold delays spanning 133–367 ms of simulation time. After a magnetic shot the first 450 ms of game time run at 68% speed, making this roughly 196–539 ms of real time. Tap within 24 table units (48 physical pixels on the S III) to aim at the center of a bumper. The verifier also checks 800 random flipper runs, maximum speed, independent release, solid contacts during scoring cooldown, unlimited practice and restoring a catch.

`./gradlew --offline :app:assembleDebug` builds the regular app. Run `python3 ../verify_tour.py 26 --offline --output /tmp/pinball-run` for a separate instrumentation install on an unlocked 720 × 1280 S III. Choose a fresh output directory. The test sends ordinary single and two-finger inputs, reads screen descriptions, captures the independent flipper states, exercises practice, pause, loss and retry, and plays each board from launch through the last bumper. It relies on the same hold-to-catch mechanic as the player. Inspect the records screenshot after relaunch.

`python3 tests/music.py` regenerates the original electro loop and effects. Automated verification does not measure human timing preferences or sustained thermal behavior.

Conventional 75 ms taps were also swept across impact times. The widest contiguous windows for an upward strike on the five tables were 363, 183, 729, 150 and 567 ms in simulation. The phone victories used magnetic catches.
