"""Collect the final workload and attribution runs from tests/profile.sh."""
import csv
import json
from pathlib import Path
import shutil
import subprocess
import sys

source, target = map(Path, sys.argv[1:])
target.mkdir(parents=True, exist_ok=True)
rows = []
for name in ('full', 'finished', 'flat', 'shops', 'sparse', 'simple'):
    src, dst = source / name, target / name
    dst.mkdir(exist_ok=True)
    for file in ('summary.json', 'meta.json'):
        shutil.copyfile(src / file, dst / file)
    subprocess.run([sys.executable, Path(__file__).with_name('decisions.py'), src, dst], check=True)
    run = json.loads((src / 'summary.json').read_text())
    display, sim = run['display'], run['simulation']
    rows.append([name, run['duration_s'], display['fps'], display['min_sliding_1s'],
                 display['worst_window_fps'], *[display['interval_ms'][k] for k in ('p95','p99','max')],
                 sim['sim_us']['p95'], sim['draw_us']['p95'], sim['dropped_ns']])
with (target / 'comparison.csv').open('w', newline='') as f:
    table = csv.writer(f, lineterminator='\n')
    table.writerow(['mode','seconds','fps','min_1s','min_10s_fps','p95_ms','p99_ms',
                    'max_ms','sim_p95_us','draw_p95_us','dropped_ns'])
    table.writerows(rows)
