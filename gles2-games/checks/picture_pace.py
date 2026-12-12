#!/usr/bin/env python3
"""Short S III activity-layer samples. Resets only installed picture game tours."""

import argparse
import gzip
import json
import re
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))
sys.path.insert(0, str(ROOT / "42-game-42/tests/perf"))
from analyze import NS, load_rings, timing, valid

from verify_restore import START


def sample(n, out, serial):
    (folder,) = ROOT.glob(f"{n}-*")
    config = (folder / "app/build.gradle.kts").read_text()
    base = re.search(r'applicationId = "(com\.ksu\.phonegames\.[a-z_]+)"', config)[1]
    app = base + ".tour"
    layer = app + "/" + base + ".MainActivity"

    def shell(*args):
        return subprocess.check_output(
            ["adb", "-s", serial, "shell", *args], text=True
        ).strip()

    if shell("getprop", "ro.product.model") != "SPH-L710" or "720x1280" not in shell(
        "wm", "size"
    ):
        raise RuntimeError("Use the target phone")
    if shell("pm", "clear", app) != "Success":
        raise RuntimeError("Install the isolated build first")
    if "Status: ok" not in shell("am", "start", "-W", "-n", layer):
        raise RuntimeError("Launch failed")
    time.sleep(1.25)

    def check():
        if app + "/" not in shell("dumpsys window windows | grep mCurrentFocus"):
            raise RuntimeError("Lost focus")

    check()
    for x, y in START[n]:
        shell("input", "tap", str(x), str(y))
        time.sleep(0.25)
    # Warm through the first draw, then use the device display clock for both boundaries.
    # Keep all intervals, recording repeats and checking that polls overlap.
    start = time.monotonic()
    rings = []
    while time.monotonic() - start < 9.6:
        rings.append(
            {
                "host_s": round(time.monotonic() - start, 4),
                "ring": shell("dumpsys", "SurfaceFlinger", "--latency", layer),
            }
        )
        time.sleep(0.60)
    check()
    shell("input", "keyevent", "HOME")
    with gzip.open(out / f"{n}.json.gz", "wt") as f:
        json.dump(rings, f)
    initial = [
        int(v[1])
        for row in rings[0]["ring"].splitlines()
        if len(v := row.split()) == 3 and valid(int(v[1]))
    ]
    if not initial:
        raise RuntimeError("Missing presentation clock")
    lo = max(initial) + NS // 2
    hi = lo + 8 * NS
    times, check_result = load_rings(rings, lo, hi)
    report = {
        "game": n,
        "app": app,
        "layer": layer,
        "lo": lo,
        "hi": hi,
        "taps": START[n],
        "display": timing(times, lo, hi),
        "checks": check_result,
    }
    (out / f"{n}.json").write_text(json.dumps(report, indent=2) + "\n")
    print(n, report["display"], check_result["warnings"], flush=True)


if __name__ == "__main__":
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("numbers", type=int, nargs="+", choices=range(44, 51))
    p.add_argument("--serial", required=True)
    p.add_argument("--output", type=Path, required=True)
    args = p.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    for n in args.numbers:
        sample(n, args.output, args.serial)
