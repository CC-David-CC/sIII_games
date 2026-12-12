#!/usr/bin/env python3
"""Build, verify and package the regular S III collection after the isolated run."""

import argparse
import concurrent.futures
import csv
import hashlib
import html
import json
import os
import re
import shutil
import subprocess as sp
import time
import zipfile
from pathlib import Path

from qualify import ROOT, digest

CHECKS = ROOT / "checks"
GAMES = sorted(ROOT.glob("[0-9][0-9]-*"))
SDK = Path(os.environ.get("ANDROID_HOME", Path.home() / "Android/Sdk"))
BT = SDK / "build-tools" / os.environ.get("BUILD_TOOLS", "35.0.0")


def run(*args):
    return sp.check_output(args, text=True, cwd=ROOT).strip()


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def require(valid, reason):
    if not valid:
        raise RuntimeError(reason)


def inspect(apk):
    data = run(BT / "aapt", "dump", "badging", apk)
    sig = run(
        BT / "apksigner", "verify", "--min-sdk-version", "25", "--print-certs", apk
    )
    pkg = re.search("^package: name='([^']+)'", data)[1]
    require(pkg.startswith("com.ksu.phonegames.") and ".tour" not in pkg, pkg)
    return {
        "folder": apk.stem,
        "pkg": pkg,
        "label": re.search("application-label:'(.+)'", data)[1],
        "version": re.search("versionName='([^']*)'", data)[1],
        "activity": re.search("launchable-activity: name='([^']+)'", data)[1],
        "cert": re.search("certificate SHA-256 digest: (.*)", sig)[1],
        "sha": sha(apk),
        "bytes": apk.stat().st_size,
    }


def check_result(folder, logs):
    row = json.loads((logs / folder.name[:2] / "result.json").read_text())
    require(
        row["tour"]
        and row["restore"]
        and not row["changed"]
        and row["inputs"] == digest(folder),
        "Repeat isolated tour and restore for " + folder.name,
    )
    return row["inputs"]


def stage(game, out, logs):
    out.mkdir(parents=True, exist_ok=True)
    apks = out / "apks"
    apks.mkdir(exist_ok=True)
    source = check_result(game, logs)
    apk = apks / (game.name + ".apk")
    stamp = apk.with_suffix(".json")
    if (
        apk.exists()
        and stamp.exists()
        and json.loads(stamp.read_text()) == [source, sha(apk)]
    ):
        return
    print("Building", game.name, flush=True)
    with (out / (game.name + ".log")).open("w") as log:
        sp.run(
            ["./gradlew", "--offline", "--max-workers=3", ":app:assembleDebug"],
            cwd=game,
            check=True,
            stdout=log,
            stderr=sp.STDOUT,
        )
    regular = game / "app/build/outputs/apk/debug/app-debug.apk"
    metadata = json.loads((regular.parent / "output-metadata.json").read_text())
    require(
        ".tour" not in metadata["applicationId"] and source == digest(game),
        game.name,
    )
    shutil.copyfile(regular, apk)
    stamp.write_text(json.dumps([source, sha(apk)]))


def build(out, logs):
    apks = out / "apks"
    for game in GAMES:
        stage(game, out, logs)
    with concurrent.futures.ThreadPoolExecutor(3) as pool:
        rows = list(pool.map(inspect, sorted(apks.glob("*.apk"))))
    require(
        len(rows) == len({g["pkg"] for g in rows}) == 43,
        "Check duplicate / missing APK",
    )
    for n, g in enumerate(rows, 1):
        require(g["folder"] == GAMES[n - 1].name, "Wrong game")
        g["title"] = g["label"] + {
            41: " • The Fourth Keeper",
            42: " • Harbor drive",
            43: " • Second Shift",
        }.get(n, "")
        g["inputs"] = check_result(GAMES[n - 1], logs)
    (out / "apps.json").write_text(json.dumps(rows, indent=2) + "\n")


def validate(out, logs):
    rows = json.loads((out / "apps.json").read_text())
    require(len(rows) == 43, "Incomplete build")
    for game, g in zip(GAMES, rows):
        require(
            g["folder"] == game.name
            and g["inputs"] == check_result(game, logs)
            and sha(out / "apks" / (game.name + ".apk")) == g["sha"],
            game.name,
        )
    return rows


