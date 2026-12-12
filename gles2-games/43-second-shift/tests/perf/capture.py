#!/usr/bin/env python3
"""Collect layer-specific SurfaceFlinger rings, CPU reports and Android samples."""
import argparse
import gzip
import hashlib
import json
from pathlib import Path
import queue
import re
import shlex
import subprocess
import sys
import threading
import time
from datetime import datetime, timezone

from analyze import analyze, parse_game

GAME = Path(__file__).resolve().parents[2]
BASE = 'com.ksu.phonegames.secondshift'
NS = 1_000_000_000


def output(*args):
    return subprocess.check_output(args, cwd=GAME, text=True, timeout=12).strip()


class Device:
    def __init__(self, serial):
        self.adb = ['adb'] + (['-s', serial] if serial else [])

    def shell(self, command):
        return output(*self.adb, 'shell', command)

    def battery(self):
        d = {}
        for line in self.shell('dumpsys battery').splitlines():
            key, sep, value = line.strip().partition(': ')
            if sep and key in ('AC powered', 'USB powered', 'Wireless powered',
                               'temperature', 'status', 'health', 'level', 'scale'):
                d[key] = int(value) if value.lstrip('-').isdigit() else value
        return d

    def memory(self, package):
        raw = self.shell('dumpsys meminfo ' + package)
        d = {}
        for prefix, key in [('TOTAL', 'total'), ('Native Heap', 'native'),
                            ('Dalvik Heap', 'dalvik'), ('EGL mtrack', 'egl'),
                            ('GL mtrack', 'gl'), ('Gfx dev', 'graphics')]:
            m = re.search(r'^\s*' + prefix + r'\s+(\d[\d \t]*)$', raw, re.MULTILINE)
            if m:
                row = list(map(int, m[1].split()))
                d[key + '_pss_kib'] = row[0]
                if len(row) == 7:
                    d[key + '_heap_alloc_kib'] = row[-2]
        return d


def metadata(d, args):
    app = BASE + ('.tour' if args.tour else '')
    remote = d.shell('pm path ' + app)
    if not remote.startswith('package:/') or '\n' in remote:
        raise RuntimeError('Expected one installed APK for ' + app)
    sha = d.shell('sha256sum ' + shlex.quote(remote[8:])).split()[0]
    if args.apk:
        local = hashlib.sha256(args.apk.read_bytes()).hexdigest()
        if sha != local:
            raise RuntimeError(f'Installed APK SHA-256 {sha} differs from {args.apk} ({local})')
    else:
        local = None
    info = d.shell('dumpsys display | grep DisplayDeviceInfo | head -1')
    sizes = d.shell('wm size')
    gl = d.shell("dumpsys SurfaceFlinger | grep 'GLES:' | head -1")
    return dict(package=app, layer=f'SurfaceView - {app}/com.ksu.phonegames.game42.MainActivity',
                apk_sha256=sha, local_apk_sha256=local,
                revision=output('git', 'rev-parse', 'HEAD'),
                dirty=bool(output('git', 'status', '--porcelain', '--', 'app', 'settings.gradle.kts')),
                model=d.shell('getprop ro.product.model'), os=d.shell('getprop ro.build.version.release'),
                sdk=d.shell('getprop ro.build.version.sdk'), display=info, wm=sizes, compositor=gl,
                mode=args.mode.lower(), quality=args.quality, seconds=args.seconds, warmup=args.warmup,
                marked=args.marked, initial_battery=d.battery(),
                utc=datetime.now(timezone.utc).isoformat())


