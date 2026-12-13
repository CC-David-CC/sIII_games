"""Generate a self-contained review from measured S III data. No game bytes or screenshots."""
import json, re, pathlib, csv, statistics
from collections import Counter
from inventory import BASE, ROOT

OUT=ROOT/'build/astra'
OUT.mkdir(exist_ok=True)
def metrics(name):
    result={}
    path=BASE/name
    if path.exists():
        for line in path.read_text().splitlines():
            m=json.loads(line)
            raw=[s for s in m['log'].splitlines() if s.startswith('RESULT ')]
            if raw and not m['status']:
                a=raw[-1].split()
                m.update(target=float(a[3]),rate=float(a[4]),p50=float(a[5]),p95=float(a[6]),p99=float(a[7]),worst=float(a[8]),
                         video=a[9]+'×'+a[10],calls=int(a[11]),changes=int(a[13]),sound=int(a[14]),peak=int(a[15]),multiple=round(float(a[4])/float(a[3]),3))
            result[m['rom']]=m
    return result
def failure(m):
    if m['status'] in (124,142):return ('85' if m.get('mode')=='grid' else '50' if 'mupen' in m['engine'] else '20')+'-second probe timed out.'
    return 'Probe returned '+str(m['status'])+'.'
def main():
    measures=metrics('scan.jsonl')
    measures.update(metrics('pal.jsonl'))
    measures.update(metrics('repeat.jsonl'))
    comparisons=metrics('fast.jsonl')
    comparisons.update(metrics('alternate.jsonl'))
    comparisons.update(metrics('action.jsonl'))
    longer=metrics('extended.jsonl')
    matched=metrics('matched.jsonl')
    grid=metrics('grid.jsonl')
    notes={int(n):(age,note) for n,age,note in [s.split('\t') for s in (ROOT/'benchmark/notes.tsv').read_text().splitlines()]}
    apps={r[3]:r[0] for r in (line.split('\t') for line in (ROOT/'cartridges.tsv').read_text().splitlines())}
    extra_tests={}
    results=ROOT/'build/ports/SIII-cartridges.csv'
    if results.exists():
        with results.open(encoding='utf-8-sig') as f:
            verified={r['app'].split('.')[-1]:r for r in csv.DictReader(f) if r['status']=='PASS'}
        for line in (ROOT/'systems.tsv').read_text().splitlines():
            slug,system,title,digest,*_=line.split('\t')
            if slug in verified:extra_tests[digest]=verified[slug]
    rows=json.loads((BASE/'inventory.json').read_text())
    passed=set()
    for log in OUT.glob('tours*.log'):
        passed.update(re.findall('^PASS (\\w+)',log.read_text(),re.M))
    installed=(OUT/'on-phone.txt').read_text() if (OUT/'on-phone.txt').exists() else ''
    for r in rows:
        num=int(r['file'].split('.')[0])
        age,note=notes[num]
        r.update(age=age,note=note)
        slug=apps.get(r['sha256'])
        r['apk']='com.ksu.cartridge.'+slug if slug else ''
        r['installed']=bool(slug and r['apk']+' ' in installed)
        r['touch']=bool(slug and slug in passed)
        if slug and (OUT/(slug+'.log')).is_file():
            lines=(OUT/(slug+'.log')).read_text().splitlines()
            starts=[i for i,x in enumerate(lines) if 'boot '+slug+' ' in x and 'resume=true' in x]
            lines=lines[starts[-1]:] if starts else []
            samples=[re.search(r'emulated fps=([0-9.]+).*peak=(\d+) track=true underruns=(\d+)',x) for x in lines]
            valid=[x for x in samples if x]
            if valid:
                value,peak,underruns=valid[-1].groups()
                r.update(app_rate=round(float(value),2),app_peak=int(peak),app_underruns=int(underruns))
        m=measures.get(r['file'])
        if m:
            r.update({k:v for k,v in m.items() if k not in ['log','rom']})
            if 'rate' not in m:
                r['note']+=' '+failure(m)
            elif not m['peak']:
                r['note']+=' No nonzero audio in this sample.'
        extra=comparisons.get(r['file'])
        later=longer.get(r['file'])
        summary=[]
        for prefix,trial in [('alt',extra),('later',later),('surface',matched.get(r['file'])),('grid',grid.get(r['file']))]:
            if not trial:continue
            label=('Race input test' if prefix=='grid' else
                   'Matched surface' if prefix=='surface' else
                   'Later segment' if prefix=='later' else
                   'Framebuffer emulation off' if trial['mode']=='fast' else
                   'Alternate input' if trial['mode']=='action' else trial['engine'])
            for col in ('rate','target','p95','p99','worst','peak','video','changes','frames','warm','status'):
                if col in trial:r[prefix+'_'+col]=trial[col]
            msg=f"{trial['rate']:.1f} / {trial['target']:.1f} Hz, p95 {trial['p95']:.1f} ms, worst {trial['worst']:.1f} ms." if 'rate' in trial else failure(trial)
            if trial.get('peak')==0:msg+=' No nonzero audio.'
            if trial.get('peak') and m and m.get('peak')==0:msg+=' Audio detected.'
            summary.append(label+' · '+msg)
        r['comparison']=' '.join(summary)
        if r['system']=='N64' and extra and extra.get('multiple',0)>=1:
            rank='Experimental'
        elif not m or 'rate' not in m:
            rank='Unverified'
        elif m['multiple']<1:
            rank='Below target'
        elif m['calls']<m['frames']*.8 or not m['changes'] or not m['peak'] or r['system']=='N64' or m['p95']>1000/m['target'] or num in (9,59,85):
            rank='Check further'
        elif slug and r['touch'] and r['installed']:
            rank='Astra apps'
        else:rank='Promising'
        test=extra_tests.get(r['sha256'])
        if test:
            r.update(apk=test['app'],installed=True,touch=True,app_rate=float(test['opening_hz']),
                     app_peak=int(test['opening_peak']),app_underruns=int(test['max_underrun_counter']))
            rank='Astra apps'
            observations=[part for part in test['observations'].split(', ') if part and part!='French edition']
            if observations:
                r['note']+=' Device checks · '+', '.join(observations)+'.'
        r['rank']=rank
        r['copies']=' | '.join(r['copies'])
    count=Counter(d['rank'] for d in rows)
    print(count)
    for sys in sorted(set(r['system'] for r in rows)):
        group=[r for r in rows if r['system']==sys and 'rate' in r]
        if not group:continue
        speeds=[r['multiple'] for r in group]
        print(sys,len(speeds),min(speeds),statistics.median(speeds),max(speeds),Counter(d['rank'] for d in group))
    print('Needs follow-up',[(x['title'],x.get('multiple')) for x in rows if x['rank']=='Check further'])
    keys=['title','system','age','rank','note','apk','installed','touch','app_rate','app_peak','app_underruns','comparison','engine','target','rate','multiple','p50','p95','p99','worst','warm','frames','video','calls','changes','sound','peak','archive','entry','source','copies','sha256']
    keys+=sorted({k for row in rows for k in row if k.startswith(('alt_','later_','surface_','grid_'))})
    with (OUT/'SIII-compatibility.csv').open('w',encoding='utf-8-sig') as f:
        out=csv.DictWriter(f,keys,extrasaction='ignore')
        out.writeheader();out.writerows(rows)
    page=(ROOT/'benchmark/review.html').read_text().replace('/*ROWS*/[]',json.dumps(rows,ensure_ascii=False).replace('<','\\u003c'))
    (OUT/'SIII-compatibility.html').write_text(page)
if __name__=='__main__': main()
