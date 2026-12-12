"""Host-only synthetic cases for attribution and missing-data detection."""
from bisect import bisect_right
import gzip
import json
from pathlib import Path
import tempfile
import unittest
from report import analyze, display
from bounds import analyze_bound
from shared import NS

ORIGIN=500*NS


class Traces(unittest.TestCase):
    def setUp(self):
        folder=tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.path=Path(folder.name)

    def trace(self,mode,duration,messages,buffers,warmup=0,skip=()):
        start=ORIGIN
        end=start+(warmup+duration)*NS+NS//2
        meta=dict(start_ns=start,end_ns=end,pid=55,mode=mode,seconds=duration,model='SPH-L710',
                  warmup=warmup,complete=True,label='synthetic',synthetic=True)
        (self.path/'meta.json').write_text(json.dumps(meta))
        with gzip.open(self.path/'game.log.gz','wt') as log:
            for message in [f'START {start}', *messages, f'END {end}']:
                print('01-01 00:00:00.000 55 55 I K41Perf :',message,file=log)
        with gzip.open(self.path/'rings.jsonl.gz','wt') as stream:
            for s in range(1,duration+warmup+2):
                if s in skip:
                    continue
                end=bisect_right(buffers,start+s*NS)
                rows=[f'{t-12000000}\t{t}\t{t-3000000}' for t in buffers[max(0,end-127):end]]
                raw='16666667\n'+'\n'.join(rows)
                print(json.dumps(dict(host_s=s,ring=raw)),file=stream)
        return analyze(self.path)

    def pace(self,seconds,warmup=0,skip=()):
        frames=[ORIGIN+10_000_000+i*NS//30 for i in range((seconds+warmup)*30+6)]
        messages=[f'F {t-5000000} 12 4 {i%900}' for i,t in enumerate(frames)]
        return self.trace('pace',seconds,messages,frames,warmup,skip)

    def test_full(self):
        d=self.pace(600,120)
        self.assertEqual(d['status'],'pass')
        self.assertFalse(d['qualification'])
        self.assertEqual(d['display']['count'],18000)
        self.assertEqual(d['display']['exact_worst_10s_fps'],30)
        self.assertEqual(d['last_minus_first_fps'],0)

    def test_short(self):
        d=self.pace(15)
        self.assertEqual(d['status'],'pass')
        self.assertFalse(d['qualification'])

    def test_overrun(self):
        d=self.pace(15,skip=range(5,10))
        self.assertEqual(d['status'],'unverified')
        self.assertIn('ring overlap missing between in-window polls',d['issues'])

    def test_hitch(self):
        frames=[ORIGIN+i*NS//30 for i in range(601) if i not in (122,123,124)]
        d=display(frames,ORIGIN,ORIGIN+20*NS)
        self.assertEqual(d['over_ms']['100'],1)
        self.assertEqual(d['interval_bands_ms']['(100,inf]'],1)
        self.assertEqual(d['exact_worst_10s_fps'],29.7)

    def test_seek(self):
        messages,buffers=[],[]
        for i in range(100):
            t=ORIGIN+i*NS//4
            messages.extend([f'SEEK {i} {t} {i}',f'DRAW {i} {t+5000000} {i}'])
            buffers.append(t+30000000)
        d=self.trace('seek',25,messages,buffers)
        self.assertEqual(d['status'],'pass')
        self.assertEqual(d['request_to_present_ms']['p95'],30)
        buffers.insert(1,ORIGIN+60_000_000)
        d=self.trace('seek',25,messages,buffers)
        self.assertEqual(d['status'],'unverified')
        self.assertEqual(d['verified'],99)

    def test_retirement_bound(self):
        messages,buffers=[],[]
        for i in range(100):
            t=ORIGIN+i*NS//4
            messages.extend([f'SEEK {i} {t} {i}',f'DRAW {i} {t+5000000} {i}'])
            for delay in (25,42,59):
                messages.append(f'REDRAW {i} {t+delay*1000000} {i}')
            # A previous frame retires 12 ms into this request. Its own ready
            # timestamp precedes this request, so it cannot prove a 12 ms bound.
            for delay in (12,80,97,114):
                buffers.append(t+delay*1000000)
        self.trace('seek',25,messages,buffers)
        original=(self.path/'summary.json').read_bytes()
        lines=[]
        with gzip.open(self.path/'rings.jsonl.gz','rt') as stream:
            for line in stream:
                poll=json.loads(line)
                records=['16666667']
                for row in poll['ring'].splitlines()[1:]:
                    _,present,_=map(int,row.split())
                    delay=(present-ORIGIN)%250000000
                    lead=135000000 if delay==12000000 else 50000000
                    records.append(f'{present-lead-5000000} {present} {present-lead}')
                poll['ring']='\n'.join(records)
                lines.append(json.dumps(poll))
        with gzip.open(self.path/'rings.jsonl.gz','wt') as stream:
            stream.write('\n'.join(lines)+'\n')
        measured=analyze_bound(self.path)
        self.assertEqual(measured['complete_bounds'],100)
        self.assertEqual(measured['bound_ms']['p95'],80)
        self.assertEqual(original,(self.path/'summary.json').read_bytes())
        with gzip.open(self.path/'game.log.gz','rt') as stream:
            log=stream.read().replace(f'REDRAW 0 {ORIGIN+25000000} 0',f'REDRAW 0 {ORIGIN+25000000} 1')
        with gzip.open(self.path/'game.log.gz','wt') as stream:
            stream.write(log)
        invalid=analyze_bound(self.path)
        self.assertEqual(invalid['status'],'unverified')
        self.assertFalse(invalid['bound_ms'])

    def test_memory(self):
        before=dict(name='BEFORE',ns=ORIGIN,total_pss_kib=27000)
        after=dict(name='AFTER',ns=ORIGIN+NS*8,total_pss_kib=27200)
        (self.path/'samples.jsonl').write_text(json.dumps(before)+'\n'+json.dumps(after)+'\n')
        d=self.trace('memory',12,[f'BEFORE {ORIGIN}',f'AFTER {ORIGIN+NS*8} 100'],[])
        self.assertEqual(d['delta']['total_pss_kib'],200)
        self.assertFalse(d['issues'])


if __name__=='__main__':
    unittest.main()
