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
serial = parser.parse_args().serial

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
    m = re.search('name="mix">B1([a-g]+)<', s)
    return m[1].rstrip("a") if m else "-"


matches = []
for i in range(3):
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
    for x, y in START[49]:
        if app + "/" not in shell("dumpsys window windows |grep mCurrentFocus"):
            raise RuntimeError("Lost focus")
        shell("input", "tap", str(x), str(y))
        time.sleep(0.35)
        notes.append(read())
    matches.append(notes == ["-", "b", "bg", "bg"])
    print(
        "Trial",
        i + 1,
        "at launch, circle, flower, loop",
        notes,
        "match",
        matches[-1],
        flush=True,
    )
    shell("input", "keyevent", "HOME")

if not all(matches):
    raise SystemExit("Extra or missing notes in a fresh loop")
