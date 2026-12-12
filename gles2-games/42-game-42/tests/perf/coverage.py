#!/usr/bin/env python3
"""Check actual driving coverage independently of pacing. Requires the full run."""
from pathlib import Path
import csv
import json
import math
import sys
from analyze import load_log, NS

def survey(folder):
    meta = json.loads((folder/'meta.json').read_text())
    if meta['seconds'] != 900 or meta['warmup'] != 120 or meta['mode'] != 'finished':
        raise ValueError('Use the complete 120 + 900 s Finished workload')
    frames, _, _, malformed = load_log(folder, meta['pid'])
    if malformed:
        raise ValueError('Malformed frame records')
    lo = meta['start_ns'] + 120 * NS
    with (Path(__file__).resolve().parents[2]/'evidence/workload-host.csv').open() as fp:
        reference = list(csv.DictReader(fp))
    results = []
    for minute, expected in enumerate(reference):
        start = lo + minute * 60 * NS
        rows = [r for r in frames if start <= r.ns < start+60*NS]
        def near(x,z,r=6):
            return [a for a in rows if (a.x/100-x)**2+(a.z/100-z)**2 <= r*r]
        def flag(mask):
            return sum(bool(a.flags & mask) for a in rows)
        def diff(a,key):
            return math.hypot(a.x/100-float(expected[key+'X']),a.z/100-float(expected[key+'Z']))
        if not rows:
            raise ValueError('Missing telemetry for minute '+str(minute+1))
        start_error, end_error = diff(rows[0],'start'),diff(rows[-1],'end')
        checks = {'traffic':all(a.traffic == 8 for a in rows),
                  'active':all(a.mode=='finished' for a in rows),
                  'boundary':max(start_error,end_error)<6}
        phase = minute%5
        if phase == 0:
            checks.update(speed=max(a.speed for a in rows)>3000, brake=flag(1)>0,
                          stop=any(abs(a.speed)<50 for a in near(181,105,10)))
        elif phase == 1:
            checks.update(queue=flag(2)>0, junction=bool(near(5,-53,12)), steering=flag(256)>0)
        elif phase == 2:
            checks.update(upper=any(a.deck==1 and a.y>600 for a in near(0,-150,9)),
                          crest=any(a.y>=1190 for a in rows),
                          bend=bool(near(-112,-222,12)),
                          jump=any(a.flags & 4 for a in near(148,-105,14)), landing=flag(8)>0)
        elif phase == 3:
            checks.update(lower=any(a.deck==0 and a.y<100 for a in near(0,-150,9)),
                          tunnel=bool(near(-65,-150,12)), alley=bool(near(42,-23,10)),
                          reverse=any(a.speed<-100 and a.flags & 128 for a in rows))
        else:
            checks.update(car_contact=flag(32)>0,wall_contact=flag(16)>0,
                          handbrake=flag(64)>0, return_to_start=bool(near(-150,105,10)))
        results.append(dict(lap=minute//5+1,phase=phase+1,checks=checks,
                            first_tick=rows[0].tick,last_tick=rows[-1].tick,
                            from_error_m=round(start_error,3),to_error_m=round(end_error,3)))
    assert len(results)==15
    passed = all(all(a['checks'].values()) for a in results)
    print(json.dumps(dict(passed=passed,results=results),indent=2))
    return 0 if passed else 1

if __name__ == '__main__':
    sys.exit(survey(Path(sys.argv[1])))
