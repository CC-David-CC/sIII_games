"""Exercise Android background process recreation on installed S III tour builds."""
import argparse
import re
import time
from pathlib import Path
from verify_tour import ROOT, run, valid_capture
import subprocess

# Visible start buttons on the portrait 720 x 1280 builds.
START = {
    23: [(360, 315), (530, 1042)],
    28: [(162, 277), (180, 820), (176, 968), (180, 1040)],
    30: [(360, 960), (182, 382)],
    31: [(360, 980)],
    32: [(360, 1065)],
    43: [(360, 820)],
}


def exercise(number, out, adb):
    folder, = ROOT.glob(f"{number:02d}-*")
    config = (folder / "app/build.gradle.kts").read_text()
    package = re.search(r'applicationId = "([a-z0-9._]+)"', config)[1]
    app = package + ".tour"
    out.mkdir(parents=True)

    def shell(*args):
        return run(*adb, "shell", *args).strip()

    def launch():
        activity = "com.ksu.phonegames.game42" if number == 43 else package
        info = shell("am", "start", "-W", "-a", "android.intent.action.MAIN",
                     "-c", "android.intent.category.LAUNCHER", "-f", "0x10200000",
                     "-n", f"{app}/{activity}.MainActivity")
        if "Status: ok" not in info:
            raise RuntimeError(info)
        time.sleep(1.6)

    def snapshot(name):
        if app not in shell("dumpsys", "window", "windows", "|", "grep", "mCurrentFocus"):
            raise RuntimeError("Game lost focus")
        for _ in range(3):
            data = subprocess.check_output([*adb, "exec-out", "screencap", "-p"])
            if valid_capture(data):
                (out / (name + ".png")).write_bytes(data)
                return
        raise RuntimeError("Screen capture failed")

    if shell("pm", "clear", app) != "Success":
        raise RuntimeError("Install the isolated build with verify_tour.py first")
    launch()
    for x, y in START[number]:
        shell("input", "tap", str(x), str(y))
        time.sleep(.35)
    snapshot("before")
    old = shell("pidof", app)
    shell("input", "keyevent", "HOME")
    time.sleep(2)
    # Use only the isolated test UID. am kill may skip the most recent activity.
    if not old.isdigit() or shell("pidof", app) != old or app in shell(
            "dumpsys", "window", "windows", "|", "grep", "mCurrentFocus"):
        raise RuntimeError("Expected one background test process")
    shell("run-as", app, "/system/bin/kill", "-9", old)
    time.sleep(.8)
    if not old or shell("pidof", app, "||", "true"):
        raise RuntimeError("Background process still present or never launched")
    launch()
    new = shell("pidof", app)
    if not new or new == old:
        raise RuntimeError("Expected a replacement process")
    snapshot("restored")
    print(folder.name, "process replaced, inspect screenshots", flush=True)
    shell("input", "keyevent", "HOME")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("numbers", nargs="+", type=int, choices=START)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--serial")
    args = parser.parse_args()
    adb = ["adb"] + (["-s", args.serial] if args.serial else [])
    if "720x1280" not in run(*adb, "shell", "wm", "size"):
        parser.error("Requires the 720 x 1280 S III")
    for n in args.numbers:
        exercise(n, args.output / str(n), adb)
