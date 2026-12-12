#!/usr/bin/env python3
"""Recompute Keeper 41 reports from saved logcat and SurfaceFlinger traces."""
import argparse
from bisect import bisect_left
from collections import Counter
import csv
import gzip
import json
from math import ceil
from pathlib import Path

from shared import LOG, NS, load_rings, stats, timing, valid


def collect(path, meta, issues):
    events = {k: [] for k in ('START', 'END', 'F', 'SEEK', 'DRAW', 'BEFORE', 'AFTER')}
    with gzip.open(path / 'game.log.gz', 'rt') as stream:
        for line in stream:
            m = LOG.match(line)
            if m and int(m[1]) == meta['pid']:
                kind, *args = m[2].split()
                if kind in events:
                    try:
                        events[kind].append(tuple(map(int, args)))
                    except ValueError:
                        issues.append('invalid ' + kind + ' telemetry')
    if not meta.get('complete') or len(events['START']) != 1 or len(events['END']) != 1:
        issues.append('incomplete or restarted workload')
    return events


def latency(path, lo, hi, mode, issues):
    # Keep the exact ready fence corresponding to each unique presentation.
    ready = {}
    def polls():
        with gzip.open(path / 'rings.jsonl.gz', 'rt') as stream:
            for line in stream:
                p = json.loads(line)
                if mode == 'seek':
                    for row in p['ring'].splitlines()[1:]:
                        parts = row.split()
                        if len(parts) == 3 and all(s.isdigit() for s in parts):
                            _, actual, fence = map(int, parts)
                            if valid(fence) and valid(actual):
                                ready[actual] = fence
                yield p
    times, check = load_rings(polls(), lo, hi)
    # A paused seek screen deliberately has no frames until each request.
    if mode == 'seek':
        check['warnings'] = [w for w in check['warnings'] if w != 'timestamp coverage missing at window edge']
    check['warnings'] = [w.replace('selected SurfaceView','selected activity layer')
                         for w in check['warnings']]
    issues.extend(check['warnings'])
    return times, ready, check


def display(times, lo, hi, writer=None):
    result = timing(times, lo, hi, writer)
    i, j = bisect_left(times, lo), bisect_left(times, hi)
    samples = times[max(0, i-1):j+1]
    gaps = [b-a for a,b in zip(samples, samples[1:])]
    # Apply thresholds to nanoseconds before rounding the reported milliseconds.
    if gaps:
        ordered = sorted(gaps)
        result['p95_ns'] = ordered[ceil(len(gaps)*.95)-1]
        result['p99_ns'] = ordered[ceil(len(gaps)*.99)-1]
    limits = [20, 35, 40, 51, 67, 100]
    counts = Counter(bisect_left(limits, dt / 1e6) for dt in gaps)
    result['interval_bands_ms'] = {f'({a},{b}]': counts[n] for n,(a,b) in
                                   enumerate(zip([0]+limits, limits+['inf']))}
    if hi-lo >= 10*NS:
        # A sliding count can decrease only immediately after a presentation.
        starts = [lo] + [x+1 for x in times[i:j] if x+1 <= hi-10*NS]
        n, when = min((bisect_left(times, s+10*NS)-bisect_left(times,s), s) for s in starts)
        result.update(exact_worst_10s_fps=n/10, exact_worst_at_s=round((when-lo)/NS, 6))
    return result


def workload(frames, lo, hi, issues, label):
    rows = [r for r in frames if lo <= r[0] < hi]
    if len(rows) < 2:
        issues.append(label + ' missing draw evidence')
        return {}
    room, keepers, ticks = (Counter(r[k] for r in rows) for k in (1, 2, 3))
    if set(keepers) != {4} or len(room) != 1:
        issues.append(label + ' changed rooms or keeper count')
    if rows[0][0]-lo > NS//5 or hi-rows[-1][0] > NS//5:
        issues.append(label + ' telemetry missing near boundary')
    changes = wraps = 0
    anchor = rows[0][0]
    longest = 0
    for a,b in zip(rows, rows[1:]):
        if b[0] <= a[0]:
            issues.append(label + ' nonmonotonic draw clock')
            break
        longest = max(longest, b[0]-anchor)
        if a[3] != b[3]:
            changes += 1
            wraps += b[3] < a[3]
            anchor = b[0]
    if longest >= NS or changes == 0:
        issues.append(label + ' stopped timeline')
    return dict(rooms=room, keepers=keepers, draws=len(rows), tick_changes=changes,
                tick_range=[min(ticks),max(ticks)], loop_restarts=wraps,
                max_tick_hold_ms=round(longest/1e6,4))


