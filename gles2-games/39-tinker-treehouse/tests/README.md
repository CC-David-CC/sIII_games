# Tinker Treehouse checks

From 39-tinker-treehouse run `sh tests/check.sh` under Java 17. It builds every example through gadget selection, placement and rotation. It checks stars, different successful layouts, loop termination, failed attempts, inventory limits, restoring mid-run and hints after 2,200 randomized constructions. Replay a machine with Go and use Undo to change an individual piece.

`./gradlew --offline :app:assembleDebug` builds the regular app. `python3 ../verify_tour.py 39 --offline --output /tmp/treehouse-run` builds and installs the isolated touch tour on the unlocked 720 × 1280 S III. Choose a fresh directory. It tests a failed run, fixed pieces, repair, undo, a route skipping the optional star, ten star constructions, pausing and stopping an active run and a custom workshop layout after relaunch. It uses no direct board mutations.

`python3 tests/audio.py` regenerates the music and effects. These are automated checks. Reading comfort, discovery, creativity and enjoyment still need hands-on testing with children.

The custom layout uses eight gadgets. Reopening this board selects Split, the first tool in the workshop example. The tour runs the restored machine again and checks that all three homes light up without a star.
