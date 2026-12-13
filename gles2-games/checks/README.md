# Two-week S III playtest

The playtest archive contains the 51 signed regular debug APKs, a local gallery with a phone capture per game, checksums, test results, start guide and workbook. It lives in the ignored build directory. One player keeps the S III for 14 days and returns it. The [start guide](START-HERE.txt) is enough. The workbook is optional for the owner. Its first-play threshold is one person per title. A completed row is a playtest record, and public showcase selection remains a separate decision.

## Repeating the run

Use one unlocked 720 × 1280 SPH-L710 with USB debugging authorized. Set ANDROID_SERIAL for that device. Run from gles2-games with the repository Android SDK, Java 17 and Gradle caches already populated. The numbered runs replace and reset only the disposable tour packages. The extended tests reuse the installed pair for each of Games 41–43. Keep the phone available throughout.

```sh
logs=$(mktemp -d)
out=$(mktemp -d)
python3 check_models.py -v > "$logs/models.txt"
python3 qualify.py --serial "$ANDROID_SERIAL" --output "$logs" $(seq 1 51)
checks/extended.sh "$ANDROID_SERIAL" "$logs/extended"
(cd 43-second-shift && python3 tests/ledger.py)
```

Each result directory contains the tour report, captured frames and an independent interrupted-process check. Read any failed instrumentation output before retrying. Move the failed number's directory aside to preserve it, fix the cause, then run the same command with just its number. Verify the APK pair is still the tour build before running extended tests. The measured pace checks include warmups and take at least 46 minutes in total. Inspect the reports even when the workloads finish successfully.

## Evidence and interpretation

Compare each numbered restore folder's before, restored and optional Back frame. Process replacement alone only verifies the PID change. Use one line per game in the [review list](showcase/reviews.txt) with the two-digit ID, capture stem, status and observation. Select a clean gameplay frame. Use before or restored for an interruption capture. Mark technical checks Passed, Review or Blocked. Keep any unresolved issue in the report.

```sh
python3 checks/collect.py "$logs" checks/showcase/reviews.txt checks/showcase
python3 playtest.py build --logs "$logs" --output "$out"
```

The phone table counts Android test methods and their reported execution times. Peak memory and battery temperature are occasional samples. Logged FPS measures app callbacks in games that emit them. They can include menus and pauses. Blank means unavailable. Use separate presentation traces for frame pacing. The input fingerprint covers the game app source, including Android tests and linked files, shared core source and app build script. APK hashes identify actual packages.

## Regular updates and packaging

Run `python3 -m unittest checks.test_playtest` to exercise the inventory rules with simulated ADB responses. The next operation uses adb install -r only for changed, previously registered games. It needs the original trusted tester kit's Build-manifest.csv. The initial inventory must match that file or the already staged replacements. An unrecognized package, signer or installed digest stops the update. Keep user data and previous APKs. Never uninstall an ordinary game to work around a signature error. The smoke check launches each game and goes Home without tapping through progress.

```sh
python3 playtest.py upgrade --save-checkpoints "$logs/private-saves" --serial "$ANDROID_SERIAL" --baseline "$original/Build-manifest.csv" --logs "$logs" --output "$out"
uv run --no-project --with openpyxl python playtest.py pack --logs "$logs" --output "$out"
```

For updates, use a new checkpoint directory under private, ignored storage outside the kit. This directory may contain real saves. Never distribute it with the test logs. Close the games and leave the phone idle. The protected upgrade checks the installed APK hashes against the trusted baseline first. It reads stable copies of preferences, internal files, databases and no-backup files from changed games under their own Android UIDs. It checks the new installed APK and the original file hashes before opening anything. If a file vanished it can recreate that missing name from a verified copy. A changed file blocks recovery. A checkpoint only covers the closed app at upgrade time.

If the upgrade stops, keep the affected game closed. Preserve the checkpoint and take another copy of surviving files in a separate private location. Identify both APK versions and the affected files before any further installation. Rehearse the same version pair and save format on a disposable installation. Never clear or downgrade a regular package, restore an old database over newer progress, or treat a second installation as a save repair.

When expanding a 50-game installation to 51, supply the trusted 50-game inventory and add `--add-new` to the upgrade command. This accepts additional packages only with the same signer as a baseline entry. The added games must be absent or already match the staged APK exactly. New installs omit the replacement flag.

For the Sudoku expansion we also used `--preserve-baseline` to leave existing games closed. This requires prior verified launches, identical input fingerprints, matching signers and identical hashes for the original, staged and installed APKs. Any discrepancy blocks installation before writing. The new manifest identifies carried-forward launches separately from fresh checks.

Build and upgrade use standard Python 3 and Android build tools 35.0.0 by default. Set ANDROID_HOME and BUILD_TOOLS to select a different SDK and build-tools version. Packaging uses openpyxl. Keep the exact revision and local changes with the owner records. Check the ZIP digest against the adjacent sha256 file, then verify SHA256SUMS inside a freshly extracted copy. Keep returned workbooks outside Git. An open human review remains for every title until first-time players have actually played it.

## Picture game samples

After the isolated tours, the Games 44–50 restore checks also press Resume. Compare before.png and resumed.png as well as restored.png. Confirm the same fitted pieces, animals, paint, fruit, vehicle, recorded notes or story page are present.

With all seven disposable packages installed, run the short display probe separately from screen capture.

