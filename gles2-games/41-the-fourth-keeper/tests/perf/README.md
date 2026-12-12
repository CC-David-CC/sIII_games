# The Fourth Keeper timing tools

Run from `41-the-fourth-keeper` with both isolated instrumentation packages installed on the SPH-L710. The collector reads only the tour activity's hardware Canvas layer. It shares the ADB adapter, SurfaceFlinger ring checks and timing math in `../42-game-42/tests/perf`. Keep those modules alongside this game. The test commands use Python 3 with the standard library.

For a complete run with installation and marker handling use the wrapper. The output folder holds a separate perf subfolder with the raw timings.

```sh
python3 tests/run41.py --mode pace --quality full --output "$(mktemp -d)"
python3 tests/run41.py --mode seek --quality full --output "$(mktemp -d)"
python3 tests/run41.py --mode memory --quality full --output "$(mktemp -d)"
python3 tests/run41.py --mode drag --quality full --output "$(mktemp -d)"
```

The following example shows the lower-level interface. The instrumentation reads `cache/measure` before starting. Set it to `pace` and write `721` to `cache/duration` for 120 s of warmup, 600 measured seconds and 1 s of post-roll. Use `seek` or `memory` for the respective separate run and set the collector mode to match. Use a new output directory on each attempt.

```sh
pkg=com.ksu.phonegames.keeper41.tour
adb shell run-as "$pkg" mkdir -p cache
printf 'pace\n' | adb shell "run-as $pkg sh -c 'cat >cache/measure'"
printf '721\n' | adb shell "run-as $pkg sh -c 'cat >cache/duration'"
python3 tests/perf/measure.py build/pace-a --mode pace --label initial \
  --run adb shell am instrument -w "$pkg.test/android.test.InstrumentationTestRunner"
python3 tests/perf/report.py build/pace-a
python3 tests/perf/test_report.py
```

Add `--serial SERIAL` and use `adb -s SERIAL` for the workload command if several devices are connected. `--apk FILE` verifies the local APK's SHA-256 before capture. To compare builds pass both output directories to `report.py`. It regenerates each summary from raw data and prints each result in turn. Keep the original logs. For a diagnostic window use `--warmup W --seconds S` with a matching `W+S+1` duration in seconds. Short captures report timing against the same thresholds, with full qualification disabled.

## Evidence and interpretation

* `meta.json` contains the app identity, selected activity layer, model, display, compositor, battery snapshots, installed APK hash, Git revision and dirty status. Battery temperature is reported in Android's tenths of a degree Celsius. Log markers use `System.nanoTime()` from the app PID. Wall time is only for collector supervision.
* `rings.jsonl.gz` saves each raw `dumpsys SurfaceFlinger --latency` poll at roughly 1.1 s intervals. The first line is the refresh period in ns. Each triplet contains desired, actual presentation and frame-ready times in ns. The analyzer deduplicates actual presentation timestamps and excludes unresolved sentinels. It checks consecutive overlapping rings, malformed rows, pending fences, plausible refresh cadence and coverage at both edges. Any such warning leaves the run unverified. Use `--layer EXACT_NAME` only if the automatic activity-layer choice differs from the name in `dumpsys SurfaceFlinger --list`.
* `game.log.gz` retains K41Perf messages. `START ns` begins warmup. Each `F drawEndNs room keeperCount tick` records the displayed game state at the end of the draw callback. Draw counts help check delivery and workload continuity. Display FPS comes from actual presentation timestamps. `END ns` follows the final measured frame. The report counts frames in half-open windows, includes gaps that cross a measurement boundary and uses nearest-rank percentiles. Intervals are banded in milliseconds. No gap is trimmed or snapped to a refresh grid.
* `rolling.csv` lists 10 s windows starting every second. `summary.json` also checks the exact minimum over every possible sliding 10 s window and compares the first and last 120 s. The summary tests 29.5 FPS average, 29.0 FPS minimum over 10 s, p95 at most 35 ms, p99 at most 51 ms and zero intervals over 100 ms. Check the reported room, keeper count, loop restarts and workload before using these figures.
* `seeks.csv` pairs `SEEK id requestNs targetTick` with `DRAW id drawEndNs shownTick`. The screen stays paused between requests. Each interval must contain exactly one new layer presentation and the displayed tick must match. Its ready fence must lie between draw completion and presentation. An extra redraw, wrong tick or missing fence makes attribution unverified. The latency includes the wait for actual presentation. The threshold is p95 strictly under 100 ms across 100 verified requests. Rapid drag accuracy and coalescing need separate input checks.
* `samples.jsonl` records `dumpsys meminfo` after the `BEFORE ns` and `AFTER ns operationCount` markers. The driver holds the same scene while each snapshot runs. The summary gives the changes in KiB over 100 operations. PSS can move with resource caches and garbage collection. A single pair of snapshots cannot establish the cause of growth.

The host tests generate synthetic timing records in temporary folders. Their results verify the collector's calculations and rejection cases only.

## Seek timing with repeated identical frames

The first isolated seek trace on the SPH-L710 showed why the timestamp of the next layer presentation alone is insufficient. All 100 requests had matching ticks in the draw log, yet the one SurfaceFlinger row presented inside each request had a ready fence from an earlier state. The first such timestamp even preceded the first correct draw. This pattern is consistent with a driver reporting a buffer's retirement. The trace cannot establish the precise cause or a display-latency pass. No timestamps are shifted across rows.

For a separate bound measurement the isolated seek workload schedules three extra invalidations after the correct frame. The timeline remains paused on the requested tick. The main report still applies its original single-frame rule. Run the supplemental check on the saved directory.

```sh
out=$(mktemp -d)
python3 tests/run41.py --mode seek --quality full --output "$out"
python3 tests/perf/bounds.py "$out/perf"
```

The supplemental script writes `seek-bounds.csv` and `seek-bounds.json` alongside the unchanged `seeks.csv` and `summary.json`. For each request it checks one matching initial draw plus three ordered redraws at the same tick before the next request. It accepts only complete SurfaceFlinger triplets from the activity layer. The time order must be request ≤ correct draw end ≤ desired ≤ ready ≤ reported presentation < next request or END. The earliest such reported time bounds the first correct frame from above if the timestamp denotes presentation or subsequent buffer retirement. This depends on the layer remaining on the logged tick and the driver timestamp representing a completed display operation. There is no independent measurement of light from the panel.

A result requires 100 complete bounds and clean ring coverage. The p95 threshold of 100 ms is strict. An upper bound above the threshold leaves actual first-display latency unresolved. Keep the extra redraws separate from the normal single-refresh experience. Draw completion and ready-fence statistics are diagnostic measurements only. The synthetic test supplies a misleading earlier retirement, checks that the analyzer selects the later same-state row, then changes one redraw tick and verifies that the analyzer withholds the aggregate bound.
