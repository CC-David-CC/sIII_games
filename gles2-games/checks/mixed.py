#!/usr/bin/env python3
"""Capture-free S III relay. Only disposable tours, with no test-state shortcuts."""
from pathlib import Path
import argparse
import csv
import gzip
import hashlib
import json
import re
import shlex
import subprocess
import sys
import time

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))
sys.path.insert(0, str(ROOT / "42-game-42/tests/perf"))
from analyze import NS, load_rings, timing, stats, valid
from qualify import digest
from checks.probe.run import targets

ROUTES = {17: "BeatTour#testTour", 31: "TouchTour#testTour", 33: "ExpressTour#testCases"}
BACKUPS = {28: "RollTour#testTour", 35: "OtterTour#testRapids"}
ACTIVE = ("song", "miss", "track", "case", "resume", "maze", "fall", "shortcut", "gentle", "river")


def check(ok, message):
    if not ok:
        raise RuntimeError(message)


def animation_windows(game, states, polls, frames):
    """Locate moving screens independently of whether any frames ran slowly.

    The test records the page before drawing. Match each change to the first
    presented buffer whose ready fence is at or after the draw marker. This is
    an estimate at page boundaries, not a frame ID. Keep the transition to the
    next still screen, and retain all raw request intervals in describe().
    """
    animated = {17: {"PLAY"}, 28: {"ROLL"}, 33: {"INTRO", "BOARD", "READ"}}[game]
    ready = {}
    for poll in polls:
        for line in poll["ring"].splitlines():
            fields = line.split()
            if len(fields) == 3 and all(s.isdigit() for s in fields):
                _, present, done = map(int, fields)
                if valid(done) and valid(present):
                    ready[present] = done
    changes = []
    moving = False
    for ns, page in states:
        if (page in animated) == moving:
            continue
        frame = next((p for p in frames if ready.get(p, 0) >= ns), None)
        check(frame is not None, f"Missing presentation for {page}")
        moving = not moving
        changes.append((frame, ns, page))
    check(changes and not moving, "No complete animation spans")
    spans, gaps = [], []
    for start, stop in zip(changes[::2], changes[1::2]):
        a, b = start[0], stop[0]
        check(a < b, "Screen changed without a displayed frame")
        selected = [t for t in frames if a <= t < b]
        intervals = [(y-x)/1e6 for x, y in zip(selected, selected[1:] + [b])]
        gaps.extend(intervals)
        seconds = (b-a)/NS
        spans.append(dict(start_ns=a, end_ns=b, seconds=seconds, start_page=start[2],
                          end_page=stop[2], displayed=len(selected),
                          min_1s=timing(selected, a, b).get("min_sliding_1s"),
                          max_ms=max(intervals)))
    seconds = sum(s["seconds"] for s in spans)
    return dict(changes=changes, spans=spans, seconds=seconds, count=len(gaps),
                fps=round(len(gaps)/seconds, 3), gap_ms=stats(gaps),
                over100=sum(ms > 100 for ms in gaps),
                min_1s=min((s["min_1s"] for s in spans if s["seconds"] >= 1), default=None))


