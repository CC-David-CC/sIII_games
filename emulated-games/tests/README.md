# Astra technical checks on the development S III

Only the owner's development phone may be used. The injected touches below target disposable test variants. They share the production code and add diagnostic logs. The helper uses Android UiAutomation and rejects a foreground package outside the specified test app. Keep the screen unlocked and the phone free of other input. No human play is part of this procedure.

## GBA, SNES and NES

Use text-only tests on the authorized S III. Start with a charged, unlocked device and the owner's inputs from [the catalog](../SYSTEMS.md). The isolated test packages have a different Android application ID. The ordinary app files are never read by the touch helper. No screen capture is needed.

```sh
export ANDROID_SERIAL=751ddf46
./build-systems.sh --tour --install
bash tests/touch/build.sh
python3 tests/systems_tour.py | tee build/ports/tour-check.log
test "$(grep -c '^PASS ' build/ports/tour-check.log)" = 36
python3 tests/systems_finish.py --tour
python3 tests/systems_audio.py
# Check the demanding SNES title and a GBA game with a silent opening separately
python3 tests/systems_audio.py --extended yoshi finalsix
```

To repeat one isolated check, pass the exact suffix to tests/systems_tour.py. If the app is already running, force-stop its .tour package first. The test sends a direction and action at the same time and checks the combined mask. It also checks shoulders and the four SNES face buttons, the run-assist chord where configured and the Duck Hunt pointer. It presses Save bookmark, changes input, reloads the bookmark and closes. It checks the save header, ROM digest, payload length and CRC, then cold-starts the app and looks for a successful restore. The later sound test presses Start and action buttons again if the opening sample was quiet or showed underruns.

The first three-second sample includes startup. AudioTrack's counter can include startup starvation. The hash of sampled pixels indicates whether the core changed the picture. Only counters and diagnostic strings are retained. No result establishes unique display timing, reaching a particular level, scoring a hit, full-game stability or enjoyment.

Rebuild and verify the ordinary apps. The launch option opens each new application once and checks private resume file creation. Use it for first installation only. The final verifier expects the previously installed 13 handheld APKs and their matching local copies. The cleanup option removes only the 36 new disposable variants and the helper.

```sh
./build-systems.sh
python3 tests/systems_finish.py --install --launch --cleanup | tee build/ports/install.log
python3 tests/systems_results.py
python3 tests/source_only.py
```

For the development run, tests/systems_retest.py uses the batch logs to repeat interrupted checks and tests of superseded builds. tests/systems_results.py uses the resulting inventory, ordinary launch logs and test logs to produce a local CSV. Keep the entire build directory private. With the earlier GB/GBC records and core probe logs present, run python3 benchmark/report.py followed by python3 tests/check_report.py to refresh and check the combined table. The two owner-supplied titles outside the pack do not appear in that table.

## Earlier GB and GBC checks

Run from emulated-games with the SDK environment in [the build guide](../README.md).

```sh
export ANDROID_SERIAL=751ddf46
./build.sh --tour --install
bash tests/touch/build.sh
mkdir -p build/astra
python3 tests/tours.py $(tail -n +3 cartridges.tsv | cut -f1) | tee build/astra/tours.log
test "$(grep -c '^PASS ' build/astra/tours.log)" = 11
```

The text-only test sends Start, A and B, changes speed and holds a direction while tapping A. Mario's run assist must also send B. It saves a bookmark, sends another order, requests restoration and closes. It verifies CRCs for the bookmark, resume file and battery RAM where supported. It force-stops only the disposable app and checks that the next process logged a successful resume. Exact scene content varies. Apparent movement in a menu cannot establish that a later level works.

The test helper accepts comma-separated commands. For example, to open the source notice in a disposable test copy, use

```sh
adb shell am instrument -w -e game kirby -e keys m,h,600 com.ksu.carttouch/.Touch
```

Letters a/b press action buttons, s/e press Start/Select, u/d/l/r move, m pauses, p resumes, k/o save/load a bookmark, t restarts, n/y cancel/confirm, q closes, v toggles sound, f invokes the cartridge-specific shortcut and x changes speed. A numeric suffix extends the hold in milliseconds. A number alone waits. The jump sequence injects two concurrent pointers.

The separate historical reset test uses a disposable Crystal or Yellow file saved in-game. With the corresponding unpaused test copy in the foreground, run `python3 tests/check_reset.py crystal` or `python3 tests/check_reset.py yellow`. It compares the last committed battery file before and immediately after a confirmed reset. The game may legitimately write new battery data on its next pause.

After recording test results, remove only the disposable helper and test variants. Rebuild the ordinary packages before installation. The installer uses in-place updates. Never uninstall an ordinary package to test restoration.

```sh
adb uninstall com.ksu.carttouch
for name in $(cut -f1 cartridges.tsv); do adb uninstall "com.ksu.cartridge.$name.tour"; done
./build.sh --install
python3 tests/check_apks.py --phone > build/astra/on-phone.txt
# Only on a first installation of the eleven new packages
python3 tests/smoke.py > build/astra/smoke.log
```

The first-launch check opens each of the eleven new apps and backgrounds it without issuing gameplay commands. It checks foreground focus and private file creation. Yellow and Sour Crystal are excluded. The APK checker compares signatures, contents, SHA-256, notices and UIDs. See [core measurements](../benchmark/README.md) for the independent speed test.
