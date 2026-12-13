"""Compare disposable game preferences and their visible cold start after finishing a tour."""
import argparse
import hashlib
import json
import re
import shlex
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from verify_tour import ROOT, valid_capture


def fields(xml):
    prefs = {}
    root = ET.fromstring(xml)
    if root.tag != "map":
        raise ValueError("Expected a preferences map")
    for element in root:
        key = element.attrib["name"]
        if key in prefs:
            raise ValueError("Duplicate preference " + key)
        value = element.get("value", element.text or "")
        if element.tag == "set":
            value = sorted(child.text or "" for child in element)
        if len(str(value)) > 180:
            value = {"bytes":len(str(value).encode()), "sha256":hashlib.sha256(str(value).encode()).hexdigest()}
        prefs[key] = [element.tag, value]
    return prefs


def preferences(shell, package):
    if not re.fullmatch(r"com\.ksu\.phonegames\.[a-z0-9_]+\.tour", package):
        raise ValueError("Only isolated arcade tests")
    listing = shell("run-as", package, "sh", "-c",
                    shlex.quote("if [ -d shared_prefs ]; then ls shared_prefs; fi"))
    data = {}
    for filename in listing.splitlines():
        if re.fullmatch(r"[a-zA-Z0-9._-]+\.xml", filename):
            raw = shell("run-as", package, "cat", "shared_prefs/" + filename)
            data[filename] = fields(raw)
    return data


def run(number, out, serial):
    folder, = ROOT.glob(f"{number:02d}-*")
    gradle = (folder / "app/build.gradle.kts").read_text()
    if 'applicationIdSuffix = ".tour"' not in gradle:
        raise RuntimeError("No tour variant")
    base = re.search(r'applicationId = "(com\.ksu\.phonegames\.[a-z0-9_]+)"', gradle)[1]
    app = base + ".tour"
    activity = "com.ksu.phonegames.game42" if number == 43 else base
    out.mkdir(parents=True, exist_ok=False)

    def adb(*args):
        return subprocess.check_output(["adb", "-s", serial, *args], timeout=40)

    def shell(*args):
        return adb("shell", *args).decode().strip()

    def focus():
        if app + "/" not in shell("dumpsys window windows | grep mCurrentFocus"):
            raise RuntimeError("Unexpected foreground during cold start")

    if shell("getprop", "ro.product.model") != "SPH-L710":
        raise RuntimeError("Wrong device")
    before = preferences(shell, app)
    (out / "before.json").write_text(json.dumps(before, indent=2, sort_keys=True)+"\n")
    shell("am", "force-stop", app)
    launch = shell("am","start","-W","-a","android.intent.action.MAIN","-c",
                   "android.intent.category.LAUNCHER","-n",app+"/"+activity+".MainActivity")
    if "Status: ok" not in launch:
        raise RuntimeError(launch)
    time.sleep(1.5)
    for _ in range(3):
        focus()
        png = adb("exec-out","screencap","-p")
        focus()
        if valid_capture(png):
            (out / "cold.png").write_bytes(png)
            break
    else:
        raise RuntimeError("Incomplete cold start capture")
    shell("input","keyevent","HOME")
    time.sleep(.8)
    after = preferences(shell, app)
    (out / "after.json").write_text(json.dumps(after, indent=2, sort_keys=True)+"\n")
    delta = [f"{name}/{key}" for name in before for key in before[name]
             if after.get(name,{}).get(key) != before[name][key]]
    findings = dict(package=app, launch=launch, keys=sum(len(x) for x in before.values()),
                    changed_or_missing=delta, added=sum(len(x.keys()-before.get(k,{}).keys())
                                                       for k,x in after.items()))
    print(json.dumps(findings, indent=2))
    (out / "summary.json").write_text(json.dumps(findings, indent=2)+"\n")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("game",type=int,choices=range(1,52))
    parser.add_argument("--serial",required=True)
    parser.add_argument("--output",type=Path,required=True)
    args = parser.parse_args()
    run(args.game,args.output,args.serial)
