"""Private SPH-L710 package verification. No ordinary save deletion or gameplay input."""
from systems_packages import *
import json,argparse
from collections import Counter

def paths():
    result={}
    for line in adb('shell','pm','list','packages','-f','com.ksu.cart').splitlines():
        if line.startswith('package:'):
            path,pkg=line[8:].rsplit('=',1)
            if re.fullmatch('/data/app/[A-Za-z0-9_.-]+/base.apk',path):result[pkg]=path
    return result

def installed_set(tour,legacy=False):
    packages=paths()
    group={package(slug,tour):apkfile(slug,tour) for slug,*_ in ROWS}
    if legacy:
        for line in (ROOT/'cartridges.tsv').read_text().splitlines():
            slug=line.split('\t')[0]
            group[package(slug,False)]=ROOT/'build/ordinary'/(slug+'.apk')
    missing=group.keys()-packages.keys()
    require(not missing,'Missing '+str(missing))
    hashes={s.split()[-1]:s.split()[0] for s in adb('shell','sha256sum',*(packages[p] for p in group)).splitlines()}
    ids=adb('shell','; '.join('run-as '+p+' id -u' for p in group)).splitlines()
    require(len(ids)==len(set(ids))==len(group),'Missing or duplicate app UID')
    report={}
    for uid,(pkg,file) in zip(ids,group.items()):
        digest=hashes[packages[pkg]]
        report[pkg]={'uid':int(uid),'hash':digest,'matches':sha(file.read_bytes())==digest}
    return report

def first_launch():
    # Open each new app once with no injected inputs. App switch triggers the private save.
    for slug,system,*_ in ROWS:
        pkg=package(slug,False)
        component=pkg+'/com.ksu.cartridge.Play'
        # The first GBA launch also verifies and materializes up to 16 MiB.
        delay=2.2 if system=='GBA' else 1
        launch=adb('shell',f'am start -W -n {component}; sleep {delay}; dumpsys window windows | grep mCurrentFocus')
        require('Status: ok' in launch and any(component in s for s in launch.splitlines() if 'mCurrentFocus' in s),launch)
        print('LAUNCH',slug,flush=True)
    adb('shell','input','keyevent','KEYCODE_HOME')
    listing=adb('shell','; '.join(f'run-as {package(r[0],False)} wc -c files/resume' for r in ROWS)).splitlines()
    require(len(listing)==len(ROWS),'Resume count')
    for row,line in zip(ROWS,listing):
        require(int(line.split()[0])>80,row[0]+': empty snapshot')
        print('RESUME',row[0],line.split()[0],flush=True)

def clean():
    present=paths()
    for pkg in [package(slug,True) for slug,*_ in ROWS]+['com.ksu.carttouch']:
        if pkg in present:
            require('Success' in adb('uninstall',pkg),'Test cleanup '+pkg)
            print('Removed',pkg,flush=True)
    after=paths()
    require(not any(name.endswith('.tour') or name=='com.ksu.carttouch' for name in after),'Unexpected test package')

if __name__=='__main__':
    target()
    parser=argparse.ArgumentParser()
    for name in ['install','launch','cleanup','tour']:parser.add_argument('--'+name,action='store_true')
    a=parser.parse_args()
    if a.tour:
        check=installed_set(True)
        (OUT/'tour-inventory.json').write_text(json.dumps(check,indent=2))
        if all(v['matches'] for v in check.values()):
            (OUT/'tour-final.json').write_text(json.dumps(check,indent=2))
        print('Different tour builds',*[p for p,v in check.items() if not v['matches']])
        sys.exit(0)
    if a.install:
        for slug,*_ in ROWS:
            install(slug,False)
            print('INSTALLED',slug,flush=True)
    if a.launch:first_launch()
    check=installed_set(False,True)
    for pkg,v in check.items():require(v['matches'],'Mismatch '+pkg)
    (OUT/'installed.json').write_text(json.dumps(check,indent=2))
    print('PASS',len(check),'verified installed files with unique Android UIDs',flush=True)
    if a.cleanup:clean()
