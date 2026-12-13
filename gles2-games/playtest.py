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
        and row.get("persistence", True)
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
        len(rows) == len({g["pkg"] for g in rows}) == len(GAMES),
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
    require(len(rows) == len(GAMES), "Incomplete build")
    for game, g in zip(GAMES, rows):
        require(
            g["folder"] == game.name
            and g["inputs"] == check_result(game, logs)
            and sha(out / "apks" / (game.name + ".apk")) == g["sha"],
            game.name,
        )
    return rows


def upgrade(out, rows, serial, baseline, add_new=False, preserve=False, checkpoints=None):
    # Only replace recognized regular packages. Compare every entry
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
        present = [g["pkg"] for g in rows if g["pkg"] in paths]
        selected = [paths[pkg] for pkg in present]
        require(
            selected and all(re.fullmatch("/[a-zA-Z0-9._/-]+", p) for p in selected),
            "Unexpected installation path",
        )
        hashes = {
            name: total
            for total, name in (
                line.split() for line in shell("sha256sum", *selected).splitlines()
            )
        }
        return {pkg: hashes[path] for pkg, path in zip(present, selected)}

    require(
        shell("getprop", "ro.product.model") == "SPH-L710"
        and shell("getprop", "ro.build.version.release") == "7.1.2",
        "Use the test S III",
    )
    with baseline.open() as f:
        original = {r["Package"]: r for r in csv.DictReader(f)}
    require(
        original and set(original) <= {g["pkg"] for g in rows},
        "Check baseline packages",
    )
    signers = {r["Signer SHA-256"] for r in original.values()}
    before = inventory()
    for g in rows:
        pkg = g["pkg"]
        if pkg not in original:
            require(
                add_new
                and g["cert"] in signers
                and before.get(pkg) in (None, g["sha"]),
                "Unexpected addition or conflicting installation " + pkg,
            )
            continue
        if preserve:
            require(
                before.get(pkg) == g["sha"] == original[pkg]["APK SHA-256"]
                and original[pkg].get("Verified launch") == "yes"
                and original[pkg].get("Input SHA-256") == g["inputs"],
                "Unverified or changed baseline package " + pkg,
            )
        require(
            g["cert"] == original[pkg]["Signer SHA-256"]
            and before.get(pkg) in (g["sha"], original[pkg]["APK SHA-256"]),
            "Unrecognized installed build " + pkg,
        )
    guards = {}
    if checkpoints is not None:
        from checks.save_guard import GameSave
        store = checkpoints.resolve()
        require(not store.is_relative_to(out.resolve()), "Keep saves outside the kit")
        require(not store.exists(), "Use a fresh private directory and check any interrupted upgrade first")
        for g in rows:
            pkg = g["pkg"]
            if pkg in before and before[pkg] != g["sha"]:
                guard = GameSave(serial, pkg, store)
                count = guard.checkpoint(before[pkg], g["sha"])
                guards[pkg] = guard
                print("Checkpointed", g["folder"], count, "files", guard.index_hash, flush=True)
    for g in rows:
        if g["pkg"] not in before:
            print("Adding", g["folder"], flush=True)
            require(
                "Success" in adb("install", out / "apks" / (g["folder"] + ".apk")),
                g["folder"],
            )
        elif before[g["pkg"]] != g["sha"]:
            guard = guards.get(g["pkg"])
            if guard:
                guard.verify()
            print("Updating", g["folder"], flush=True)
            require(
                "Success"
                in adb("install", "-r", out / "apks" / (g["folder"] + ".apk")),
                g["folder"],
            )
            if guard:
                require(inventory()[g["pkg"]] == g["sha"], "Unexpected installed APK")
                restored = guard.verify(restore=True)
                print("Save verified", g["folder"], restored, "files recovered", flush=True)
    after = inventory()
    report = []
    for g in rows:
        pkg = g["pkg"]
        require(after[pkg] == g["sha"], pkg + " installed hash")
        if preserve and pkg in original:
            print("Verified prior installation", g["folder"], flush=True)
            report.append(
                {
                    "folder": g["folder"],
                    "sha": after[pkg],
                    "launch": True,
                    "prior": True,
                }
            )
            continue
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
</style><header id="top"><b>S III ARCADE &nbsp; / &nbsp; 51 GAMES</b>
<h1>Field guide</h1><p>Galaxy S III captures from the test builds. Save the challenge for after your first play. Tap a picture to see the full screen.</p>
<nav><a href="#01">01–10</a><a href="#11">11–20</a><a href="#21">21–30</a><a href="#31">31–40</a><a href="#41">41–51</a></nav></header><main>"""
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


def build_id(commit, rows):
    """Keep local revisions distinguishable even when the Git HEAD hasn't moved."""
    manifest = sorted(
        (g["pkg"], g["inputs"], g["sha"], g["cert"]) for g in rows
    )
    data = json.dumps(manifest, separators=(",", ":")).encode()
    return commit + "-" + hashlib.sha256(data).hexdigest()[:12]