def describe(trace):
    """Replay the original, complete raw rings. Include transitions in full_span."""
    text = (trace / "instrument.txt").read_text()
    marks = [(int(n), name) for n, name in re.findall(r'arcadeBoundary=(\d+) (\w+)', text)]
    check(len(marks) > 2 and "OK (1 test)" in text, f"Missing marks or failed run in {trace}")
    with gzip.open(trace / "rings.jsonl.gz", "rt") as f:
        polls = [json.loads(line) for line in f]
    lo, hi = marks[0][0], marks[-1][0]
    check(0 < lo < hi and marks == sorted(marks), "Invalid clock")
    times, coverage = load_rings(polls, lo, hi)
    full = timing(times, lo, hi)
    scenes = []
    gaps = []
    for (a, name), (b, _) in zip(marks, marks[1:]):
        if not name.startswith(ACTIVE):
            continue
        # Record both the entire request interval and interior presentations.
        # A result/paused panel can stop submitting until the next touch.
        selected = [t for t in times if a <= t < b]
        gaps.extend((y-x)/1e6 for x, y in zip(selected, selected[1:]))
        data = timing(selected, a, b)
        scenes.append(dict(scene=name, start_ns=a, end_ns=b, seconds=(b-a)/NS, **data))
    check(scenes, f"No active spans in {trace}")
    duration = sum(s["seconds"] for s in scenes)
    count = sum(s["count"] for s in scenes)
    summary = dict(instrumented_span_s=(hi-lo)/NS, full_span=full, coverage=coverage,
                   active_s=duration, active_fps=round(count / duration, 3),
                   min_1s=min((s.get("min_sliding_1s", 0) for s in scenes
                               if s["seconds"] >= 1), default=None),
                   gap_ms=stats(gaps), over100=sum(g > 100 for g in gaps), scenes=scenes,
                   markers=marks)
    draws = re.search(r'arcadeDraws=([0-9A-Z_, ]+)', text)
    if draws:
        states = [(int(t), p) for t, p in re.findall(r'(\d+) ([A-Z_]+),', draws[1])]
        game = json.loads((trace/"identity.json").read_text())["game"]
        summary["animation"] = animation_windows(game, states, polls, times)
        if game == 28:
            check(len(summary["animation"]["spans"]) == 8, "Missing fall, maze or shortcut")
    (trace / "result.json").write_text(json.dumps(summary, indent=2)+"\n")
    return summary


def adb(*args, timeout=30):
    return subprocess.check_output(["adb", "-s", serial, *args],
                                   text=True, timeout=timeout).strip()


def shell(command):
    return adb("shell", command)


def verify(n):
    folder, app = targets()[n]
    check(app.endswith(".tour"), "Not a disposable target")
    paths = {}
    for name, path in [(app, "debug/app-debug.apk"),
                       (app+".test", "androidTest/debug/app-debug-androidTest.apk")]:
        apk = folder / "app/build/outputs/apk" / path
        check(json.loads((apk.parent/"output-metadata.json").read_text())["applicationId"] == name,
              f"Wrong variant in {apk}")
        remote = shell("pm path "+name).removeprefix("package:")
        check(re.fullmatch(r"/data/app/[a-z0-9_.-]+/base.apk", remote), "No installed "+name)
        paths[name] = hashlib.sha256(apk.read_bytes()).hexdigest()
        check(shell("sha256sum "+remote).split()[0] == paths[name], "APK mismatch "+name)
    return dict(folder=folder.name, app=app, game=n, inputs=digest(folder), apks=paths)


