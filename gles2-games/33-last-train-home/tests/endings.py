#!/usr/bin/env python3
"""Play a second decision in each completed mystery on the isolated phone copy."""
from pathlib import Path
import argparse
import hashlib
import json
import re
import subprocess
import sys
import time

GAME = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(GAME.parent))
from checks.persist import preferences, run as reopen
from verify_tour import valid_capture

APP = "com.ksu.phonegames.last_train_home.tour"
CASES = (
    (("23", "25", "01", "67"), (1, 2, 2, 1)),
    (("34", "25", "01", "78"), (0, 1, 2, 0)),
    (("34", "25", "17", "67"), (0, 2, 1, 1)),
)


def play(serial, out):
    out.mkdir(parents=True, exist_ok=False)

    def adb(*args):
        return subprocess.check_output(["adb", "-s", serial, *args], timeout=45)

    def shell(*args):
        return adb("shell", *args).decode().strip()

    def require(ok, reason):
        if not ok:
            raise RuntimeError(reason)

    def saved(i):
        rows = preferences(shell, APP)
        data, = [values[f"save{i}"][1] for values in rows.values() if f"save{i}" in values]
        return list(map(int, data.split(",")))

    def focus():
        require(APP + "/" in shell("dumpsys window windows | grep mCurrentFocus"), "Unexpected window")

    def touch(x, y):
        focus()
        shell("input", "tap", str(x * 2), str(y * 2))
        time.sleep(.23)

    require("720x1280" in shell("wm", "size"), "Use portrait S III")
    apk = GAME/"app/build/outputs/apk/debug/app-debug.apk"
    on_phone = shell("pm", "path", APP).removeprefix("package:")
    require(re.fullmatch(r'/data/app/[a-z0-9_.-]+/base.apk', on_phone), "Missing isolated game")
    digest = hashlib.sha256(apk.read_bytes()).hexdigest()
    require(shell("sha256sum", on_phone).split()[0] == digest, "Test build differs")
    (out/"identity.txt").write_text(APP+" "+digest+"\n")
    original = [saved(i) for i in range(3)]
    for i, row in enumerate(original):
        require(row[0] == 4 and row[4] == i % 2 and row[6] == 1 << (i % 2),
                "Run the fresh three-case tour before this check")
    (out/"original.json").write_text(json.dumps(original))
    shell("am", "force-stop", APP)
    launch = shell("am", "start", "-W", "-n", APP+"/"+APP[:-5]+".MainActivity")
    require("Status: ok" in launch, "Launch failed")
    time.sleep(1.5)
    for i, (links, answers) in enumerate(CASES):
        touch(180, 313+i*86)
        touch(267, 581)  # replay
        touch(180, 510)  # confirm
        touch(180, 510)  # notebook
        for step, pair in enumerate(links):
            for item in map(int, pair):
                touch(66+112*(item % 3), 218+75*(item // 3))
                touch(172, 598)
            touch(180, 510)
            if step < 3:
                touch(180, 409+62*answers[step])
                touch(64, 537)  # close the new evidence file
            else:
                touch(93+168*answers[step], 510)
                touch(180, 526)
                touch(180, 508+77*(1-i % 2))
            state = saved(i)
            print(i+1, step+1, state, flush=True)
            require(state[0] == step+1, "Lead did not advance")
        require(state[4] == 1-i % 2 and state[6:] == [3, 1], "Ending history or star lost")
        for _ in range(3):
            focus()
            raw = adb("exec-out", "screencap", "-p")
            focus()
            if valid_capture(raw):
                (out/f"ending-{i+1}.png").write_bytes(raw)
                break
        else:
            raise RuntimeError("Damaged ending capture")
        touch(88, 581)
    shell("input", "keyevent", "HOME")
    time.sleep(.8)
    reopen(33, out/"reopened", serial)
    for i in range(3):
        require(saved(i)[6:] == [3, 1], "Cold launch lost history or star")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", required=True)
    parser.add_argument("--output", required=True, type=Path)
    opts = parser.parse_args()
    play(opts.serial, opts.output)
