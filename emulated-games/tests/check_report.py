"""Check completeness and consistency of the local, private device report."""
from collections import Counter
from pathlib import Path
import csv, hashlib, json, re

root = Path(__file__).resolve().parents[1]
work = root/'build/astra'
data = root/'build/probes'
rows = list(csv.DictReader((work/'SIII-compatibility.csv').open(encoding='utf-8-sig')))
assert len(rows) == len({r['sha256'] for r in rows}) == 87
assert Counter(r['system'] for r in rows) == {'GB':7,'GBC':4,'GBA':12,'NES':11,'SNES':13,
    'Mega Drive':11,'Master System':11,'Game Gear':7,'N64':11}
page = (work/'SIII-compatibility.html').read_text()
assert all(r['sha256'] in page and r['source'].startswith('https://archive.org/') for r in rows)
checks={'scan':87,'pal':9,'repeat':1,'fast':11,'alternate':6,'extended':2,'action':2,'matched':3,'grid':1}
for name,number in checks.items():
    jobs=[json.loads(x) for x in (data/(name+'.jsonl')).read_text().splitlines()]
    assert len(jobs)==len({j['rom'] for j in jobs})==number,name
assert all(r['alt_status'] for r in rows if r['system']=='N64')
assert sum(bool(r['grid_status']) for r in rows)==1 and sum(bool(r['surface_status']) for r in rows)==3
installed=(work/'on-phone.txt').read_text()
uids=re.findall(r'Android UID (\d+)',installed)
assert len(uids)==len(set(uids))==13
for line in (root/'cartridges.tsv').read_text().splitlines():
    slug,folder,title,digest,*rest=line.split('\t')
    apk=root/'build/ordinary'/(slug+'.apk')
    assert hashlib.sha256(apk.read_bytes()).hexdigest() in installed
    source=(root/'app/src'/slug/'ASTRA.txt').read_text()
    assert source==(root/'originals'/folder/'ASTRA.txt').read_text()
    assert digest in source and 'legally own' in source
    if slug not in ('yellow','crystal'):
        sample,=[r for r in rows if r['sha256']==digest]
        assert sample['installed']==sample['touch']=='True'
        assert float(sample['app_rate'])>0 and sample['app_underruns']
        assert 'PASS '+slug+' ' in (work/'smoke.log').read_text()
        trace=(work/(slug+'.log')).read_text()
        assert 'resume=true' in trace and re.search(r'pad=38[45]\b',trace)
assert (work/'pre-update.txt').read_bytes()==(work/'post-update.txt').read_bytes()
ports=root/'build/ports'
count=0
if (ports/'SIII-cartridges.csv').is_file():
    apps=json.loads((ports/'installed.json').read_text())
    assert len(apps)==len({v['uid'] for v in apps.values()})==49
    assert all(v['matches'] for v in apps.values())
    with (ports/'SIII-cartridges.csv').open(encoding='utf-8-sig') as f:
        verified={r['app']:r for r in csv.DictReader(f)}
    assert len(verified)==36
    for line in (root/'systems.tsv').read_text().splitlines():
        slug,system,title,digest,*rest=line.split('\t')
        pkg='com.ksu.cartridge.'+slug
        result=verified[pkg]
        assert result['status']=='PASS' and int(result['android_uid'])==apps[pkg]['uid']
        assert result['sha256']==apps[pkg]['hash']==hashlib.sha256((ports/'ordinary'/(slug+'.apk')).read_bytes()).hexdigest()
        assert result['test_sha256']==hashlib.sha256((ports/'tour'/(slug+'.apk')).read_bytes()).hexdigest()
        sample,=[r for r in rows if r['sha256']==digest]
        assert sample['apk']==pkg and sample['installed']==sample['touch']=='True'
        assert sample['rank']=='Astra apps' and sample['system']==system
        assert float(sample['app_rate'])==float(result['opening_hz'])
        assert int(sample['app_underruns'])==int(result['max_underrun_counter'])
        count+=1
    assert count==36
assert sum(r['rank']=='Astra apps' for r in rows)==11+count
assert not re.search(r'<(?:img|video|audio)\b|data:(?:image|audio|video)/',page,re.I)
print('PASS',len(rows),'unique inputs,',sum(checks.values()),'probe attempts,',13+count,'installed packages,',11+count,'Android checks in the pack')
print(Counter(r['rank'] for r in rows))
print(Counter(r['age'] for r in rows))