def pace(path, meta, events, issues):
    lo = meta['start_ns'] + meta['warmup'] * NS
    sec = meta['seconds']
    hi = lo + sec * NS
    if meta.get('end_ns', 0) < hi:
        issues.append('END marker precedes measurement end')
    times, _, check = latency(path, lo, hi, 'pace', issues)
    with (path/'rolling.csv').open('w', newline='') as stream:
        writer = csv.writer(stream)
        writer.writerow(['start_s', 'presentations_10s', 'fps'])
        rendered = display(times, lo, hi, writer)
    frames = events['F']
    active = workload(frames, lo, hi, issues, 'measured')
    warm = workload(frames, meta['start_ns'], lo, issues, 'warmup') if meta['warmup'] else {}
    if active.get('rooms') and warm.get('rooms') and set(active['rooms']) != set(warm['rooms']):
        issues.append('warmup used different room')
    submitted = timing(sorted(f[0] for f in frames), lo, hi)
    if rendered['count'] > submitted['count'] + 3:
        issues.append('more layer presentations than recorded draws')
    tests = dict(average=rendered['fps'] >= 29.5,
                 worst10=rendered.get('exact_worst_10s_fps', 0) >= 29,
                 p95=rendered.get('p95_ns', NS) <= 35_000_000,
                 p99=rendered.get('p99_ns', NS) <= 51_000_000,
                 hitches=rendered.get('over_ms', {}).get('100') == 0)
    result = dict(display=rendered, draw_callbacks=submitted, checks=check,
                  measured=active, warmup=warm, targets=tests, seconds=sec)
    if sec >= 240:
        result.update(first120=display(times,lo,lo+120*NS), last120=display(times,hi-120*NS,hi))
        result['last_minus_first_fps'] = round(result['last120']['fps']-result['first120']['fps'],5)
    full = (sec == 600 and meta['warmup'] >= 120 and meta['model'] == 'SPH-L710'
            and not meta.get('synthetic') and active.get('loop_restarts',0) > 0
            and set(active.get('rooms', {})) == {12})
    result['status'] = 'unverified' if issues else ('pass' if all(tests.values()) else 'fail')
    result['qualification'] = full and result['status'] == 'pass'
    return result


def seek(path, meta, events, issues):
    lo, hi = meta['start_ns'], meta['end_ns']
    times, ready, check = latency(path, lo, hi, 'seek', issues)
    requests, draws = events['SEEK'], events['DRAW']
    by_id = {seq:(ns,tick) for seq,ns,tick in draws}
    if len(by_id) != len(draws) or len({r[0] for r in requests}) != len(requests):
        issues.append('duplicate seek or draw id')
    if len(requests) != 100 or len(draws) != len(requests):
        issues.append('expected 100 paired seeks')
    elapsed, cpu = [], []
    with (path/'seeks.csv').open('w', newline='') as out:
        writer = csv.writer(out)
        writer.writerow(['id','target_tick','shown_tick','request_ns','draw_ns','ready_ns',
                         'present_ns','latency_ms','problem'])
        for i,(seq,request,target) in enumerate(requests):
            stop = requests[i+1][1] if i+1<len(requests) else hi
            draw,shown = by_id.get(seq,(0,None))
            candidates = times[bisect_left(times, request):bisect_left(times,stop)]
            present = candidates[0] if len(candidates)==1 else 0
            fence = ready.get(present,0)
            problem = ''
            if shown != target:
                problem = 'missing or incorrect tick'
            elif not lo <= request <= draw < stop <= hi:
                problem = 'timestamps out of order'
            elif len(candidates)!=1:
                problem = f'{len(candidates)} presentations in isolated seek'
            elif not draw <= fence <= present:
                problem = 'unproven ready fence'
            if problem:
                issues.append(f'seek {seq}: {problem}')
            else:
                elapsed.append(present-request)
                cpu.append(draw-request)
            writer.writerow([seq,target,shown,request,draw,fence,present,
                             '' if problem else (present-request)/1e6,problem])
    levels = stats(x/1e6 for x in elapsed)
    passed = len(elapsed)==100 and sorted(elapsed)[94] < 100_000_000
    return dict(status='unverified' if issues else ('pass' if passed else 'fail'),
                checks=check, requests=len(requests), verified=len(elapsed),
                request_to_present_ms=levels, request_to_draw_ms=stats(x/1e6 for x in cpu),
                worst_id=requests[elapsed.index(max(elapsed))][0] if elapsed and not issues else None)


def memory(path, events, issues):
    samples = [json.loads(s) for s in (path/'samples.jsonl').read_text().splitlines()]
    data = {s['name']:s for s in samples}
    before, after = data.get('BEFORE',{}),data.get('AFTER',{})
    operations = events['AFTER'][0][1] if events['AFTER'] else 0
    if len(samples)!=2 or 'total_pss_kib' not in before or 'total_pss_kib' not in after:
        issues.append('incomplete memory snapshots')
    if operations != 100 or before.get('ns',0) >= after.get('ns',0):
        issues.append('expected 100 operations between snapshots')
    delta = {k:after[k]-before[k] for k in before if k in after and k.endswith('_kib')}
    return dict(status='unverified' if issues else 'measured', operations=operations,
                before=before, after=after, delta=delta)


def analyze(path):
    meta = json.loads((path/'meta.json').read_text())
    issues = []
    events = collect(path, meta, issues)
    mode = meta['mode']
    if mode == 'pace':
        report = pace(path, meta, events, issues)
    elif mode == 'seek':
        report = seek(path, meta, events, issues)
    else:
        report = memory(path, events, issues)
    report.update(mode=mode, label=meta['label'], issues=issues, synthetic=meta.get('synthetic',False))
    (path/'summary.json').write_text(json.dumps(report, indent=2)+'\n')
    print(path, meta['label'], mode, report['status'])
    if mode=='pace':
        d = report['display']
        print('FPS', d['fps'], 'worst10', d.get('exact_worst_10s_fps'), 'ms', d.get('interval_ms'),
              'hitches', d.get('over_ms',{}).get('100'), 'first120',report.get('first120',{}).get('fps'),
              'last120',report.get('last120',{}).get('fps'))
    elif mode=='seek':
        print('verified',report['verified'], 'present ms', report['request_to_present_ms'])
    else:
        print('KiB delta',report['delta'])
    for issue in issues[:5]:
        print(' ',issue)
    return report


if __name__=='__main__':
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('directories', type=Path, nargs='+')
    for path in p.parse_args().directories:
        analyze(path)
