#!/usr/bin/env python3
"""Run an isolated touch tour on an unlocked S III and retain a small evidence bundle."""
import argparse
from pathlib import Path
import os
import re
import subprocess
import time

ROOT = Path(__file__).resolve().parent


def run(*args, capture=True, **kwargs):
    return subprocess.run(args, check=True, stdout=subprocess.PIPE if capture else None,
                          text=True, **kwargs).stdout


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("game", help="Game folder or two-digit number")
    parser.add_argument("--serial", default=os.getenv("ANDROID_SERIAL"))
    parser.add_argument("--runs", type=int, default=1)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--offline", action="store_true")
    args = parser.parse_args()
    if not re.fullmatch(r"[0-9]{2}(-[a-z0-9-]+)?", args.game) or args.runs < 1:
        parser.error("Expected a game number or folder and a positive repeat count")
    folder, = ROOT.glob(args.game + ("-*" if len(args.game)==2 else ""))
    config = (folder/"app/build.gradle.kts").read_text()
    if 'applicationIdSuffix = ".tour"' not in config:
        parser.error("This game has no isolated tour build")
    package = re.search(r'applicationId = "([a-z0-9._]+)"', config)[1]
    app = package + ".tour"
    runner = app+".test/android.test.InstrumentationTestRunner"
    adb = ["adb"] + (["-s",args.serial] if args.serial else [])
    if "720x1280" not in run(*adb,"shell","wm","size"):
        parser.error("Expected a 720 x 1280 device")
    gradle = ["./gradlew","--max-workers=4","-PtourTest",":app:assembleDebug",":app:assembleDebugAndroidTest"]
    if args.offline:
        gradle.append("--offline")
    run(*gradle,cwd=folder,capture=False)
    apk = folder/"app/build/outputs/apk"
    files = [apk/"debug/app-debug.apk",apk/"androidTest/debug/app-debug-androidTest.apk"]
    for file, target in zip(files,[app,app+".test"]):
        # Never replace a regular game with a test build.
        if target not in (file.parent/"output-metadata.json").read_text():
            raise RuntimeError("Unexpected application ID")
        run(*adb,"install","-r",str(file),capture=False)

    for n in range(args.runs):
        out = args.output/f"{folder.name}-{n+1}"
        out.mkdir(parents=True,exist_ok=False)
        tests = [None]
        if package.endswith("clockwork_workshop"):
            # Resets only the dedicated instrumentation sandbox.
            run(*adb,"shell","pm","clear",app)
            tests = ["WorkshopTour#test"+suffix for suffix in ("Purchase","Orders","Production")]
        for i,test in enumerate(tests):
            command = [*adb,"shell","am","instrument","-w"]
            if test:
                command.extend(["-e","class",package+"."+test])
            with (out/f"test-{i}.txt").open("w") as log:
                process = subprocess.Popen(command+[runner],stdout=log,stderr=subprocess.STDOUT)
                seen = set()
                while process.poll() is None:
                    try:
                        process.wait(timeout=2 if not seen else 20)
                    except subprocess.TimeoutExpired:
                        ids = subprocess.run([*adb,"shell","pidof",app],stdout=subprocess.PIPE,text=True).stdout
                        seen.update(pid for pid in ids.split() if pid.isdigit())
                        temp = run(*adb,"shell","dumpsys","battery")
                        with (out/"temperature.txt").open("a") as data:
                            for line in temp.splitlines():
                                if "temperature:" in line:
                                    print(int(time.time()),line.strip(),file=data)
            with (out/"telemetry.txt").open("a") as data:
                for line in run(*adb,"logcat","-d","-v","threadtime").splitlines():
                    parts=line.split(maxsplit=5)
                    if len(parts)==6 and parts[2] in seen and parts[4]=="I":
                        if re.match(r"[a-zA-Z0-9_]+\s*:\s*(?:fps=|flight=|rival=|course=|stage=|route=|shift=|samples=|drags=|round=)",parts[5]):
                            print(parts[5],file=data)
            report = (out/f"test-{i}.txt").read_text()
            print(report,flush=True)
            if process.returncode or not re.search(r"OK \(\d+ tests?\)",report):
                raise RuntimeError("Touch tour did not pass")
        for name in run(*adb,"shell","run-as",app,"ls","cache").split():
            if not re.fullmatch(r"[a-zA-Z0-9_-]+\.png",name):
                continue
            raw = subprocess.check_output([*adb,"exec-out","run-as",app,"cat","cache/"+name])
            if raw.startswith(b"\x89PNG") and raw.endswith(b"IEND\xaeB\x60\x82"):
                (out/name).write_bytes(raw)


if __name__=="__main__":
    main()
