#!/usr/bin/env python3
"""Summarize measured policy counts. Never infer passes from the display rate."""
import argparse
import csv
import gzip
import json
from pathlib import Path
from analyze import NS, load_log, stats

ROLES = 'walker driver vehicle officer dispatcher passenger'.split()

def report(path, output):
    meta = json.loads((path/'meta.json').read_text())
    lo = meta['start_ns'] + meta['warmup']*NS
    duration = meta['seconds']
    hi = lo + duration*NS
    frames, events, art, invalid = load_log(path, meta['pid'])
    if invalid:
        raise ValueError('Malformed log')
    ages = [[] for _ in ROLES]
    active, people, motors, queues, commits = [], [], [], [], []
    totals = [0]*6
    ids = [0]*88
    output.mkdir(parents=True, exist_ok=True)
    with gzip.open(output/'decisions.csv.gz','wt') as f:
        w = csv.writer(f)
        w.writerow(['elapsed_s','tick']+list(range(88)))
        for ns, event in events:
            if ns < lo or ns >= hi:
                continue
            fields = event.split()
            if fields[0]=='AI':
                tick,n,count,v,oldest,q,ms,stage,shift,player = map(int,fields[1:])
                active.append(n)
                people.append(count-v)
                motors.append(v)
                queues.append(q)
                commits.append(ms)
            if fields[0]=='PASSES':
                row = [0]*88
                for item in fields[2:]:
                    subject,role,n,age = map(int,item.split('/'))
                    totals[role] += n
                    ages[role].append(age)
                    ids[subject] += n
                    row[subject] = n
                w.writerow([round((ns-lo)/NS,3),fields[1]]+row)
    memory = [json.loads(s) for s in (path/'samples.jsonl').read_text().splitlines()]
    pss = [s['total_pss_kib'] for s in memory if 'total_pss_kib' in s]
    result = dict(intervals=len(active), identities_with_passes=sum(bool(n) for n in ids),
                  active_per_interval=stats(active),
                  mean_active=round(sum(active)/len(active),2),
                  passes_per_interval=dict(person=stats(people),motor=stats(motors)),
                  roles={r:dict(passes=totals[i],mean_per_second=round(totals[i]/duration,3),
                                age_ticks=stats(ages[i])) for i,r in enumerate(ROLES)},
                  sampled_queue=stats(queues),sampled_last_commit_ms=stats(commits),
                  total_pss_kib=dict(initial=pss[0],peak=max(pss),last=pss[-1]) if pss else {},
                  notes='About once a second. Age since last decision at sample time, grouped by last role for identities active during that interval. Includes surrounding partial intervals. Last commit may be sampled more than once.')
    (output/'activity.json').write_text(json.dumps(result,indent=2)+'\n')
    print(result['active_per_interval'],result['total_pss_kib'])

if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('directory',type=Path)
    p.add_argument('output',type=Path)
    a=p.parse_args()
    report(a.directory,a.output)
