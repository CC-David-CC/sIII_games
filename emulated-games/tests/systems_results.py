"""Create the local text-only Android run report. Data comes from the phone, not the CPU scan."""
from systems_packages import ROOT,OUT,ROWS,sha,require,apkfile,package
import csv,json,re,statistics
from collections import Counter

def read(name):
    f=OUT/name
    return f.read_text() if f.exists() else ''
def samples(text):
    expr=r'fps=([0-9.]+) changes=(\d+) screen=(\d+x\d+) sampleCount=(\d+) peak=(\d+) track=(true|false) underruns=(\d+)'
    return re.findall(expr,text)
def result(row):
    slug,system,title,digest,accent,profile,region,entry=row
    pkg=package(slug,False)
    log=read('runs/'+slug+'.txt')
    again=read('audio-check/'+slug+'.txt')
    tests=samples(log)
    later=samples(again)
    longer=samples(read('audio-long/'+slug+'.txt'))
    sound_check=samples(read('audio-supplement/'+slug+'.txt'))
    observed=tests+later+sound_check+longer
    require(tests and pkg in installed,'Missing data for '+pkg)
    initial=tests[0]
    target=1e9/int(re.search(r'period=(\d+)',log)[1])
    require(slug in passed and 'loaded bookmark' in log and 'saved bookmark' in log,slug)
    starts=[x for x in log.splitlines() if 'boot '+slug+' ' in x]
    require(len(starts)>=2 and 'resume=true' in starts[-1],slug+' cold resume')
    require(sha(apkfile(slug,False).read_bytes())==installed[pkg]['hash'],slug+' install')
    require(sha(apkfile(slug,True).read_bytes())==tour[pkg+'.tour']['hash'],slug+' test build')
    require(slug in checked,slug+' ordinary launch')
    notes=[]
    if int(initial[4])==0 and any(int(s[4]) for s in observed):notes.append('silent opening with sound detected later')
    if not any(int(s[4]) for s in observed):notes.append('sound unconfirmed')
    if max(int(s[1]) for s in observed)<2:notes.append('video changes unconfirmed')
    underruns=max(int(t[-1]) for t in observed)
    if underruns:notes.append('audio underrun')
    if sound_check:notes.append('supplement during installation')
    if slug=='mana':notes.append('French edition')
    if profile=='point':notes.append('screen tap only, score unverified')
    return dict(system=system,game=title,profile=profile,app=pkg,android_uid=installed[pkg]['uid'],
        status='PASS',requested_hz=round(target,2),opening_hz=round(float(initial[0]),2),
        opening_size=initial[2],opening_changes=initial[1],opening_peak=initial[4],
        opening_underruns=initial[6],later_hz=' '.join(str(round(float(s[0]),2)) for s in later),
        later_peak=max((int(s[4]) for s in later+sound_check+longer),default=''),
        follow_up_underruns=' '.join(s[-1] for s in later),
        isolated_hz=' '.join(str(round(float(s[0]),2)) for s in longer),
        isolated_underruns=' '.join(s[-1] for s in longer),max_underrun_counter=underruns,
        observations=', '.join(notes),sha256=installed[pkg]['hash'],test_sha256=tour[pkg+'.tour']['hash'])
if __name__=='__main__':
    installed=json.loads(read('installed.json'))
    tour=json.loads(read('tour-final.json'))
    require(len(installed)==len({x['uid'] for x in installed.values()})==49,'Package isolation')
    require(all(v['matches'] for v in installed.values()),'Hash mismatch')
    passed=set()
    for name in ['nes.log','remaining.log','rerun.log','tour-check.log']:
        passed.update(re.findall(r'^PASS (\w+)',read(name),re.M))
    checked=set(re.findall(r'^RESUME (\w+)',read('install.log'),re.M))
    rows=[result(row) for row in ROWS]
    with (OUT/'SIII-cartridges.csv').open('w',encoding='utf-8-sig') as f:
        writer=csv.DictWriter(f,list(rows[0]))
        writer.writeheader()
        writer.writerows(rows)
    print('PASS',len(rows),'new game checks and',len(installed),'signed packages verified')
    for system in ['GBA','SNES','NES']:
        subset=[r for r in rows if r['system']==system]
        print(system,len(subset),'checked,',sum(bool(r['max_underrun_counter']) for r in subset),'with underruns')
    for issue in ['sound unconfirmed','video changes unconfirmed','audio underrun']:
        print(issue,[r['game'] for r in rows if issue in r['observations']])
