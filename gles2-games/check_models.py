#!/usr/bin/env python3
"""Compile and run the standalone Java model checks for numbered games."""
import argparse
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import time

ROOT = Path(__file__).resolve().parent
PACKAGE = re.compile(r"^\s*package\s+([\w.]+)\s*;", re.MULTILINE)
MAIN = re.compile(r"\bpublic\s+static\s+void\s+main\s*\(")


def run_game(game, classes, verbose):
    sources = sorted((game / "app/src/main/java").rglob("*.java"))
    tests = sorted((game / "tests").glob("*.java"))
    entries = []
    for test in tests:
        text = test.read_text(encoding="utf-8")
        if MAIN.search(text):
            package = PACKAGE.search(text)
            entries.append((package[1] + "." if package else "") + test.stem)
    if not sources or not entries:
        print("  Missing production Java sources or test entry points", flush=True)
        return False, 0

    classes.mkdir()
    compile_cmd = ["javac", "-encoding", "UTF-8", "-classpath", str(classes),
                   "-d", str(classes), *(str(s.relative_to(game)) for s in sources + tests)]
    if subprocess.run(compile_cmd, cwd=game).returncode:
        return False, 0
    passed = 0
    for entry in entries:
        command = ["java", "-ea", "-cp", str(classes), entry]
        result = subprocess.run(command, cwd=game, stdout=subprocess.PIPE,
                                stderr=subprocess.STDOUT)
        if verbose or result.returncode:
            print(result.stdout.decode("utf-8", errors="replace").rstrip())
        if result.returncode:
            print(f"  Failed {entry} (exit {result.returncode})")
        else:
            passed += 1
    return passed == len(entries), passed


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("games", nargs="*", type=int, help="game numbers, default all")
    parser.add_argument("-v", "--verbose", action="store_true", help="show successful test output")
    args = parser.parse_args()
    games = {}
    for folder in sorted(ROOT.glob("[0-9][0-9]-*")):
        if folder.is_dir():
            number = int(folder.name[:2])
            if number in games:
                parser.error(f"duplicate game number {number}")
            games[number] = folder
    selected = list(dict.fromkeys(args.games)) or list(games)
    if not selected:
        parser.error("no numbered game directories found")
    for number in selected:
        if number not in games:
            parser.error(f"unknown game number {number}")
    for program in ("javac", "java"):
        if not shutil.which(program):
            parser.error(f"add JDK 17 to PATH to provide {program}")

    passed = 0
    failures = []
    with tempfile.TemporaryDirectory(prefix="siii-models-") as temp:
        for number in selected:
            game = games[number]
            print(f"Checking {game.name}", flush=True)
            start = time.monotonic()
            success, count = run_game(game, Path(temp).resolve() / str(number), args.verbose)
            passed += count
            if not success:
                failures.append(game.name)
            print(f"  {'PASS' if success else 'FAIL'}  {time.monotonic() - start:.1f}s", flush=True)
    print(f"{len(selected)-len(failures)}/{len(selected)} games passed, {passed} checks passed")
    if failures:
        print("Failed games " + ", ".join(failures))
    return int(bool(failures))


if __name__ == "__main__":
    sys.exit(main())