def player_guide(rows, revision, decisions):
    """Only recommend exact builds reviewed for handoff. Keep live clearance separate."""
    if decisions.is_file():
        with decisions.open() as f:
            audits = list(csv.DictReader(f))
        require(len(audits) == len(rows), "Handoff decisions must cover every candidate")
    else:
        audits = []
    approved = []
    for g, audit in zip(rows, audits):
        require(audit["Package"] == g["pkg"] and audit["APK SHA-256"] == g["sha"],
                "Handoff review belongs to a different build")
        require(audit["Handoff"] in {"Passed", "Review", "Blocked"}, "Invalid handoff decision")
        if audit["Handoff"] == "Passed":
            require(g["status"] == "Passed", "Resolve outstanding phone review first")
            approved.append(g["label"])
    schedule = []
    for i in range(0, len(approved), 4):
        schedule.append(f"Day {i//4+1:2}   " + "  /  ".join(approved[i:i+4]))
    if not approved:
        schedule.append("Owner copy only. No games cleared for handoff in this build.")
    elif len(approved) < 49:
        schedule.append("Use any remaining days for return visits.")
    return ((CHECKS / "START-HERE.txt").read_text().replace("@REV@", revision)
            .replace("@SCHEDULE@", "\n".join(schedule)))


def package(out, logs, rows, revision, reviews=None):
    from checks.playbook import workbook

    reviews = reviews or CHECKS / "showcase"
    installed = json.loads((out / "installed.json").read_text())
    prompts = (CHECKS / "challenges.txt").read_text().splitlines()
    name = "SIII-Playtest-" + revision
    dest = out / name
    dest.mkdir()
    (dest / "screens").mkdir()
    (dest / "apks").mkdir()
    # Keep the family guide readable offline, including its individual age suggestions.
    guide = (
        (ROOT / "FAMILY.md").read_text().split("## Picture play and making things")[-1]
    )
    plain = re.sub(r"\[([^\]]+)\]\([^)]+\)", r"\1", guide)
    (dest / "Family-play.txt").write_text("GAMES 44–50    /    PICTURE PLAY" + plain)
    models = logs / "models.txt"
    require(
        f"{len(GAMES)}/{len(GAMES)} games passed,"
        in models.read_text().splitlines()[-1],
        "Incomplete JVM results",
    )
    shutil.copyfile(models, dest / "Model-checks.txt")
    with (reviews / "phones.csv").open() as f:
        phones = list(csv.DictReader(f))
    shutil.copyfile(reviews / "phones.csv", dest / "Phone-checks.csv")
    samples = logs / "pace"
    if samples.is_dir():
        measured = reviews / "picture"
        for n in range(44, 51):
            require(
                sha(samples / f"{n}.json") == sha(measured / f"{n}.json"),
                "Check display sample " + str(n),
            )
        shutil.copyfile(measured / "display.csv", dest / "Opening-scenes.csv")
    require(
        len(phones) == len(installed) == len(prompts) == len(GAMES),
        "Incomplete evidence",
    )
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
                "Launch evidence",
            ]
        )
        for i, (g, test, phone, prompt) in enumerate(
            zip(rows, installed, phones, prompts), 1
        ):
            require(
                test.get("folder") == g["folder"]
                and test.get("sha") == g["sha"]
                and test.get("launch") is True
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
                    "prior test, installed hash rechecked"
                    if test.get("prior")
                    else "current run",
                ]
            )
    (dest / "START-HERE.txt").write_text(
        player_guide(rows, revision, reviews / "handoff.csv")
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
            and len([n for n in z.namelist() if n.endswith(".apk")]) == len(GAMES),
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
    parser.add_argument(
        "--reviews", type=Path,
        help="Directory containing this run's phones.csv and picture/ reports",
    )
    parser.add_argument("--serial")
    parser.add_argument(
        "--save-checkpoints", type=Path,
        help="Fresh private location outside the kit for byte-verified pre-update saves",
    )
    parser.add_argument(
        "--add-new",
        action="store_true",
        help="Allow new game IDs signed by the baseline signer",
    )
    parser.add_argument(
        "--preserve-baseline",
        action="store_true",
        help="Require unchanged verified baseline packages, recheck installed hashes and skip reopening them",
    )
    args = parser.parse_args()
    out = args.output.resolve()
    logs = args.logs.resolve()
    require(
        [int(g.name[:2]) for g in GAMES] == list(range(1, 52)),
        "Expected Games 01 through 51",
    )
    if args.command == "build":
        build(out, logs)
    elif args.command == "upgrade":
        require(
            args.serial and args.baseline,
            "Provide --serial and --baseline Build-manifest.csv",
        )
        upgrade(
            out,
            validate(out, logs),
            args.serial,
            args.baseline,
            args.add_new,
            args.preserve_baseline,
            args.save_checkpoints,
        )
    else:
        rows = validate(out, logs)
        revision = build_id(run("git", "rev-parse", "--short=7", "HEAD"), rows)
        package(out, logs, rows, revision, args.reviews)
