#!/usr/bin/env python3
"""Run an isolated touch tour on an unlocked S III and retain a small evidence bundle."""
import argparse
import json
from pathlib import Path
import os
import re
import subprocess
import time
import zlib

ROOT = Path(__file__).resolve().parent


def run(*args, capture=True, **kwargs):
    return subprocess.run(args, check=True, stdout=subprocess.PIPE if capture else None,
                          text=True, **kwargs).stdout


def valid_capture(raw):
    if not raw.startswith(b"\x89PNG\r\n\x1a\n"):
        return False
    i = 8
    while i+12 <= len(raw):
        end = i + 8 + int.from_bytes(raw[i:i+4],"big")
        if end+4 > len(raw) or zlib.crc32(raw[i+4:end]) != int.from_bytes(raw[end:end+4],"big"):
            return False
        if raw[i+4:i+8] == b"IEND":
            return end+4 == len(raw)
        i=end+4
    return False


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("game", help="Game folder or two-digit number")
    parser.add_argument("--serial", default=os.getenv("ANDROID_SERIAL"))
    parser.add_argument("--runs", type=int, default=1)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--offline", action="store_true")
    parser.add_argument("--fresh", action="store_true",
                        help="clear only the isolated .tour sandbox before each run")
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
        if json.loads((file.parent/"output-metadata.json").read_text())["applicationId"] != target:
            raise RuntimeError("Unexpected application ID")
        run(*adb,"install","-r",str(file),capture=False)

    for n in range(args.runs):
        out = args.output/f"{folder.name}-{n+1}"
        out.mkdir(parents=True,exist_ok=False)
        if args.fresh:
            if not app.endswith(".tour") or run(*adb,"shell","pm","clear",app).strip() != "Success":
                raise RuntimeError("Could not reset isolated tour app")
        run(*adb, "shell", "run-as", app, "mkdir", "-p", "cache")
        # Remove previous test images so evidence belongs to this run.
        for name in run(*adb,"shell","run-as",app,"ls","cache").split():
            if re.fullmatch(r"[a-zA-Z0-9_-]+\.png",name):
                run(*adb,"shell","run-as",app,"rm","cache/"+name)
        tests = [None]
        if package.endswith("clockwork_workshop"):
            # Resets only the dedicated instrumentation sandbox.
            run(*adb,"shell","pm","clear",app)
            tests = ["WorkshopTour#test"+suffix for suffix in ("Purchase","Orders","Production")]
        failed = False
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
                        if ids.strip():
                            mem = run(*adb,"shell","dumpsys","meminfo",app)
                            match = re.search(r"TOTAL:\s+(\d+)",mem)
                            if match:
                                with (out/"pss-kib.txt").open("a") as data:
                                    print(int(time.time()),match[1],file=data)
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
                failed = True
                break
        for name in run(*adb,"shell","run-as",app,"ls","cache").split():
            if not re.fullmatch(r"[a-zA-Z0-9_-]+\.png",name):
                continue
            for attempt in range(3):
                raw = subprocess.check_output([*adb,"exec-out","run-as",app,"cat","cache/"+name])
                if valid_capture(raw):
                    (out/name).write_bytes(raw)
                    break
            else:
                raise RuntimeError("Invalid screen capture "+name)
        if failed:
            raise RuntimeError("Touch tour did not pass")


if __name__=="__main__":
    main()
