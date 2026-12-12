# Parade Pals checks

Run `sh tests/check.sh` from 38-parade-pals with Java 17. It checks the five phrase scores, demonstration timing, rehearsal holds and repeated mistakes, restoration, a fully missed run, early and late boundaries, duplicate taps and 7,500 runs with ±190 ms of simulated timing error. The clock in the Android app uses the playback head of the song, with a monotonic fallback if audio is unavailable.

`./gradlew --offline :app:assembleDebug` builds the regular game. `python3 ../verify_tour.py 38 --offline --output /tmp/parade-run` installs an isolated tour on an unlocked 720 × 1280 S III. Choose a fresh output directory. The tour taps visible controls, reads the same screen descriptions used by accessibility services and plays memorized scores. It checks the letter toggle, a deliberate mismatch, rehearsal waiting, pause and resume, five complete parades, and a relaunch for the record screen. A scripted match validates timing and touch acceptance. It does not judge speaker latency, musical balance or children's ability to follow a phrase.

`python3 tests/audio.py` regenerates the short band replies and effects. ParadeTrack builds accompaniment, lead-in, demonstrations and final chord from the selected score at playback time.
