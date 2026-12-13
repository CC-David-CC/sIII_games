# Pocket Band checks

Run from `gles2-games`.

```sh
python3 check_models.py 49 -v
python3 verify_tour.py 49 --offline --fresh --runs 2 --output "$(mktemp -d)"
cd 49-pocket-band
./gradlew --offline --max-workers=2 :app:assembleDebug
```

The JVM test uses the same Band model as the app. It compares multitrack playback masks under two frame intervals, covers three tempos, exercises quantization, import and undo, and checks all nine practice songs with mistakes and replay. It round-trips a lesson mid-demo, rejects malformed scores and stresses 1,000 edits. This does not measure the phone’s audio latency.

BandTour reads the visible activity description and injects ordinary taps. It records and edits a loop, adds drums, overdubs horns, pauses, undoes an edit, plays nine songs, repeats the first song after a mistake, imports a part and relaunches the activity. Look at the saved screenshots. For a manual check, slide across the pads, play with both hands and pause the loop. Test the Notes and Music switches separately. Return from the background and verify that the music waits for Resume. A cold launch remembers the score and starts stopped.

Generate all original samples with `python3 tests/audio.py`. The app needs no microphone. The score format starts with B1 and stores 24 characters in instrument order. Each row has eight steps with a for a rest and b through g for the six pads. The normal APK is at `app/build/outputs/apk/debug/app-debug.apk` after the last command.

For the startup follow-up, run `python3 49-pocket-band/tests/start_notes.py --serial "$ANDROID_SERIAL"` from gles2-games with the disposable app installed. This resets only Pocket Band's tour package and checks three fresh launches. The expected sequence is blank, circle, circle plus flower, then the same two notes after starting the loop. See the [handset notes](../../checks/showcase/picture/README.md) for the first interrupted run and the follow-up.

Use `--runs 10 --interrupt` to check ten independent launches with a pause, two sound toggles, resume, Home, process stop and cold restart. Every second run also reselects Bells between the first and second note. The saved score must remain a circle and flower in that order with all remaining beats silent. Listen separately on the handset. Checking the score cannot detect an extra sound with no stored beat.