```sh
python3 checks/picture_pace.py --serial "$ANDROID_SERIAL" --output "$logs/pace" $(seq 44 50)
```

This resets each isolated game, uses the visible opening controls from verify_restore.py and samples eight seconds on its activity layer. It polls the Android SurfaceFlinger latency ring and reuses Game 42's timestamp checks. The compressed polls, raw nanosecond window and summary allow recomputation. Inspect any warnings before reporting results. These short scenes measure animation after the opening actions. They do not cover every puzzle, input latency, screen transitions, long-session temperature or the two-week human playtest.

## Livestream qualification

Use a fresh directory per attempt and keep failed attempts. Hold the phone exclusively during each run. After a player takes it, wait for explicit handback. Check the [game-specific objectives](handoff-cases.tsv) and the [private rehearsal procedure](REHEARSAL.md). Use the actual candidate APK hash when recording feedback.

```sh
export ANDROID_SERIAL=751ddf46
rounds=$(mktemp -d)
python3 -m unittest checks.test_playtest
for stage in first second; do
    python3 qualify.py --serial "$ANDROID_SERIAL" --output "$rounds/$stage" --persistence $(seq 1 51) || break
done
python3 check_models.py -v > "$rounds/second/models.txt"
bash checks/probe/build.sh
python3 checks/probe/run.py --serial "$ANDROID_SERIAL" --output "$rounds/cold" --cold 5 33
python3 checks/probe/run.py --serial "$ANDROID_SERIAL" --output "$rounds/interrupt" --sound --screen-off $(seq 1 51)
python3 checks/probe/run.py --serial "$ANDROID_SERIAL" --output "$rounds/long" --endurance 1 24 39 40 46 49
python3 49-pocket-band/tests/start_notes.py --serial "$ANDROID_SERIAL" --runs 10 --interrupt
python3 checks/mixed.py --serial "$ANDROID_SERIAL" --output "$rounds/mixed"
python3 checks/mixed.py --serial "$ANDROID_SERIAL" --backups --output "$rounds/backups"
checks/extended.sh "$ANDROID_SERIAL" "$rounds/second/extended"
python3 checks/picture_pace.py --serial "$ANDROID_SERIAL" --output "$rounds/second/pace" $(seq 44 50)
```

The optional persistence step reads only synthetic tour preferences. Compare the values and cold start image after completed play, before the independent restore reset. Inspect changed keys individually. Unchanged preferences cannot prove a board, file or database survived. Review those using interrupted play, the game's own tests and captured states. The separate input helper resets only verified arcade tours. It checks canceled and overlapping touches, a drag outside, rapid taps and a transient audio focus request. Screen off may show a swipe screen. An owner must handle any credential screen. Read the before and awake images. Toggle values and audio focus alone cannot establish speaker quality or the absence of stray sound.

The mixed workload runs the numbered Android touch tests in a loop. It selects a test-only cache flag to suppress screenshots and collect monotonic time boundaries. Assertions and game rules are unchanged. SurfaceFlinger ring samples are stored alongside memory, battery temperature and each test report. Reprocess with the same command plus `--analyze-only`. Keep intervals above 100 ms. Distinguish application response, rendering and actual presentation timing. Check coverage warnings, static pages, cold starts and the transitions between sessions before interpreting frame rates. The production capture path requires separate evidence.

The first timing columns cover each request through the result check. These include the press, transitions and time spent looking at results. For Beat Lanes, Marble Maze and Last Train Home the test also reads the saved page before drawing. Marble Maze records the heads-up display and observes the separate 3D surface. It reports page changes after play. The animation columns match each change to the first displayed buffer whose ready time follows that observation. Treat boundaries as estimates. The last interval includes the transition to a still page. No interval is dropped because of its length. A short animation may have no full rolling second. Raw traces still include all waits and screen changes.

For a second process check on a moving board, run
`python3 verify_restore.py --serial "$ANDROID_SERIAL" --pause-after 1.7 --output "$rounds/frozen" 3 4 13 14 20 27 38 48`.
Compare the actual paused or finished screen on both sides of Home. The separate ordinary run keeps the game moving during the first capture.

For each new kit, pass a newly reviewed output directory to `checks/collect.py` and `playtest.py pack --reviews`. The packer derives the build ID from the commit and the sorted packages, input fingerprints, signed APK hashes and signers. Provide `handoff.csv` in the review directory with columns `Package,APK SHA-256,Handoff` in game order. Acceptable decisions are Passed, Review and Blocked. Only reviewed hashes marked Passed on both lists enter the player schedule. Without explicit decisions the guide stays owner-only. Keep detailed owner notes, including private feedback, outside the player guide.

For the two backup games, run the same measurement path separately after
their paired tours. This warms the S III for at least two minutes and then
times both campaigns. It preserves the touch-stick routes, three falls,
missed rescue and all six river successes. The physical sensor checks and
the 30-minute mixed session have their own results.

```sh
python3 checks/mixed.py --backups --serial "$ANDROID_SERIAL" --output "$logs/backups"
```

On short rounds, try a second interruption with
`--screen-off --sleep-on-input`. This sends the system sleep key directly
from the gesture sequence while the game is active. It logs the prompt
at that instant and records the image after wake. The ordinary screen-off
run takes its first screenshot before requesting sleep, which may give
the game time to finish. Keep both runs.
