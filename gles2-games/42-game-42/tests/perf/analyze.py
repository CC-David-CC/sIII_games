#!/usr/bin/env python3
"""Inspect saved Android layer rings and game telemetry without a connected device."""
import argparse
import bisect
from collections import Counter, namedtuple
import csv
import gzip
import json
import math
from pathlib import Path
import re

NS = 1_000_000_000
PENDING = (1 << 63) - 1
Frame = namedtuple('Frame', 'ns tick serial sim draw dropped mode traffic x y z speed objects triangles calls deck flags blend', defaults=[-1])
FLAG_NAMES = ('hard_brake', 'queue', 'airborne', 'landing', 'wall', 'vehicle',
              'handbrake', 'reverse', 'steering', 'throttle')
LOG = re.compile(r'^\S+\s+\S+\s+(\d+)\s+\d+\s+I\s+G42Perf\s*:\s+(.*)$')


def parse_game(row):
    m = LOG.match(row)
    return (int(m[1]), m[2]) if m else (None, '')


def parse_frame(fields):
    return Frame(*(int(x) if i != 6 else x.lower() for i, x in enumerate(fields[1:])))


def valid(n):
    return 0 < n < PENDING


def stats(seq):
    a = sorted(seq)
    if not a:
        return {}
    return {k: round(a[math.ceil(len(a) * p) - 1], 4) for k, p in
            [('p50', .50), ('p95', .95), ('p99', .99), ('max', 1)]}


def timing(times, lo, hi, output=None):
    """Half-open counting windows. Include intervals crossing either boundary."""
    idx = lambda t: bisect.bisect_left(times, t)
    i, j = idx(lo), idx(hi)
    if i == j:
        return dict(count=0, fps=0)
    sec = (hi-lo) // NS
    selected = times[max(0, i-1):j+1]
    gaps = [b-a for a, b in zip(selected, selected[1:])]
    windows = []
    for s in range(sec-9):
        n = idx(lo + (s+10)*NS) - idx(lo+s*NS)
        windows.append(n / 10)
        if output:
            output.writerow([s, n, n / 10])
    # Every possible one-second window changes at a timestamp or just after
    # one. Check both ends, including dropouts between nominal sample times.
    floor_1s = None
    if sec >= 1:
        floor_1s = min(idx(lo+NS)-i, j-idx(hi-NS))
        for k in range(i,idx(hi-NS)):
            floor_1s = min(floor_1s,bisect.bisect_right(times,times[k]+NS)-k-1)
    result = dict(min_sliding_1s=floor_1s,
                  intervals_over_1_24s=sum(x*24>NS for x in gaps),count=j-i, fps=round((j-i) * NS / (hi-lo), 5),
                  interval_ms=stats(x / 1e6 for x in gaps),
                  worst_window_fps=min(windows, default=None),
                  worst_window_s=windows.index(min(windows)) if windows else None,
                  windows_under_29=sum(x < 29 for x in windows),
                  over_ms={str(t): sum(x > t*1_000_000 for x in gaps) for t in (40, 51, 100)},
                  first_ms=round((times[i]-lo)/1e6, 4), last_gap_ms=round((hi-times[j-1])/1e6, 4))
    if gaps:
        result['worst_hitch_at_s'] = round((selected[gaps.index(max(gaps))]-lo)/NS, 4)
    return result