def upgrade(out, rows, serial, baseline):
    # Only replace the existing, registered regular packages. Compare every entry
    # against the original signed inventory before writing the first APK.
    def adb(*args):
        return run("adb", "-s", serial, *args)

    def shell(*args):
        return adb("shell", *args)

    def inventory():
        paths = {
            pkg: path
            for path, pkg in re.findall(
                r"package:(/[^=\n]+)=([\w.]+)",
                shell("pm", "list", "packages", "-f", "com.ksu.phonegames"),
            )
        }
        selected = [paths[g["pkg"]] for g in rows]
        require(
            all(re.fullmatch("/[a-zA-Z0-9._/-]+", p) for p in selected),
            "Unexpected installation path",
        )
        hashes = {
            name: total
            for total, name in (
                line.split() for line in shell("sha256sum", *selected).splitlines()
            )
        }
        return {g["pkg"]: hashes[path] for g, path in zip(rows, selected)}

    require(
        shell("getprop", "ro.product.model") == "SPH-L710"
        and shell("getprop", "ro.build.version.release") == "7.1.2",
        "Use the test S III",
    )
    with baseline.open() as f:
        original = {r["Package"]: r for r in csv.DictReader(f)}
    before = inventory()
    for g in rows:
        pkg = g["pkg"]
        require(
            g["cert"] == original[pkg]["Signer SHA-256"]
            and before[pkg] in (g["sha"], original[pkg]["APK SHA-256"]),
            "Unrecognized installed build " + pkg,
        )
    for g in rows:
        if before[g["pkg"]] != g["sha"]:
            print("Updating", g["folder"], flush=True)
            require(
                "Success"
                in adb("install", "-r", out / "apks" / (g["folder"] + ".apk")),
                g["folder"],
            )
    after = inventory()
    report = []
    for g in rows:
        pkg = g["pkg"]
        require(after[pkg] == g["sha"], pkg + " installed hash")
        result = shell(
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
            pkg + "/" + g["activity"],
        )
        time.sleep(1.8)
        focus = shell("dumpsys", "window", "windows", "|", "grep", "mCurrentFocus")
        require(
            "Status: ok" in result
            and pkg + "/" in focus
            and shell("pidof", pkg).isdigit(),
            pkg + " launch",
        )
        shell("input", "keyevent", "HOME")
        report.append({"folder": g["folder"], "sha": after[pkg], "launch": True})
        print("Verified", g["folder"], flush=True)
    (out / "installed.json").write_text(json.dumps(report, indent=2) + "\n")


def gallery(dest, rows):
    parts = [
        """<!doctype html><html lang="en"><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>S III Arcade • Field guide</title>
<style>
*{box-sizing:border-box}body{margin:0 auto;padding:4vw;max-width:1320px;background:#0a1723;color:#f7efda;font:17px/1.5 system-ui,sans-serif}
header{border-top:4px solid #ffab57;padding-top:1.25rem;margin:0 0 2rem}h1{font-size:clamp(36px,6vw,76px);line-height:1;margin:.4em 0;letter-spacing:-.04em}
p{margin:.6rem 0;max-width:56ch;color:#c0d3da}b,summary{color:#8ce7d0}b{font-size:.85rem;letter-spacing:.1em}
main{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,238px),1fr));gap:2.3rem 1.4rem}
article{border-top:1px solid #496675;padding-top:.7rem}h2{font-size:1.15rem;margin:0 0 .75rem;min-height:3.4rem}
img{width:100%;height:auto;display:block;margin-bottom:.75rem;border-radius:.5rem}summary{cursor:pointer}
nav{display:flex;flex-wrap:wrap;gap:1rem}a{color:#ffb773}footer{margin-top:2em}
</style><header id="top"><b>S III ARCADE &nbsp; / &nbsp; 43 GAMES</b>
<h1>Field guide</h1><p>Galaxy S III captures from the test builds. Save the challenge for after your first play. Tap a picture to see the full screen.</p>
<nav><a href="#01">01–10</a><a href="#11">11–20</a><a href="#21">21–30</a><a href="#31">31–40</a><a href="#41">41–43</a></nav></header><main>"""
    ]
    for i, g in enumerate(rows, 1):
        name = html.escape(g["title"])
        prompt = html.escape(g["prompt"])
        src = f"screens/{i:02}.png"
        parts.append(
            f'<article id="{i:02}"><b>{i:02}</b><h2>{name}</h2><a href="{src}"><img loading="lazy" width="720" height="1280" alt="{name} on the S III" src="{src}"></a><details><summary>Try this after playing</summary><p>{prompt}</p></details></article>'
        )
    parts.append('</main><footer><a href="#top">Back to the top</a></footer></html>')
    dest.write_text("\n".join(parts))


