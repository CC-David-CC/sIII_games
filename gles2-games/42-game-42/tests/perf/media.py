#!/usr/bin/env python3
"""Capture Game 42 separately from performance runs and compare matched frozen poses."""
import argparse
import html
import json
import os
import re
import struct
import subprocess
import time
import uuid
import zlib
from pathlib import Path
from urllib.parse import quote

from analyze import parse_frame, parse_game
from capture import Device, BASE, output


def png_size(raw):
    if raw[:8] != b'\x89PNG\r\n\x1a\n':
        raise ValueError('screen capture missing PNG signature')
    p = 8
    size = None
    while p + 12 <= len(raw):
        length, kind = struct.unpack_from('>I4s', raw, p)
        crc = p + length + 8
        if crc + 4 > len(raw) or zlib.crc32(raw[p+4:crc]) != struct.unpack_from('>I', raw, crc)[0]:
            raise ValueError('corrupt PNG chunk')
        if kind == b'IHDR':
            size = struct.unpack_from('>II', raw, p+8)
        elif kind == b'IEND' and size and crc+4 == len(raw):
            return size
        p = crc + 4
    raise ValueError('incomplete PNG')


def atom(data, kind):
    i = 0
    while i+8 <= len(data):
        size, label = struct.unpack_from('>I4s', data, i)
        start = i+8
        if size == 1:
            size = struct.unpack_from('>Q', data, start)[0]
            start += 8
        if size == 0:
            size = len(data) - i
        if i+size < start or i+size > len(data):
            raise ValueError('truncated MP4')
        if label == kind:
            return data[start:i+size]
        i += size
    raise ValueError('missing MP4 atom ' + repr(kind))


def movie_info(path):
    data = memoryview(path.read_bytes())
    if not atom(data, b'mdat'):
        raise ValueError('No encoded frames')
    track = atom(atom(data,b'moov'), b'trak')
    width,height = struct.unpack_from('>II',atom(track,b'tkhd'),-8)
    media = atom(track,b'mdia')
    header = atom(media,b'mdhd')
    scale, duration = (struct.unpack_from('>IQ', header, 20) if header[0]
                       else struct.unpack_from('>II', header, 12))
    table = atom(atom(media,b'minf'),b'stbl')
    count = struct.unpack_from('>I',atom(table,b'stsz'),8)[0]
    if not count or not scale or not duration:
        raise ValueError('Empty video track')
    return dict(width=width >> 16, height=height >> 16, seconds=round(duration / scale,4), samples=count)


def context(d, app):
    focus = d.shell('dumpsys window windows | grep mCurrentFocus || true')
    if app+'/' not in focus:
        raise RuntimeError('Game 42 must be in the foreground')
    pid = int(d.shell('pidof '+app))
    lines = output(*d.adb,'logcat','-v','threadtime','-d','--pid='+str(pid),
                   '-s','G42Perf:I').splitlines()
    for line in reversed(lines):
        _, msg = parse_game(line)
        if msg.startswith('F '):
            return parse_frame(msg.split())._asdict()
    raise RuntimeError('No recent Game 42 telemetry. Let the scene render for one second.')


def record(d, out, duration, size):
    remote = '/data/local/tmp/g42-' + uuid.uuid4().hex + '.mp4'
    try:
        subprocess.run([*d.adb,'shell','screenrecord','--time-limit',str(duration),
                        '--bit-rate','3500000','--size',size,remote],check=True,timeout=duration+20)
        subprocess.run([*d.adb,'pull',remote,str(out)],check=True,timeout=90)
        return movie_info(out)
    finally:
        subprocess.run([*d.adb,'shell','rm','-f',remote],timeout=10)


def compare(out, paths):
    poses = set()
    cards = []
    for path in paths:
        info = json.loads(path.with_suffix('.json').read_text())
        if not info.get('frozen'):
            raise ValueError(str(path) + ' was not frozen across capture')
        pose = info['before']
        poses.add(tuple(pose[k] for k in ('tick','x','y','z','deck','speed')))
        title = html.escape(path.stem)
        src = quote(os.path.relpath(path, out.parent))
        cards.append(f'<figure><img src="{src}" alt="{title}"><figcaption>{title}</figcaption></figure>')
    if len(poses) != 1:
        raise ValueError('Mismatched ticks, deck, position or speed')
    pose = poses.pop()
    out.write_text("""<!doctype html><meta charset="utf-8"><title>Game 42</title>
<style>body{font:16px sans-serif;background:#113347;color:#ffefd0}
main{display:flex;flex-wrap:wrap}figure{margin:4px}img{width:min(340px,46vw)}</style>"""
        + f'<h2>Tick {pose[0]} · Deck {pose[4]} · XYZ {pose[1:4]} cm</h2><main>'
        + ''.join(cards) + '</main>\n')
    print(out)


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('out', type=Path)
    p.add_argument('--serial')
    p.add_argument('--tour', action='store_true')
    p.add_argument('--frozen', action='store_true', help='require a paused, unchanged simulation tick')
    p.add_argument('--video',type=int,choices=range(1,181),metavar='SECONDS')
    p.add_argument('--size',default='720x1280',help='screenrecord dimensions')
    p.add_argument('--compare',type=Path,nargs='+',help='frozen PNGs for a local HTML sheet')
    args = p.parse_args()
    out = args.out
    if out.exists():
        p.error('Choose a new output file')
    out.parent.mkdir(parents=True, exist_ok=True)
    if args.compare:
        return compare(out,args.compare)
    if not re.fullmatch('[0-9]+x[0-9]+',args.size):
        p.error('Expected WIDTHxHEIGHT')
    if out.with_suffix('.json').exists() or out.suffix != ('.mp4' if args.video else '.png'):
        p.error('Choose a fresh .png or .mp4 filename')
    d = Device(args.serial)
    app = BASE + ('.tour' if args.tour else '')
    before = context(d,app)
    if args.video:
        info = record(d,out,args.video,args.size)
    else:
        raw = subprocess.check_output([*d.adb,'exec-out','screencap','-p'],timeout=15)
        width,height = png_size(raw)
        info = dict(width=width,height=height)
    time.sleep(.45) # next batch of 10 frame reports at 30 Hz
    after = context(d,app)
    if not args.video:
        out.write_bytes(raw)
    frozen = (before['mode']==after['mode']=='paused' and before['ns'] < after['ns']
              and before['tick']==after['tick'] and before['serial']<after['serial'])
    info.update(package=app,before=before,after=after,frozen=frozen)
    out.with_suffix('.json').write_text(json.dumps(info,indent=2)+'\n')
    print(out, info)
    if args.frozen and not frozen:
        raise RuntimeError('Captured while moving or unable to verify a frozen tick')


if __name__ == '__main__':
    main()