def load_rings(polls, lo, hi):
    """Deduplicate repeated polls of a circular buffer, retaining real stalls."""
    seen, pending, warnings = {}, set(), set()
    periods = Counter()
    bad = overlap = repeats = missing_ready = 0
    live_polls = []
    previous = set()
    malformed = 0
    for poll in polls:
        raw = poll['ring'].strip().split('\n', 1)
        if len(raw) < 2 or not raw[0].isdigit():
            continue
        groups = []
        for part in raw[1].split('\n\n'):
            current = []
            for line in part.strip().splitlines():
                try:
                    desired, actual, ready = map(int, line.split())
                except ValueError:
                    malformed += 1
                    continue
                # A stale SurfaceView of the same name can have its own ring.
                if valid(desired) and lo <= desired < hi and not valid(actual):
                    pending.add(desired)
                if valid(actual) and lo - NS <= actual < hi + NS:
                    current.append((desired, actual, ready))
            if current:
                groups.append(current)
        if not groups:
            continue
        if len(groups) > 1:
            warnings.add('multiple live rings for the same name')
        periods[int(raw[0])] += 1
        live_polls.append(poll['host_s'])
        keys = set()
        for rows in groups:
            last = 0
            for desired, actual, ready in rows:
                if actual < last and lo <= actual < hi:
                    bad += 1
                last = actual
                keys.add(actual)
                if actual in seen:
                    if seen[actual][0] != desired:
                        warnings.add('same actual timestamp assigned to different desired buffers')
                    repeats += 1
                if actual not in seen or valid(ready):
                    seen[actual] = (desired, ready)
        if previous and not previous.intersection(keys) and max(previous) < hi and min(keys) > lo:
            warnings.add('ring overlap missing between in-window polls')
        if previous.intersection(keys):
            overlap += 1
        previous = keys
    times = sorted(seen)
    active = [t for t in times if lo <= t < hi]
    pending.difference_update(pair[0] for pair in seen.values())
    if bad or malformed:
        warnings.add('nonmonotonic or malformed ring rows')
    if pending:
        warnings.add('unresolved actual-present fence in window')
    if not active:
        warnings.add('no actual presentation timestamps for selected SurfaceView')
    else:
        if active[0]-lo > 100_000_000 or hi-active[-1] > 100_000_000:
            warnings.add('timestamp coverage missing at window edge')
        if len(periods) != 1 or abs(next(iter(periods))-16_666_667) > 500_000:
            warnings.add('unexpected refresh period')
        if hi-lo >= 5*NS and overlap == 0:
            warnings.add('no overlapping latency rings')
        # Verify nanosecond units and a plausible refresh cadence. Never
        # round individual observed timestamps onto a manufactured VSYNC grid.
        if len(active) > 2:
            intervals = [b-a for a,b in zip(active,active[1:])]
            if stats(intervals)['p50'] < 10_000_000:
                warnings.add('impossible presentation cadence for 60 Hz panel')
    valid_pairs = [t for t in active if valid(seen[t][0]) and valid(seen[t][1])]
    missing_ready = len(active) - len(valid_pairs)
    report = dict(period_ns_poll_counts=dict(periods), overlapping_polls=overlap,
                  max_poll_gap_s=round(max((b-a for a,b in zip(live_polls,live_polls[1:])),default=0),3),
                  repeated_rows=repeats, nonmonotonic=bad, malformed=malformed,
                  unresolved_present=len(pending), missing_ready_or_desired=missing_ready,
                  ready_minus_desired_ms=stats((seen[t][1]-seen[t][0])/1e6 for t in valid_pairs),
                  present_minus_ready_ms=stats((t-seen[t][1])/1e6 for t in valid_pairs),
                  warnings=sorted(warnings))
    return times, report


def load_log(directory, pid):
    frames, events, art, invalid = [], [], [], 0
    with gzip.open(directory / 'game.log.gz', 'rt') as stream:
        for row in stream:
            key, msg = parse_game(row)
            if key != pid:
                continue
            fields = msg.split()
            try:
                if fields[0] == 'F':
                    frames.append(parse_frame(fields))
                elif fields[0] == 'ART':
                    if len(fields)==6 and all(n.isdigit() for n in fields[1:]):
                        art.append(list(map(int, fields[1:])))
                elif fields[0] == 'E':
                    events.append((int(fields[1]), ' '.join(fields[2:])))
            except (ValueError, IndexError, TypeError):
                invalid += 1
    return frames, events, art, invalid


def elapsed_idle(frames):
    """Conservatively flag stopped sequences longer than a maneuvering pause."""
    longest = 0
    anchor = None
    for f in frames:
        if abs(f.speed) > 10:
            anchor = None
        elif anchor is None or math.hypot(anchor.x-f.x, anchor.z-f.z) > 30:
            anchor = f
        else:
            longest = max(longest, f.ns - anchor.ns)
    return round(longest / NS, 4)