def package(out, logs, rows, revision):
    from checks.playbook import workbook

    installed = json.loads((out / "installed.json").read_text())
    prompts = (CHECKS / "challenges.txt").read_text().splitlines()
    name = "SIII-Playtest-" + revision
    dest = out / name
    dest.mkdir()
    (dest / "screens").mkdir()
    (dest / "apks").mkdir()
    (dest / "START-HERE.txt").write_text(
        (CHECKS / "START-HERE.txt").read_text().replace("@REV@", revision)
    )
    models = logs / "models.txt"
    require(
        "43/43 games passed," in models.read_text().splitlines()[-1],
        "Incomplete JVM results",
    )
    shutil.copyfile(models, dest / "Model-checks.txt")
    with (CHECKS / "showcase/phones.csv").open() as f:
        phones = list(csv.DictReader(f))
    shutil.copyfile(CHECKS / "showcase/phones.csv", dest / "Phone-checks.csv")
    require(len(phones) == len(installed) == len(prompts) == 43, "Incomplete evidence")
    with (dest / "Build-manifest.csv").open("w") as f:
        writer = csv.writer(f)
        writer.writerow(
            [
                "Game",
                "Launcher",
                "Package",
                "Version",
                "File",
                "Bytes",
                "APK SHA-256",
                "Signer SHA-256",
                "Verified launch",
                "Input SHA-256",
            ]
        )
        for i, (g, test, phone, prompt) in enumerate(
            zip(rows, installed, phones, prompts), 1
        ):
            require(
                test == {"folder": g["folder"], "sha": g["sha"], "launch": True}
                and int(phone["Game"]) == i
                and phone["Input SHA-256"] == g["inputs"],
                g["folder"],
            )
            fn = g["folder"] + ".apk"
            shutil.copyfile(out / "apks" / fn, dest / "apks" / fn)
            screen = next((logs / f"{i:02}").glob(phone["Capture"]))
            require(
                sha(screen) == phone["Capture SHA-256"],
                "Capture changed for " + g["folder"],
            )
            shutil.copyfile(screen, dest / f"screens/{i:02}.png")
            g.update(
                prompt=prompt,
                status=phone["Status"],
                observation=phone["Restart observation"],
            )
            writer.writerow(
                [
                    i,
                    g["label"],
                    g["pkg"],
                    g["version"],
                    fn,
                    g["bytes"],
                    g["sha"],
                    g["cert"],
                    "yes",
                    g["inputs"],
                ]
            )
    workbook(dest / "Playtest.xlsx", rows, revision, prompts)
    gallery(dest / "Gallery.html", rows)
    files = sorted(p for p in dest.rglob("*") if p.is_file())
    sums = dest / "SHA256SUMS"
    sums.write_text(
        "".join(sha(p) + "  " + str(p.relative_to(dest)) + "\n" for p in files)
    )
    archive = out / (name + ".zip")
    with zipfile.ZipFile(archive, "x", zipfile.ZIP_DEFLATED, compresslevel=3) as z:
        for p in [*files, sums]:
            z.write(p, p.relative_to(out))
    with zipfile.ZipFile(archive) as z:
        require(
            z.testzip() is None
            and len([n for n in z.namelist() if n.endswith(".apk")]) == 43,
            "Bad archive",
        )
    (out / (name + ".zip.sha256")).write_text(sha(archive) + "  " + archive.name + "\n")
    print(archive, sha(archive))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=["build", "upgrade", "pack"])
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--logs", type=Path, required=True)
    parser.add_argument("--baseline", type=Path)
    parser.add_argument("--serial")
    args = parser.parse_args()
    out = args.output.resolve()
    logs = args.logs.resolve()
    require(len(GAMES) == 43, "Expected Games 01 through 43")
    if args.command == "build":
        build(out, logs)
    elif args.command == "upgrade":
        require(
            args.serial and args.baseline,
            "Provide --serial and --baseline Build-manifest.csv",
        )
        upgrade(out, validate(out, logs), args.serial, args.baseline)
    else:
        package(
            out, logs, validate(out, logs), run("git", "rev-parse", "--short=7", "HEAD")
        )
