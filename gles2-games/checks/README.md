# Two-week S III playtest

The playtest archive contains the 43 signed regular debug APKs, a local gallery with a phone capture per game, checksums, test results, start guide and workbook. It lives in the ignored build directory. Each game has a separate save on the shared handset. Use the guide in [START-HERE.txt](START-HERE.txt) for the 14-day rotation.

## Repeating the run

Use one unlocked 720 × 1280 SPH-L710 with USB debugging authorized. Set ANDROID_SERIAL for that device. Run from gles2-games with the repository Android SDK, Java 17 and Gradle caches already populated. The numbered runs replace and reset only the disposable tour packages. The extended tests reuse the installed pair for each of the last three games. Keep the phone available throughout.

```sh
logs=$(mktemp -d)
out=$(mktemp -d)
python3 check_models.py -v > "$logs/models.txt"
python3 qualify.py --serial "$ANDROID_SERIAL" --output "$logs" $(seq 1 43)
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

The next operation updates all 43 existing apps in place with adb install -r. It needs the original trusted tester kit's Build-manifest.csv. The initial inventory must match that file or the already staged replacements. An unrecognized package, signer or installed digest stops the update. Keep user data and previous APKs. Never uninstall an ordinary game to work around a signature error. The smoke check launches each updated game and goes Home without tapping through progress.

```sh
python3 playtest.py upgrade --serial "$ANDROID_SERIAL" --baseline "$original/Build-manifest.csv" --logs "$logs" --output "$out"
uv run --no-project --with openpyxl python playtest.py pack --logs "$logs" --output "$out"
```

Build and upgrade use standard Python 3 and Android build tools 35.0.0 by default. Set ANDROID_HOME and BUILD_TOOLS to select a different SDK and build-tools version. Packaging uses openpyxl. Commit the tested sources before naming the kit. Check the ZIP digest against the adjacent sha256 file, then verify SHA256SUMS inside a freshly extracted copy. Keep returned workbooks outside Git. An open human review remains for every title until first-time players have actually played it.
