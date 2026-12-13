#!/usr/bin/env python3
"""Run one isolated touchscreen workload. Clears only the .tour package."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess as sp
import sys

GAME = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(GAME.parent))
from verify_tour import valid_capture

APP = "com.ksu.phonegames.keeper41.tour"
RUNNER = APP + ".test/android.test.InstrumentationTestRunner"
MEASURE = {"pace", "seek", "memory"}
ASSETS = GAME/"app/build/outputs/apk"


def run(*cmd):
    return sp.check_output(cmd, text=True, cwd=GAME).strip()


def read_artifact(adb, name):
    # exec-out can exit successfully despite a truncated USB transfer. Read
    # the very same cached image again before the next workload clears it.
    cmd = [*adb, "exec-out", "run-as", APP, "cat", "cache/" + name]
    for _ in range(3):
        raw = sp.check_output(cmd, timeout=30)
        if raw and (not name.endswith(".png") or valid_capture(raw)):
            return raw
    raise RuntimeError("Incomplete device evidence " + name)


def drags(out):
    gestures = {}
    for line in (out/"touch-drag.txt").read_text().splitlines():
        _, kind, *values = line.split()
        if kind in {"gesture", "landing", "release"}:
            gestures.setdefault(int(values[0]), {})[kind] = list(map(int, values[1:]))
    if len(gestures) != 100:
        raise RuntimeError("expected 100 drag gestures")
    draws = []
    for line in (out/"drag.log").read_text().splitlines():
        m = re.search(r"K41Perf\s*:\s*DRAW (\d+) (\d+) (\d+)", line)
        if m:
            draws.append(tuple(map(int, m.groups())))
    results = []
    for i in range(100):
        data = gestures[i]
        first, = data["gesture"]
        landed, = data["landing"]
        release, target, actual = data["release"]
        end = gestures[i+1]["gesture"][0] if i < 99 else release+650_000_000
        frames = [(t, tick) for _, t, tick in draws if first <= t < end]
        matches = [t for t, tick in frames if t >= landed and tick == target]
        if target != actual or not frames or frames[-1][1] != target:
            raise RuntimeError("drag %d missed the final tick" % i)
        if matches and any(t > matches[0] and tick != target for t, tick in frames):
            raise RuntimeError("drag %d drew an obsolete frame" % i)
        already = frames[-1][0] < landed
        delay = 0 if already else (matches[0]-landed)/1e6
        results.append(dict(gesture=i, draws=len(frames), target=target, actual=actual,
                            already_drawn=already, final_move_to_draw_ms=delay))
    report = dict(gestures=results, correct=len(results), worst_final_move_to_draw_ms=max(
        r["final_move_to_draw_ms"] for r in results), drawn_updates=sum(r["draws"] for r in results),
        submitted_positions=1700)
    (out/"drag.json").write_text(json.dumps(report, indent=2)+"\n")
    print("100/100 releases settled, %d draw callbacks across 1700 requested positions" % report["drawn_updates"])


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--mode", choices=["tour", "campaign", "restore", "screen", "still", "pace", "seek", "memory", "drag"], required=True)
    p.add_argument("--output", required=True, type=Path)
    p.add_argument("--serial", default=os.getenv("ANDROID_SERIAL"))
    p.add_argument("--quality", choices=["flat", "iron", "full"], default="full")
    p.add_argument("--warmup", type=int, default=120)
    p.add_argument("--seconds", type=int, default=600)
    p.add_argument("--installed", action="store_true", help="reuse installed tour and test APKs")
    a = p.parse_args()
    if a.warmup < 0 or a.seconds <= 0:
        p.error("warmup must be nonnegative and seconds must be positive")
    out = a.output.resolve()
    out.mkdir(parents=True, exist_ok=True)
    if any(out.iterdir()):
        p.error("need an empty result directory")
    adb = ["adb"] + (["-s", a.serial] if a.serial else [])
    shell = adb + ["shell"]
    if "720x1280" not in run(*shell, "wm", "size"):
        p.error("expected 720 x 1280 device")
    files = [ASSETS/"debug/app-debug.apk", ASSETS/"androidTest/debug/app-debug-androidTest.apk"]
    if not a.installed:
        sp.run(["./gradlew", "--max-workers=4", "-PtourTest", ":app:assembleDebug",
                ":app:assembleDebugAndroidTest"], check=True, cwd=GAME)
        for file, package in zip(files, (APP, APP+".test")):
            if json.loads((file.parent/"output-metadata.json").read_text())["applicationId"] != package:
                raise RuntimeError("refusing to install a non-tour APK")
            if "Success" not in run(*adb, "install", "-r", file):
                raise RuntimeError("installation failed")
    meta = {"quality": a.quality, "mode": a.mode}
    for file, package in zip(files, (APP, APP+".test")):
        remote = run(*shell, "pm", "path", package)
        if not re.fullmatch(r"package:/[A-Za-z0-9_./+=-]+", remote):
            raise RuntimeError("expected a single installed package " + package)
        actual = run(*shell, "sha256sum", remote[8:]).split()[0]
        if not a.installed and actual != hashlib.sha256(file.read_bytes()).hexdigest():
            raise RuntimeError("APK hash changed")
        meta[package] = actual
    (out/"run.json").write_text(json.dumps(meta, indent=2)+"\n")
    if run(*shell, "pm", "clear", APP) != "Success":
        raise RuntimeError("could not clear isolated tour sandbox")
    sandbox = shell + ["run-as", APP]
    run(*sandbox, "mkdir", "-p", "cache")

    def config(filename, value):
        sp.run([*shell, f"run-as {APP} sh -c 'cat > cache/{filename}'"],
               input=str(value)+"\n", text=True, check=True)
        if run(*sandbox, "cat", "cache/"+filename) != str(value):
            raise RuntimeError("cannot configure workload")

    def collect():
        for name in run(*sandbox, "ls", "cache").split():
            if re.fullmatch(r"([A-Za-z0-9_-]+\.png|touch-[a-z]+\.txt)", name):
                (out/name).write_bytes(read_artifact(adb, name))
        if a.mode == "campaign":
            for floor in range(1, 13):
                if not (out / f"won-{floor}.png").is_file():
                    raise RuntimeError(f"Missing floor {floor} completion image")

    if a.quality != "full":
        config(a.quality, 1)
    if a.mode == "pace":
        config("duration", a.warmup+a.seconds+1)
    workloads = ("interrupt", "restore") if a.mode == "restore" else (a.mode,)
    for mode in workloads:
        if mode == "restore":
            run(*shell, "am", "force-stop", APP)
        config("measure" if mode in MEASURE or mode == "drag" else "workload", mode)
        driver = shell + ["am", "instrument", "-w", RUNNER]
        if mode in MEASURE:
            driver = [sys.executable, "-u", GAME/"tests/perf/measure.py", out/"perf",
                      "--mode", mode, "--warmup", str(a.warmup), "--seconds", str(a.seconds),
                      "--label", a.quality, "--wait", "330",
                      *(["--serial", a.serial] if a.serial else []),
                      *([] if a.installed else ["--apk", files[0]]), "--run", *driver]
        log = out/("instrument-"+mode+".txt")
        if mode == "drag":
            capture = (out/"drag.log").open("wb")
            watcher = sp.Popen([*adb, "logcat", "-v", "threadtime", "-T", "1", "-s", "K41Perf:I"],
                               stdout=capture)
        try:
            with log.open("w") as stream:
                with sp.Popen(driver, stdout=sp.PIPE, stderr=sp.STDOUT, text=True) as proc:
                    for line in proc.stdout:
                        print(line, end="", flush=True)
                        stream.write(line)
            if proc.returncode or not re.search(r"OK \(\d+ tests?\)", log.read_text()):
                raise RuntimeError("tour failed, see "+str(log))
        finally:
            if mode == "drag":
                watcher.terminate()
                watcher.wait(timeout=5)
                capture.close()
            collect()
            run(*sandbox, "rm", "-f", "cache/measure", "cache/workload")
        if mode == "drag":
            drags(out)
    run(*sandbox, "rm", "-f", "cache/flat", "cache/iron", "cache/duration")


if __name__ == "__main__":
    main()
