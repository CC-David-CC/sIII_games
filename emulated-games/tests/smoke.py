"""Launch and background the eleven new test APKs. Run only once after installation."""
from pathlib import Path
import subprocess, time
def adb(*args):
    return subprocess.check_output(["adb",*args],text=True,timeout=45).strip()
if adb('get-serialno')!='751ddf46' or adb('shell','getprop','ro.product.model')!='SPH-L710':
    raise SystemExit("Use only the development S III")
rows=Path('cartridges.tsv').read_text().splitlines()[2:]
for line in rows:
    slug=line.split('\t')[0]
    package='com.ksu.cartridge.'+slug
    component=package+'/com.ksu.cartridge.Play'
    launch=adb('shell','am','start','-W','-n',component)
    assert 'Status: ok' in launch, launch
    time.sleep(1)
    assert any(component in ln and 'mCurrentFocus' in ln for ln in adb('shell','dumpsys','window','windows').splitlines()),component
    print('LAUNCH',slug,flush=True)
adb("shell","input","keyevent","KEYCODE_HOME")
time.sleep(1)
for line in rows:
    slug,_,_,_,_,_,battery=line.split('\t')
    package='com.ksu.cartridge.'+slug
    files=adb('shell','run-as',package,'ls','files').split()
    assert 'resume' in files and ('battery' in files)==(battery=='yes'),(slug,files)
    print('PASS',slug,files,flush=True)
