# Button Buggy checks

From `gles2-games` run the model suite and the isolated phone tour.

```sh
python3 check_models.py 48 -v
python3 verify_tour.py 48 --fresh --runs 2 --offline --output "$(mktemp -d)"
cd 48-button-buggy
./gradlew --offline --max-workers=2 :app:assembleDebug
```

TrailTest exercises all 162 builds against the production 60 Hz model. It tests wrong shelves, retries, optional jumps, a serialized mid-drive state, and clean runs without any jumps. A failed trial keeps any star already caught on that stretch. Nothing times out.

BuggyTour uses screen taps and reads the public activity description in the isolated package. It visits the workshop, jumps for all three stars, pauses, deliberately stalls, changes three parts, tests the paddles and balloon, then reopens the garage. It builds for trails four through six on the visible shelves and drives each stretch without jumping. It checks for zero repairs and reopens the final build. Inspect the captures and check the red panda and the meter stay visible. Background the app on a hill and relaunch. Expect a paused view and a continuation from the same stretch after Android restores the task.

The normal APK is at `app/build/outputs/apk/debug/app-debug.apk` after the last command. Regenerate the original bundled WAVs with `python3 tests/audio.py` from this game directory.
