#!/usr/bin/env python3
"""Compile the S III runs after comparing the before, restored and Back captures."""

import argparse
import csv
import json
import re
import shutil
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from playtest import GAMES, check_result, require, sha
from verify_restore import RESUME
from verify_tour import valid_capture


def collect_pace(samples, output):
    """Keep opening-scene measurements attached to the reviewed run."""
    if not samples.is_dir():
        return
    output.mkdir(exist_ok=True, parents=True)
    scenes = [
        "Beacon Bay with the first shape fitted",
        "Clover Farm with two animals revealed",
        "First recipe with red selected",
        "First fruit served to the elephant",
        "Honey Hill with the default build",
        "Two notes in an eight-beat loop",
        "Acorn Hollow with one acorn collected",
    ]
    with (output / "display.csv").open("w") as f:
        table = csv.writer(f, lineterminator="\n")
        table.writerow(["Game", "Scene", "Seconds", "Presented FPS", "Lowest sliding second",
                        "p95 ms", "p99 ms", "Max ms", "Warnings"])
        for n, scene in enumerate(scenes, 44):
            source = samples / f"{n}.json"
            data = json.loads(source.read_text())
            require(data["game"] == n and data["app"].endswith(".tour"), str(source))
            display = data["display"]
            ms = display["interval_ms"]
            table.writerow([n, scene, (data["hi"]-data["lo"])/1e9, display["fps"],
                            display["min_sliding_1s"], ms["p95"], ms["p99"], ms["max"],
                            " | ".join(map(str, data["checks"]["warnings"])) or "None"])
            shutil.copyfile(source, output / source.name)


def collect(logs, reviews, output):
    output.mkdir(parents=True, exist_ok=True)
    rows = []
    with reviews.open() as f:
        choices = {
            int(line[:2]): line[3:].strip().split(" ", 2) for line in f if line.strip()
        }
    require(
        len(choices) == len(GAMES),
        "Supply one manual screenshot review for each game",
    )
    for game in GAMES:
        n = int(game.name[:2])
        code = f"{n:02}"
        run = logs / code
        inputs = check_result(game, logs)
        capture, status, note = choices[n]
        require(status in ("Passed", "Review", "Blocked"), code + " status")
        path = (
            ("restore/*/" if capture in ["before", "restored"] else "tour/*/")
            + capture
            + ".png"
        )
        (source,) = run.glob(path)
        require(valid_capture(source.read_bytes()), code + " image")
        observed = (run / f"restore/{n}/process.txt").read_text()
        old, new = re.search(r"\.tour (\d+) -> (\d+)", observed).groups()
        require(old != new, code + " process")
        (tour,) = (run / "tour").iterdir()
        reports = "\n".join(f.read_text() for f in tour.glob("test-*.txt"))
        tests = sum(map(int, re.findall(r"OK \((\d+) tests?\)", reports)))
        require(tests > 0 and "FAILURES" not in reports, code + " instrumentation")
        if n in RESUME:
            evidence = output / ("picture" if n in range(44, 51) else game.name)
            evidence.mkdir(exist_ok=True)
            for name in ["before", "resumed"]:
                frame = run / f"restore/{n}/{name}.png"
                require(valid_capture(frame.read_bytes()), f"{code} {name} image")
                shutil.copyfile(frame, evidence / f"{code}-{name}.png")
            (evidence / f"{code}.txt").write_text(observed + reports.rstrip() + "\n")
        times = sum(map(float, re.findall(r"Time: ([0-9.]+)", reports)))

        def peak(name, tour=tour):
            file = tour / name
            return (
                max(
                    (int(s.split()[-1]) for s in file.read_text().splitlines()),
                    default="",
                )
                if file.exists()
                else ""
            )

        fps = [
            float(x)
            for x in re.findall(r"fps=([\d.]+)", (tour / "telemetry.txt").read_text())
        ]
        shutil.copyfile(source, output / f"{code}.png")
        rows.append(
            [
                code,
                game.name[3:],
                status,
                tests,
                round(times, 2),
                note,
                peak("pss-kib.txt"),
                peak("temperature.txt"),
                len(fps),
                min(fps, default=""),
                path,
                sha(source),
                inputs,
            ]
        )
    with (output / "phones.csv").open("w") as f:
        w = csv.writer(f, lineterminator="\n")
        w.writerow(
            [
                "Game",
                "Project",
                "Status",
                "Android tests",
                "Test time s",
                "Restart observation",
                "Peak sampled PSS KiB",
                "Peak battery tenths C",
                "FPS samples",
                "Lowest logged FPS sample",
                "Capture",
                "Capture SHA-256",
                "Input SHA-256",
            ]
        )
        w.writerows(rows)
    collect_pace(logs / "pace", output / "picture")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("logs", type=Path)
    parser.add_argument("reviews", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    collect(args.logs, args.reviews, args.output)