def checks(frames, mode, lo, hi):
    if len(frames) < 2:
        return {}, ['insufficient submission telemetry']
    errors = []
    a, z = frames[0], frames[-1]
    modes = dict(Counter(f.mode for f in frames))
    missed = sum(q.serial != p.serial+1 for p,q in zip(frames, frames[1:]))
    same_tick = sum(p.tick == q.tick for p,q in zip(frames, frames[1:]))
    duplicates = sum(p.tick == q.tick and p.blend == q.blend for p,q in zip(frames,frames[1:]))
    regression = sum(q.tick < p.tick or q.ns <= p.ns or q.dropped < p.dropped
                     for p,q in zip(frames, frames[1:]))
    diff = z.tick - a.tick
    elapsed = (z.ns-a.ns)/NS
    drop = z.dropped-a.dropped
    idle = elapsed_idle(frames)
    if set(modes) != {mode}:
        errors.append('non-driving or different view in measurement')
    if missed or regression:
        errors.append('submission sequence missing or clock regressed')
    if drop:
        errors.append('simulation time discarded')
    if abs(diff - elapsed * 60) > 4:
        errors.append('simulation tick count differs from elapsed time by more than four ticks')
    if a.ns-lo > NS//10 or hi-z.ns > NS//10:
        errors.append('telemetry coverage missing at window edge')
    if idle >= 2:
        errors.append('stationary spell of two seconds or longer, check for parked time')
    if duplicates:
        errors.append('same tick and interpolation, check for duplicated frames')
    result = dict(sim_ticks=diff, tick_hz=round(diff/elapsed,5) if elapsed > 0 else None,
                  first_to_last_s=round(elapsed,6), dropped_ns=drop, repeated_tick=same_tick, repeated_pose_clock=duplicates,
                  serial_discontinuities=missed, regressions=regression, modes=modes,
                  longest_stationary_s=idle, peak_objects=max(f.objects for f in frames),
                  active_traffic_min=min(f.traffic for f in frames),
                  active_traffic_max=max(f.traffic for f in frames),
                  sim_us=stats(f.sim for f in frames), draw_us=stats(f.draw for f in frames),
                  cpu_us=stats(f.sim+f.draw for f in frames),
                  triangles=stats(f.triangles for f in frames), calls=stats(f.calls for f in frames))
    return result, errors


def segment(frames, events, start, seconds):
    end = start + seconds * NS
    rows = [f for f in frames if start <= f.ns < end]
    if not rows:
        return {}
    location = lambda f: [f.x / 100, f.y / 100, f.z / 100]
    lengths = [math.hypot(a.x-b.x, a.z-b.z) / 100 for a,b in zip(rows,rows[1:])]
    result = dict(first_xyz=location(rows[0]), last_xyz=location(rows[-1]),
                  distance_m=round(sum(lengths), 2), max_step_m=round(max(lengths,default=0), 2),
                  min_mps=min(f.speed for f in rows) / 100,
                  max_mps=max(f.speed for f in rows) / 100,
                  peak_traffic=max(f.traffic for f in rows), decks=dict(Counter(f.deck for f in rows)),
                  flag_frames={name:sum(bool((1 << i) & f.flags) for f in rows)
                               for i,name in enumerate(FLAG_NAMES)},
                  events=[(round((t-start)/NS, 4), name) for t,name in events if start <= t < end])
    return result


