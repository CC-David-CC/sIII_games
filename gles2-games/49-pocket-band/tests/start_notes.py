"""Check for a spurious note when starting the isolated Pocket Band app."""

import argparse
import re
import subprocess as sp
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[2]))
from verify_restore import START

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--serial", required=True)
parser.add_argument("--runs", type=int, choices=range(1,101), default=3)
parser.add_argument("--interrupt", action="store_true",
                    help="Pause, toggle notes twice and reopen the saved score on each run")
options = parser.parse_args()
serial = options.serial

app = "com.ksu.phonegames.pocket_band.tour"
activity = app + "/com.ksu.phonegames.pocket_band.MainActivity"


def shell(*words):
    return sp.check_output(["adb", "-s", serial, "shell", *words], text=True).strip()


def read():
    s = shell(
        "run-as",
        app,
        "sh",
        "-c",
        "'if [ -f shared_prefs/studio.xml ]; then cat shared_prefs/studio.xml; fi'",
    )
    m = re.search('name="mix">B1([a-g]{24})<', s)
    if m:
        return m[1].rstrip("a")
    return "invalid" if 'name="mix"' in s else "-"


def hit(x, y):
    if app + "/" not in shell("dumpsys window windows |grep mCurrentFocus"):
        raise RuntimeError("Lost focus")
    shell("input", "tap", str(x), str(y))
    time.sleep(0.35)


matches = []
for i in range(options.runs):
    if shell("pm", "clear", app) != "Success":
        raise RuntimeError("Install the isolated 49 tour first")
    if "Status: ok" not in shell(
        "am",
        "start",
        "-W",
        "-a",
        "android.intent.action.MAIN",
        "-c",
        "android.intent.category.LAUNCHER",
        "-f",
        "0x10200000",
        "-n",
        activity,
    ):
        raise RuntimeError("Launch failed")
    time.sleep(1.6)
    notes = [read()]
    for number, (x, y) in enumerate(START[49]):
        if options.interrupt and number == 1 and i%2:
            hit(130, 222)  # same musician must not rewind the cursor
        hit(x, y)
        notes.append(read())
    expected = ["-", "b", "bg", "bg"]
    if options.interrupt:
        hit(640, 48)
        hit(172, 920)
        hit(172, 920)
        hit(316, 754)
        notes.append(read())
        shell("input", "keyevent", "HOME")
        time.sleep(.6)
        shell("am", "force-stop", app)
        if "Status: ok" not in shell("am", "start", "-W", "-n", activity):
            raise RuntimeError("Failed to reopen")
        time.sleep(1.25)
        notes.append(read())
        expected.extend(["bg", "bg"])
    matches.append(notes == expected)
    print(
        "Trial",
        i + 1,
        "launch, circle, flower, loop" + (", pause, restart" if options.interrupt else ""),
        notes,
        "match",
        matches[-1],
        flush=True,
    )
    shell("input", "keyevent", "HOME")

if not all(matches):
    raise SystemExit("Extra or missing notes in a fresh loop")
