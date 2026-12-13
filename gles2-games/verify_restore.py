"""Exercise Android background process recreation on installed S III tour builds."""
import argparse
import re
import time
from pathlib import Path
from verify_tour import ROOT, run, valid_capture
import subprocess

# Visible start buttons on the portrait 720 x 1280 builds.
START = {
    1: [(364, 990)], 2: [(360, 740), (154, 694)], 3: [(358, 830)],
    4: [(360, 948)], 5: [(360, 753), (108, 540)], 6: [(360, 854)],
    7: [(120, 345), (360, 891)], 8: [(105, 410), (360, 979), (610, 1024)],
    9: [(100, 285), (360, 892)], 10: [(105, 449), (350, 1055)],
    11: [(79, 445), (360, 897)], 12: [(110, 454), (360, 909)],
    13: [(130, 535), (360, 914)], 14: [(213, 827), (350, 1020)],
    15: [(360, 354)], 16: [(170, 810)], 17: [(112, 500), (360, 932)],
    18: [(360, 364)], 19: [(170, 1066), (360, 410)],
    20: [(350, 360), (360, 1020)], 21: [(350, 1000), (84, 238)],
    22: [(180, 400), (528, 880)],
    23: [(360, 315), (530, 1042)],
    24: [(360, 354)], 25: [(180, 990)], 26: [(360, 1030), (360, 380)],
    27: [(80, 195), (190, 1040)],
    28: [(162, 277), (180, 820), (176, 968), (180, 1040)],
    29: [(126, 970)],
    30: [(360, 960), (182, 382)],
    31: [(360, 980)],
    32: [(360, 1065)],
    33: [(360, 626), (360, 1020)], 34: [(102, 738)],
    35: [(410, 760)], 36: [(108, 668)], 37: [(366, 778)],
    38: [(124, 1182), (360, 444)], 39: [(184, 362)],
    40: [(184, 470), (536, 770)], 41: [(360, 740), (156, 360), (90, 1096)],
    42: [(602, 194)],
    43: [(360, 820)],
    44: [(200, 1024), (220, 528)],
    45: [(180, 472), (540, 848)],
    46: [(360, 455), (650, 1176), (78, 948)],
    47: [(360, 390)],
    48: [(360, 1182)],
    49: [(130, 724), (590, 898), (298, 1060)],
    50: [(340, 714), (134, 494)],
    51: [(310, 618), (420, 234), (190, 1140), (528, 460), (490, 978), (80, 1140)],
}


# On a moving board, pause before taking the first screenshot in a second trial.
PAUSE = {
    3: (624, 72), 4: (642, 85), 13: (625, 70), 14: (640, 70), 20: (626, 66),
    27: (620, 82), 38: (615, 70), 48: (644, 72),
}

# Open the bookmark after capturing the pause screen for visual comparison.
RESUME = {
    44: (360, 480),
    45: (360, 462),
    46: (360, 630),
    47: (360, 610),
    48: (360, 510),
    49: (360, 752),
    50: (360, 449),
    51: (360, 529),
}


def exercise(number, out, adb, pause_after=None):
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
    if pause_after is not None:
        # A separate frozen comparison removes the interval spent encoding
        # a moving screen before Home. Keep the ordinary active run as well.
        if number not in PAUSE:
            raise ValueError("No verified pause target for this game")
        time.sleep(pause_after)
        if app+"/" not in shell("dumpsys window windows | grep mCurrentFocus"):
            raise RuntimeError("Unexpected focus before pause")
        x,y=PAUSE[number]
        shell("input","tap",str(x),str(y))
        time.sleep(.55)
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
    if number in RESUME:
        x, y = RESUME[number]
        shell("input", "tap", str(x), str(y))
        time.sleep(.65)
        snapshot("resumed")
    (out / "process.txt").write_text(f"{app} {old} -> {new}\n")
    shell("input", "keyevent", "BACK")
    time.sleep(.5)
    if app in shell("dumpsys", "window", "windows", "|", "grep", "mCurrentFocus"):
        snapshot("back")
    print(folder.name, "process replaced, inspect screenshots", flush=True)
    shell("input", "keyevent", "HOME")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("numbers", nargs="+", type=int, choices=START)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--serial")
    parser.add_argument("--pause-after",type=float,metavar="SECONDS",
                        help="Extra trial only. Pause play before the first capture.")
    args = parser.parse_args()
    if args.pause_after is not None and (not 0<=args.pause_after<=30 or
                                         any(n not in PAUSE for n in args.numbers)):
        parser.error("Use a verified pause target and a delay from 0 to 30 seconds")
    adb = ["adb"] + (["-s", args.serial] if args.serial else [])
    if "720x1280" not in run(*adb, "shell", "wm", "size"):
        parser.error("Requires the 720 x 1280 S III")
    for n in args.numbers:
        exercise(n, args.output / str(n), adb, args.pause_after)
