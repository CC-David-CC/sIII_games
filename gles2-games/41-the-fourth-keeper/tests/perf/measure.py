#!/usr/bin/env python3
"""Collect an isolated Keeper 41 HWUI layer and the app's marked workload."""
import argparse
from datetime import datetime, timezone
import gzip
import hashlib
import json
from pathlib import Path
import queue
import shlex
import subprocess
import threading
import time

from shared import APP, Device, GAME, LAYER, LOG, TAG
from report import analyze


def metadata(d, args):
    def git(*cmd):
        return subprocess.check_output(['git', *cmd], cwd=GAME, text=True).strip()
    remote = d.shell('pm path ' + APP)
    if not remote.startswith('package:/') or '\n' in remote:
        raise RuntimeError(f'Expected one installed APK for {APP}')
    sha = d.shell('sha256sum ' + shlex.quote(remote[8:])).split()[0]
    if args.apk and hashlib.sha256(args.apk.read_bytes()).hexdigest() != sha:
        raise RuntimeError('Installed APK differs from ' + str(args.apk))
    return dict(package=APP, apk_sha256=sha, revision=git('rev-parse', 'HEAD'),
                dirty=bool(git('status', '--porcelain', '--', 'app', 'settings.gradle.kts')),
                mode=args.mode, warmup=args.warmup, seconds=args.seconds,
                label=args.label, layer=args.layer or LAYER,
                model=d.shell('getprop ro.product.model'), os=d.shell('getprop ro.build.version.release'),
                sdk=d.shell('getprop ro.build.version.sdk'), wm=d.shell('wm size'),
                display=d.shell('dumpsys display | grep DisplayDeviceInfo | head -1'),
                compositor=d.shell("dumpsys SurfaceFlinger | grep 'GLES:' | head -1"),
                initial_battery=d.battery(), utc=datetime.now(timezone.utc).isoformat())


def resolve_layer(device, meta):
    layers = device.shell('dumpsys SurfaceFlinger --list').splitlines()
    candidates = [s.strip() for s in layers if APP in s and 'MainActivity' in s
                  and 'SurfaceView' not in s and 'Starting' not in s]
    meta['candidates'] = candidates
    if LAYER not in candidates and len(candidates) == 1:
        meta['layer'] = candidates[0]


def monitor(device, args, meta):
    def save():
        (args.out / 'meta.json').write_text(json.dumps(meta, indent=2) + '\n')
    save()
    log = [*device.adb, 'logcat', '-v', 'threadtime']
    stale = set(subprocess.check_output([*log, '-d', '-s', TAG + ':I'], text=True).splitlines()[-8:])
    proc = subprocess.Popen([*log, '-T', '1', '-s', TAG + ':I'], stdout=subprocess.PIPE,
                            text=True, errors='replace', bufsize=1)
    lines = queue.Queue()
    def reader():
        for row in proc.stdout:
            lines.put(row.rstrip())
        lines.put(None)
    threading.Thread(target=reader, daemon=True).start()
    origin = time.monotonic()
    deadline = origin + args.wait
    poll_at = progress_at = 0
    driver = None
    try:
        with gzip.open(args.out/'game.log.gz', 'wt') as game, \
             gzip.open(args.out/'rings.jsonl.gz', 'wt') as rings, \
             (args.out/'samples.jsonl').open('w') as samples:
            def sample(name, ns):
                data = device.memory(APP)
                data.update(name=name, ns=ns, battery=device.battery())
                print(json.dumps(data), file=samples, flush=True)

            def poll():
                when = time.monotonic()
                raw = device.shell('dumpsys SurfaceFlinger --latency ' + shlex.quote(meta['layer']))
                print(json.dumps(dict(host_s=round(when-origin, 4), ring=raw)), file=rings)
                rings.flush()

            print('Ready', args.mode, meta['layer'], flush=True)
            if args.run:
                driver = subprocess.Popen(args.run)
            while True:
                now = time.monotonic()
                if now > deadline:
                    raise TimeoutError('Missing START or END marker. Inspect game.log.gz')
                if driver and driver.poll() not in (None, 0):
                    raise RuntimeError('Workload failed with exit code ' + str(driver.returncode))
                if meta.get('pid') and args.mode != 'memory' and now >= poll_at:
                    poll_at = now + 1.1
                    poll()
                try:
                    row = lines.get(timeout=.1)
                except queue.Empty:
                    continue
                if row is None:
                    raise RuntimeError('Logcat disconnected')
                match = LOG.match(row)
                if not match or row in stale:
                    continue
                pid = int(match[1])
                fields = match[2].split()
                if not fields:
                    continue
                name = fields[0]
                if 'pid' not in meta:
                    if name != 'START':
                        continue
                    meta.update(pid=pid, start_ns=int(fields[1]))
                    if args.mode != 'memory' and not args.layer:
                        resolve_layer(device, meta)
                    save()
                    deadline = now + (args.warmup + args.seconds + 60 if args.mode == 'pace' else args.wait)
                    print('Started', pid, meta['layer'], flush=True)
                if pid != meta['pid']:
                    continue
                print(row, file=game)
                if name == 'F' and now >= progress_at:
                    progress_at = now + 30
                    elapsed = (int(fields[1]) - meta['start_ns']) / 1e9 - args.warmup
                    print(f'{elapsed:.1f}/{args.seconds} s', flush=True)
                    game.flush()
                if args.mode == 'memory' and name in ('BEFORE', 'AFTER'):
                    sample(name, int(fields[1]))
                if name == 'END':
                    meta['end_ns'] = int(fields[1])
                    break
            if args.mode != 'memory':
                time.sleep(.25)
                poll()
            meta['final_battery'] = device.battery()
            if driver:
                meta['driver_status'] = driver.wait(timeout=30)
                if driver.returncode:
                    raise RuntimeError('Workload command failed')
            meta['complete'] = True
    finally:
        proc.terminate()
        proc.wait(timeout=5)
        save()


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('out', type=Path)
    p.add_argument('--serial')
    p.add_argument('--apk', type=Path)
    p.add_argument('--layer')
    p.add_argument('--label', default='default')
    p.add_argument('--wait', type=int, default=180)
    p.add_argument('--mode', choices=['pace', 'seek', 'memory'], default='pace')
    p.add_argument('--warmup', type=int, default=120)
    p.add_argument('--seconds', type=int, default=600)
    p.add_argument('--run', nargs=argparse.REMAINDER, help='optional workload after logcat attaches')
    args = p.parse_args()
    if args.wait <= 0 or args.warmup < 0 or args.seconds <= 0:
        p.error('Invalid duration')
    d = Device(args.serial)
    meta = metadata(d, args)
    args.out.mkdir(parents=True, exist_ok=False)
    monitor(d, args, meta)
    analyze(args.out)


if __name__ == '__main__':
    main()