def monitor(device, meta, args):
    directory = args.out
    def save():
        (directory / 'meta.json').write_text(json.dumps(meta, indent=2) + '\n')
    save()
    log = [*device.adb, 'logcat', '-v', 'threadtime']
    before = output(*log, '-d', '-s', 'G43Perf:I')
    # A renderer already running may have announced its GL surface before ADB attached.
    gl = {}
    stale = set(before.splitlines()[-25:])
    for row in before.splitlines():
        pid, msg = parse_game(row)
        if msg.startswith('GL '):
            gl[pid] = msg

    lines = queue.Queue()
    proc = subprocess.Popen([*log, '-T', '1', '-s', 'G43Perf:I'], stdout=subprocess.PIPE,
                            text=True, errors='replace', bufsize=1)
    def reader():
        for line in proc.stdout:
            lines.put(line.rstrip())
        lines.put(None)
    threading.Thread(target=reader, daemon=True).start()
    driver = None
    origin = time.monotonic()
    last = next_poll = origin
    sample_index = -1
    latest = start = 0
    deadline = origin + args.wait
    last_report = 0
    try:
        with gzip.open(directory / 'game.log.gz', 'wt') as stream, \
             gzip.open(directory / 'rings.jsonl.gz', 'wt') as rings, \
             (directory / 'samples.jsonl').open('w') as samples:
            print('Ready:', meta['layer'], 'mode', args.mode, flush=True)
            if args.run:
                driver = subprocess.Popen(args.run)
                meta['driver_pid'] = driver.pid
            while True:
                now = time.monotonic()
                if now > deadline:
                    raise TimeoutError('No qualifying start or workload exceeded duration. Check game.log.gz')
                if driver and driver.poll() not in (None, 0):
                    raise RuntimeError(f'Workload command failed with {driver.returncode}')
                if now >= next_poll:
                    next_poll = now + 1.4
                    raw = device.shell('dumpsys SurfaceFlinger --latency ' + shlex.quote(meta['layer']))
                    rings.write(json.dumps(dict(host_s=round(now - origin, 4), ns=latest, ring=raw)) + '\n')
                try:
                    row = lines.get(timeout=.1)
                except queue.Empty:
                    if latest and now - last > 8:
                        raise TimeoutError('No new G43Perf frames in eight seconds')
                    continue
                if row is None:
                    raise RuntimeError('ADB logcat disconnected')
                pid, msg = parse_game(row)
                if not msg or row in stale:
                    continue
                stream.write(row + '\n')
                fields = msg.split()
                if fields[0] == 'GL':
                    gl[pid] = msg
                if not start:
                    accept = fields[0] == 'START' if args.marked else (
                        fields[0] == 'F' and len(fields) >= 18 and fields[7].lower() == meta['mode'])
                    if not accept:
                        continue
                    start = int(fields[1])
                    end = start + (args.warmup + args.seconds) * NS
                    meta.update(pid=pid, start_ns=start, gl=gl.get(pid))
                    deadline = now + args.warmup + args.seconds + 30
                    save()
                    print('Started', pid, 'at', start, flush=True)
                if pid != meta['pid']:
                    continue
                if fields[0] == 'GL' and not meta.get('gl'):
                    meta['gl'] = msg
                if fields[0] == 'END':
                    meta['end_marker_ns'] = int(fields[1])
                    break
                if fields[0] != 'F':
                    continue
                latest = int(fields[1])
                last = now
                # Take the last poll *after* the target. No trimming hitches.
                if latest >= end + NS // 2:
                    break
                elapsed = (latest - start) / NS
                measured = elapsed - args.warmup
                if sample_index == -1 or measured >= sample_index * 60:
                    mem = device.memory(meta['package'])
                    mem.update(battery=device.battery(), measured_s=round(measured, 3), ns=latest)
                    print(json.dumps(mem), file=samples, flush=True)
                    sample_index = 0 if measured < 0 else int(measured // 60) + 1
                if elapsed >= last_report + 30:
                    print(f'{measured:.1f}/{args.seconds}s measured, tick {fields[2]}', flush=True)
                    last_report = int(elapsed // 30) * 30
            time.sleep(.35)
            raw = device.shell('dumpsys SurfaceFlinger --latency ' + shlex.quote(meta['layer']))
            rings.write(json.dumps(dict(host_s=round(time.monotonic()-origin, 4),
                                        ns=latest, ring=raw)) + '\n')
            mem = device.memory(meta['package'])
            mem.update(battery=device.battery(), measured_s=round((latest-start)/NS - args.warmup,3),
                       ns=latest, final=True)
            print(json.dumps(mem), file=samples)
            meta['complete'] = True
    finally:
        proc.terminate()
        proc.wait(timeout=5)
        if driver:
            meta['driver_status'] = driver.poll()
        save()


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('out', type=Path)
    p.add_argument('--serial')
    p.add_argument('--tour', action='store_true')
    p.add_argument('--mode', default='finished', help='exact Perf mode token (case insensitive)')
    p.add_argument('--quality', default='default', help='record build or quality profile name')
    p.add_argument('--marked', action='store_true', help='wait for next perf.start()')
    p.add_argument('--warmup', type=int, default=0)
    p.add_argument('--seconds', type=int, default=60)
    p.add_argument('--wait', type=int, default=180, help='maximum wait to start collecting')
    p.add_argument('--apk', type=Path, help='verify installed package matches this local file')
    p.add_argument('--run', nargs=argparse.REMAINDER, help='start this workload command after attaching')
    args = p.parse_args()
    if args.warmup < 0 or args.seconds < 1 or args.wait < 1:
        p.error('Expected positive seconds and wait, nonnegative warmup')
    device = Device(args.serial)
    meta = metadata(device, args)
    args.out.mkdir(parents=True, exist_ok=False)
    monitor(device, meta, args)
    analyze(args.out)


if __name__ == '__main__':
    main()
