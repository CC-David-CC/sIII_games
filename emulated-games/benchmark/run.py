"""Measure individual unpaced cores on the connected development S III."""
import json,subprocess,sys,os,re
from inventory import BASE
data=json.loads((BASE/'inventory.json').read_text())
order=sorted(data,key=lambda r: (r['system']=='N64',r['file']))
dest=sys.argv[1]
remote=sys.argv[2]
assert re.fullmatch(r"/data/local/tmp/siii_[a-z0-9_]+", remote)
assert subprocess.check_output(["adb","get-serialno"]).strip()==b"751ddf46"
flag=os.environ.get("PROBE_MODE","")
if flag not in ("","fast","pal","action","matched","grid"): raise ValueError("Invalid probe mode")
wanted=list(map(int,sys.argv[3:])) or list(range(1,88))
for row in order:
    i=int(row['file'].split('.')[0])
    if i not in wanted:continue
    core=row['engine']
    n64=row['system']=='N64'
    warm,frames=(180,480) if n64 else (360,900)
    if dest=="extended.jsonl": warm,frames=660,1500
    if dest in ("repeat.jsonl","action.jsonl"): warm,frames=600,2400
    if dest=="fast.jsonl" and i==86: warm,frames=600,720
    if dest=="alternate.jsonl": core={"SNES":"snes9x2010","GBA":"mgba"}[row["system"]]
    if dest=="grid.jsonl": warm,frames=1750,1350
    limit=85 if flag=='grid' else (50 if n64 else 20)
    cmd=f"cd {remote} && timeout {limit} ./probe ./{core}.so rom/{row['file']} {warm} {frames} {flag}"
    try:
        r=subprocess.run(['adb','shell',cmd],text=True,errors='replace',capture_output=True,timeout=limit+10)
        outcome=dict(status=r.returncode,log=(r.stderr+'\n'+r.stdout)[-4096:])
    except subprocess.TimeoutExpired:outcome=dict(status=124,log='timeout')
    if n64 and flag in ('fast','matched','grid') and outcome['status']==0:
        out=BASE/(dest.split('.')[0]+'-'+row['file']+'.bmp')
        pull=subprocess.run(['adb','pull',remote+'/frame.bmp',str(out)],capture_output=True)
        if not pull.returncode:
            subprocess.run(['adb','shell','rm',remote+'/frame.bmp'],check=True)
    outcome.update(mode=flag,rom=row['file'],warm=warm,frames=frames,engine=core)
    with open(BASE/dest,'a') as f: f.write(json.dumps(outcome)+'\n')
    print(row['file'],outcome['status'],outcome['log'].strip().split('\n')[-1][:180],flush=True)