def drive(trace, meta, origin):
    n, app = meta["game"], meta["app"]
    check(digest(ROOT/meta["folder"]) == meta["inputs"], "Source changed")
    trace.mkdir()
    base = app[:-5]
    layer = ("SurfaceView - " if n in (28, 31) else "") + app + "/" + base + ".MainActivity"
    (trace / "identity.json").write_text(json.dumps({**meta, "layer":layer}, indent=2)+"\n")
    print("Starting", trace.name, time.strftime("%T"), flush=True)
    check(shell("pm clear "+app) == "Success", "Could not clear tour")
    shell(f"run-as {app} mkdir -p cache && run-as {app} touch cache/measure-session")
    runner = app + ".test/android.test.InstrumentationTestRunner"
    args = ["adb", "-s", serial, "shell", "am", "instrument", "-w", "-r",
            "-e", "class", base+"."+(ROUTES | BACKUPS)[n], runner]
    started = time.monotonic()
    samples = []
    next_sample = started + 6
    with (trace/"instrument.txt").open("w") as report, \
            gzip.open(trace/"rings.jsonl.gz","wt",compresslevel=2) as rings, \
            subprocess.Popen(args, stdout=report, stderr=subprocess.STDOUT) as proc:
        while proc.poll() is None:
            now = time.monotonic()
            if now-started > 500:
                proc.terminate()
                shell("am force-stop "+app)
                raise RuntimeError("Workload stalled")
            raw = shell("dumpsys SurfaceFlinger --latency "+shlex.quote(layer))
            rings.write(json.dumps(dict(host_s=round(now-origin,4),ring=raw))+"\n")
            if now >= next_sample:
                mem = shell("dumpsys meminfo "+app+" | grep 'TOTAL:'")
                temp = shell("dumpsys battery | grep temperature")
                ps = re.search(r"TOTAL:\s+(\d+)",mem)
                th = re.search(r"temperature:\s+(\d+)",temp)
                samples.append(dict(host_s=round(now-origin,4),pss_kib=int(ps[1]) if ps else None,
                                    battery_tenths=int(th[1]) if th else None))
                next_sample += 30
            time.sleep(max(0,now + .58 - time.monotonic()))
    (trace/"samples.json").write_text(json.dumps(samples,indent=2)+"\n")
    shell("run-as "+app+" rm -f cache/measure-session")
    check(proc.returncode == 0, "Phone instrumentation failed")
    check(digest(ROOT/meta["folder"]) == meta["inputs"], "Source changed")
    return (round(started-origin,4), round(time.monotonic()-origin,4))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", required=True, type=Path)
    parser.add_argument("--serial", required=True)
    parser.add_argument("--backups", action="store_true", help="Measure both backup campaigns separately from the 30-minute run")
    parser.add_argument("--smoke", action="store_true", help="One pass, never qualifies")
    parser.add_argument("--analyze-only", action="store_true", help="Read saved traces without ADB")
    args = parser.parse_args()
    global serial
    serial = args.serial
    out = args.output
    if not args.analyze_only:
        check(serial == "751ddf46" and adb("get-serialno") == serial and
              shell("getprop ro.product.model") == "SPH-L710" and "720x1280" in shell("wm size"),
              "Wrong device")
        out.mkdir(parents=True)
        ids = {n:verify(n) for n in (BACKUPS if args.backups else ROUTES)}
        order = list(ids)
        begin = time.monotonic()
        visits = []
        warm = 0 if args.smoke else 120
        while time.monotonic()-begin<warm:
            n = order[len(visits)%len(order)] if args.backups else 17
            name = f"warm-{len(visits):02}-{n}"
            visits.append((name,*drive(out/name,ids[n],begin)))
        actual = time.monotonic()
        i = 0
        while i<len(order) or (not args.smoke and not args.backups and time.monotonic()-actual<1800):
            n = order[i%len(order)]
            name = f"play-{i:02}-{n}"
            visits.append((name,*drive(out/name,ids[n],begin)))
            i += 1
            summary = dict(smoke=args.smoke,backups=args.backups,warmup=actual-begin,continuous=time.monotonic()-actual,
                           visits=visits)
            (out/"visits.json").write_text(json.dumps(summary,indent=2)+"\n")
        shell("input keyevent HOME")
    with (out/"summary.csv").open("w") as f:
        table = csv.writer(f)
        table.writerow(["Pass","Request seconds","FPS","Minimum per second","p95 ms","p99 ms",
                        "Max ms",">100 ms","Warnings","Animation seconds","Animation FPS",
                        "Animation minimum","Animation p95 ms","Animation p99 ms",
                        "Animation max ms","Animation >100 ms"])
        for trace in sorted(out.glob("*-*-*")):
            if not trace.is_dir():
                continue
            row = describe(trace)
            line = [trace.name,round(row["active_s"],3),row["active_fps"],row["min_1s"],
                    *[row["gap_ms"].get(k) for k in ("p95","p99","max")],
                    row["over100"]," | ".join(row["coverage"]["warnings"])]
            if "animation" in row:
                a = row["animation"]
                line += [round(a["seconds"], 3), a["fps"], a["min_1s"],
                         *[a["gap_ms"][k] for k in ("p95", "p99", "max")], a["over100"]]
            table.writerow(line)
            print(*line)


if __name__ == "__main__":
    main()