def analyze(directory, offset=0, duration=None, report=None):
    directory = Path(directory)
    report = Path(report or directory)
    report.mkdir(exist_ok=True, parents=True)
    meta = json.loads((directory / 'meta.json').read_text())
    seconds = duration or meta['seconds']-offset
    if seconds < 1 or offset < 0 or offset+seconds > meta['seconds']:
        raise ValueError('Choose a nonempty interval within the captured window')
    lo = meta['start_ns'] + (meta['warmup']+offset)*NS
    hi = lo + seconds*NS
    with gzip.open(directory / 'rings.jsonl.gz', 'rt') as stream:
        times, ring = load_rings((json.loads(line) for line in stream), lo, hi)
    all_frames, events, art, malformed = load_log(directory, meta['pid'])
    frames = [f for f in all_frames if lo <= f.ns < hi]
    active, issues = checks(frames, meta['mode'], lo, hi)
    if malformed or not meta.get('complete'):
        issues.append('invalid or incomplete app log')
    if not meta.get('gl'):
        issues.append('GL metadata missing')
    if meta.get('end_marker_ns',hi)+NS//20 < hi:
        issues.append('workload ended early')
    if meta['warmup']:
        warm = [f for f in all_frames if meta['start_ns'] <= f.ns < lo]
        if not warm or warm[0].ns-meta['start_ns'] > NS//5 or lo-warm[-1].ns > NS//5 or \
           elapsed_idle(warm) >= 2 or any(f.mode != meta['mode'] for f in warm):
            issues.append('warmup driving unverified')
    with (report / 'rolling.csv').open('w', newline='') as stream:
        writer=csv.writer(stream)
        writer.writerow(['start_s', 'presentations_10s', 'fps'])
        display = timing(times, lo, hi, writer)
    submitted = timing(sorted(f.ns for f in all_frames), lo, hi)
    if display['count'] > submitted['count'] + 3:
        issues.append('more presentations than game submissions')
    gaps = display.get('interval_ms',{})
    targets = {'average':display['count'] >= 29.5*seconds,
               'rolling':display.get('worst_window_fps') is not None and display['worst_window_fps']>=29,
               'p95':gaps.get('p95',float('inf')) <= 35, 'p99':gaps.get('p99',float('inf')) <= 51,
               'longest':gaps.get('max',float('inf')) <= 100}
    if seconds < 10 or ring['warnings'] or issues:
        verdict = 'unverified'
    else:
        verdict = 'passed' if all(targets.values()) else 'failed'
    result = dict(offset_s=offset, duration_s=seconds, mode=meta['mode'], quality=meta['quality'],
                  pacing=verdict, display=display, presentation_checks=ring,
                  rate_targets=targets, submission=submitted, simulation=active, issues=issues,
                  coverage='Review segments, events and camera evidence separately before qualification.')
    if seconds >= 600:
        result['first_5_min'] = timing(times, lo, lo+300*NS)
        result['last_5_min'] = timing(times, hi-300*NS, hi)
    result['minutes'] = []
    for start in range(0, seconds, 60):
        length = min(60, seconds-start)
        when = lo + start*NS
        data = segment(frames, events, when, length)
        data.update(start_s=start, seconds=length, display=timing(times, when, when+length*NS))
        result['minutes'].append(data)
    samples = [json.loads(s) for s in (directory/'samples.jsonl').read_text().splitlines()]
    result['samples'] = [s for s in samples if offset <= s['measured_s'] <= offset+seconds+1]
    art = [r for r in art if lo <= r[0] < hi]
    if len(art)>1:
        a,b = art[0],art[-1]
        elapsed = (b[0]-a[0])/NS
        if elapsed > 0:
            result['art'] = dict(sample_seconds=round(elapsed,3), bytes_per_s=round((b[1]-a[1])/elapsed),
                                 gc_count=b[2]-a[2], gc_ms=b[3]-a[3],
                                 heap_start=a[4], heap_end=b[4], heap_peak=max(r[4] for r in art))
    (report/'summary.json').write_text(json.dumps(result, indent=2) + '\n')
    print(f"{meta['mode']} {meta['quality']} {seconds}s  pacing={verdict}  displayed={display['fps']} "
          f"worst10={display.get('worst_window_fps')} ms={gaps}  submitted={submitted['fps']} "
          f"CPU_us={active.get('cpu_us')}")
    for problem in ring['warnings']+issues:
        print('  ' + problem)
    return result


if __name__ == '__main__':
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('directory', type=Path)
    p.add_argument('--offset', type=int, default=0)
    p.add_argument('--seconds', type=int)
    p.add_argument('--report', type=Path)
    args = p.parse_args()
    if (args.offset or args.seconds) and not args.report:
        p.error('Use --report for a sub-window to preserve the full report')
    analyze(args.directory, args.offset, args.seconds, args.report)
