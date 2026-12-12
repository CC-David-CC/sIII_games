#!/usr/bin/env python3
"""Separate, conservative timing bounds for identical redraws of a paused review."""
import argparse
from collections import defaultdict
import csv
import gzip
import json
from pathlib import Path

from report import collect, latency
from shared import LOG, stats, valid


def records(path, pid, issues):
    repeats = defaultdict(list)
    with gzip.open(path/'game.log.gz', 'rt') as fp:
        for line in fp:
            m = LOG.match(line)
            if m and int(m[1])==pid and m[2].startswith('REDRAW '):
                seq,ns,tick = map(int,m[2].split()[1:])
                repeats[seq].append((ns,tick))
    # Preserve each complete triplet. A poll may first see a pending fence.
    # Never attach a ready time from one row to another row's presentation.
    rows = {}
    with gzip.open(path/'rings.jsonl.gz', 'rt') as fp:
        for line in fp:
            for row in json.loads(line)['ring'].splitlines()[1:]:
                fields = row.split()
                if len(fields)!=3 or not all(s.isdigit() for s in fields):
                    continue
                desired,present,ready = map(int,fields)
                if all(map(valid,(desired,present,ready))):
                    pair = desired,ready
                    if rows.setdefault(present,pair)!=pair:
                        issues.add('conflicting timestamps for one presentation')
    return repeats,sorted((d,r,p) for p,(d,r) in rows.items())


def distribution(ns):
    return stats(x/1e6 for x in ns)


def analyze_bound(path):
    meta = json.loads((path/'meta.json').read_text())
    if meta['mode']!='seek':
        raise ValueError('A seek capture is required')
    problems = []
    events = collect(path, meta, problems)
    lo,hi = meta['start_ns'],meta['end_ns']
    _,_,checks = latency(path,lo,hi,'seek',problems)
    issues = set(problems)
    repeats,rows = records(path,meta['pid'],issues)
    seeks = events['SEEK']
    draws = {seq:(ns,tick) for seq,ns,tick in events['DRAW']}
    ids = [q[0] for q in seeks]
    if len(seeks)!=100 or len(set(ids))!=100 or len(events['DRAW'])!=100 or set(ids)!=set(draws):
        issues.add('expected 100 unique paired seeks')
    if set(repeats)!=set(ids):
        issues.add('missing or unexpected redraw ids')
    lower,ready_times,reported,bounds = [],[],[],[]
    late = 0
    with (path/'seek-bounds.csv').open('w',newline='') as stream:
        writer = csv.writer(stream)
        writer.writerow(['id','target','request_ns','draw_ns','repeats','desired_ns','ready_ns',
                         'same_row_present_ns','stop_ns','bound_ms','problem'])
        for i,(seq,request,target) in enumerate(seeks):
            stop = seeks[i+1][1] if i+1<len(seeks) else hi
            draw,shown = draws.get(seq,(0,None))
            proof = [(draw,shown), *repeats[seq]]
            problem = ''
            if not lo<=request<=draw<stop<=hi or shown!=target:
                problem = 'missing or wrong initial draw'
            else:
                lower.append(draw-request)
            if len(proof)!=4 or any(tick!=target or not draw<=ns<stop for ns,tick in proof) or \
                    any(a[0]>=b[0] for a,b in zip(proof,proof[1:])):
                problem = problem or 'three ordered identical redraws required'
            # Attribute buffers by their own desired AND ready timestamps, even
            # when a previous buffer retires during this request's time span.
            eligible = [(p,d,r) for d,r,p in rows if draw<=d<=r<stop and r<=p]
            if eligible:
                present,desired,ready = min(eligible)
                ready_times.append(ready-request)
                reported.append(present-request)
                if present>=stop:
                    late+=1
                    problem = problem or 'same-row fence outside request'
            else:
                present=desired=ready=0
                problem = problem or 'no ordered same-row timestamps'
            if problem:
                issues.add(problem)
            else:
                bounds.append((present-request,seq))
            writer.writerow([seq,target,request,draw,len(proof)-1,desired,ready,present,stop,
                             '' if problem else (present-request)/1e6,problem])
    verified = len(bounds)==100 and not issues
    result = dict(status='unverified', complete_bounds=len(bounds), requests=len(seeks),
                  draw_end_ms=distribution(lower), first_ready_ms=distribution(ready_times),
                  first_same_row_fence_ms=distribution(reported), fence_outside_request=late,
                  bound_ms={}, issues=sorted(issues), checks=checks)
    if verified:
        bounds.sort()
        result.update(bound_ms=distribution(ns for ns,_ in bounds), worst_id=bounds[-1][1],
                      status='bounded under target' if bounds[94][0]<100_000_000 else 'target not demonstrated')
    (path/'seek-bounds.json').write_text(json.dumps(result,indent=2)+'\n')
    print(path, result['status'], 'count',len(bounds),'bound ms',result['bound_ms'],
          'draw ms',result['draw_end_ms'],'ready ms',result['first_ready_ms'])
    for problem in sorted(issues):
        print(' ',problem)
    return result


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('directory',type=Path)
    analyze_bound(parser.parse_args().directory)
