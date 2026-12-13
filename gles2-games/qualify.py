#!/usr/bin/env python3
"""Serialize S III tests. Never clear a regular package. Keep evidence for every attempt."""

import argparse
import hashlib
import json
import subprocess as sp
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent


def digest(folder):
    inputs = [folder / "app/src", ROOT / "core/src"]
    h = hashlib.sha256()
    for path in [
        folder / "app/build.gradle.kts",
        *sorted(p for base in inputs for p in base.rglob("*") if p.is_file()),
    ]:
        h.update(str(path.relative_to(ROOT)).encode())
        h.update(path.read_bytes())
    return h.hexdigest()


def exercise(n, dest, serial, offline=True, persistence=False):
    (folder,) = ROOT.glob(f"{n:02d}-*")
    dest.mkdir(parents=True, exist_ok=False)
    result = {"game": n, "inputs": digest(folder), "started": int(time.time())}
    for test, args in [
        (
            "tour",
            ["verify_tour.py", f"{n:02d}", "--fresh"]
            + (["--offline"] if offline else []),
        ),
        *([("persistence", ["checks/persist.py", str(n)])] if persistence else []),
        ("restore", ["verify_restore.py", str(n)]),
    ]:
        with (dest / (test + ".log")).open("w") as log:
            args.extend(["--output", str(dest / test), "--serial", serial])
            code = sp.call(
                [sys.executable, "-u", *args], cwd=ROOT, stdout=log, stderr=sp.STDOUT
            )
        result[test] = code == 0
        print(folder.name, test, "OK" if not code else "FAILED", flush=True)
    result["finished"] = int(time.time())
    result["changed"] = result["inputs"] != digest(folder)
    (dest / "result.json").write_text(json.dumps(result, indent=2) + "\n")
    return result["tour"] and result["restore"] and result.get("persistence", True) and not result["changed"]


if __name__ == "__main__":
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument(
        "games",
        nargs="+",
        type=int,
        choices=[int(p.name[:2]) for p in sorted(ROOT.glob("[0-9][0-9]-*"))],
    )
    p.add_argument("--output", type=Path, required=True)
    p.add_argument("--serial", required=True)
    p.add_argument("--persistence", action="store_true",
                   help="Compare post-tour preferences and capture a cold launch before reset")
    args = p.parse_args()
    ok = True
    for n in args.games:
        ok = exercise(n, args.output.resolve() / f"{n:02d}", args.serial, persistence=args.persistence) and ok
    sys.exit(0 if ok else 1)
