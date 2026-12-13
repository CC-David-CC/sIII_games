#!/usr/bin/env python3
"""Capture four matched render modes at four driven poses on the isolated test APK."""
import argparse
import csv
import hashlib
import json
from pathlib import Path
import re
import struct
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[2]))
from verify_tour import valid_capture

PKG = 'com.ksu.phonegames.game42.tour'
SCENES = ('upper', 'lower', 'landing', 'scrape')
VIEWS = ('road', 'wire', 'collision', 'finished')


def verify(path):
    with (path/'survey.csv').open(newline='') as src:
        rows = list(csv.DictReader(src))
    expected = [(s,v) for s in SCENES for v in VIEWS]
    if [(r['scene'],r['view']) for r in rows] != expected:
        raise ValueError('Incomplete scene or view sequence')
    prev = 0
    for i, scene in enumerate(SCENES):
        group = rows[i*4:i*4+4]
        pose = group[0]
        if any(any(r[k] != pose[k] for k in pose if k!='view') for r in group):
            raise ValueError('Changed frozen state at ' + scene)
        tick = int(pose['tick'])
        x,y,z = (float(pose[k]) for k in 'xyz')
        if tick <= prev:
            raise ValueError('Simulation restarted before ' + scene)
        prev = tick
        valid = {
            'upper': abs(z+150)<1 and abs(x)<8 and y>6 and pose['deck']=='1',
            'lower': abs(x)<4 and abs(z+150)<2 and y<1 and pose['deck']=='0',
            'landing': abs(x-148)<3 and abs(z+92)<8 and int(pose['supported'])>0,
            'scrape': int(pose['contacts'])>0
        }
        if not valid[scene]:
            raise ValueError('Wrong pose for ' + scene)
        hashes = set()
        for view in VIEWS:
            png = (path/f'survey-{scene}-{view}.png').read_bytes()
            if not valid_capture(png) or \
               struct.unpack('>II', png[16:24]) != (720,1280):
                raise ValueError(f'Invalid image {scene}/{view}')
            hashes.add(hashlib.sha256(png).digest())
        if len(hashes)!=4:
            raise ValueError('Duplicate images for ' + scene)
        print(scene, 'tick', tick, 'hash', pose['state_hash'], 'four views')


def collect(args):
    path = args.output
    path.mkdir(exist_ok=False,parents=True)
    adb = ['adb'] + (['-s',args.serial] if args.serial else [])
    def command(*words):
        return subprocess.check_output([*adb,*words],timeout=20)
    def caller(*words):
        return command('shell','run-as',PKG,*words)
    remote = command('shell','pm','path',PKG).decode().strip()
    if not remote.startswith('package:/'):
        raise RuntimeError('Install both tour packages before running')
    meta = dict(package=PKG, model=command('shell','getprop','ro.product.model').decode().strip(),
                apk_sha256=command('shell','sha256sum',remote[8:]).decode().split()[0])
    (path/'meta.json').write_text(json.dumps(meta,indent=2)+'\n')
    caller('mkdir','-p','cache')
    busy = {'survey'}.intersection(caller('ls','cache').decode().split())
    if busy:
        raise RuntimeError('Conflicting instrumentation markers ' + str(sorted(busy)))
    caller('touch','cache/survey')
    try:
        driver = [*adb,'shell','am','instrument','-w',PKG+'.test/android.test.InstrumentationTestRunner']
        print('Capturing the first lap. Allow about eight minutes.',flush=True)
        proc = subprocess.run(driver,capture_output=True,text=True,timeout=720)
        log = proc.stdout + proc.stderr
        (path/'instrumentation.txt').write_text(log)
        if proc.returncode or not re.search(r'OK \(\d+ tests?\)', log):
            raise RuntimeError(log)
        files = ['survey.csv'] + [f'survey-{s}-{v}.png' for s in SCENES for v in VIEWS]
        for name in files:
            for _ in range(3):
                raw = command('exec-out', 'run-as', PKG, 'cat', 'cache/'+name)
                if raw and (not name.endswith('.png') or valid_capture(raw)):
                    (path/name).write_bytes(raw)
                    break
            else:
                raise RuntimeError('Incomplete survey transfer ' + name)
    finally:
        caller('rm','-f','cache/survey')


if __name__=='__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('output', type=Path)
    parser.add_argument('--serial')
    parser.add_argument('--verify-only', action='store_true')
    args = parser.parse_args()
    if not args.verify_only:
        collect(args)
    verify(args.output)
