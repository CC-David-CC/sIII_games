"""Repeat interrupted checks and collect later short sound samples without any captures."""
from systems_finish import paths,installed_set
from systems_tour import check
from systems_packages import *
import json
target()
logs=OUT/'runs'
archive=OUT/'first-pass'
archive.mkdir(exist_ok=True,parents=True)
inv=installed_set(True)
(OUT/'tour-inventory.json').write_text(json.dumps(inv,indent=2))
passed=set()
for name in ('nes.log','remaining.log','rerun.log'):
    if (OUT/name).exists():
        passed.update(re.findall(r'^PASS (\w+)',(OUT/name).read_text(),re.M))
failed=[]
for row in ROWS:
    slug=row[0]
    pkg=package(slug,True)
    if slug in passed and inv[pkg]['matches']:continue
    log=logs/(slug+'.txt')
    if log.exists() and not (archive/log.name).exists():shutil.copyfile(log,archive/log.name)
    try:
        if not inv[pkg]['matches']:install(slug,True)
        adb('shell','am','force-stop',pkg)
        print('PASS',slug,check(row),flush=True)
    except Exception as e:
        print('FAIL',slug,str(e)[:480],flush=True)
        failed.append(slug)
now=installed_set(True)
require(all(v['matches'] for v in now.values()),'Tour mismatch')
(OUT/'tour-final.json').write_text(json.dumps(now,indent=2))
if failed:sys.exit(1)
