"""Launch the controlled, temporary Android probes. Use only on the owner's development phone."""
from pathlib import Path
from hashlib import sha256
from tempfile import TemporaryDirectory
import os,sys,re,zipfile,subprocess as sp,shutil,secrets
from inventory import ROOT,BASE,run

def adb(*args):
    return sp.check_output(['adb',*args],text=True).strip()
def run_checked(args,**env):
    sp.run(args,cwd=ROOT,env=dict(os.environ,**env),check=True)
def check_phone():
    if adb('get-serialno')!='751ddf46' or adb('shell','getprop','ro.product.model')!='SPH-L710':
        sys.exit('Connect only the authorized development Galaxy S III.')
def clear(path):
    check_phone()
    if not re.fullmatch('/data/local/tmp/siii_[a-z0-9_]+',path): raise ValueError(path)
    # Only files created inside this run's private directory.
    adb('shell', f'cd {path} || exit 1; '
                 'for item in rom/* *.so probe frame.bmp Mupen64plus/mupen64plus.ini; do '
                 'if [ -f "$item" ]; then rm "$item" || exit 1; fi; done; '
                 'for dir in rom Mupen64plus; do if [ -d "$dir" ]; then rmdir "$dir" || exit 1; fi; done')
    adb('shell','rmdir',path)

def suite():
    check_phone()
    BASE.mkdir(exist_ok=True,parents=True)
    run_checked(['bash','native/build.sh'])
    run_checked(['bash','benchmark/compile.sh'])
    cores=[]
    for line in (ROOT/'benchmark/cores.sha256').read_text().splitlines():
        digest,name=line.split()
        local=BASE/name
        if not local.exists():
            upstream=local.stem+'_libretro_android.so'
            with TemporaryDirectory() as td:
                archive=Path(td)/'core.zip'
                run_checked(['curl','-fsSL','https://buildbot.libretro.com/nightly/android/latest/armeabi-v7a/'+upstream+'.zip','-o',archive])
                with zipfile.ZipFile(archive) as z:b=z.read(upstream)
                if sha256(b).hexdigest()!=digest:sys.exit('Upstream changed. Supply the recorded build for '+name)
                local.write_bytes(b)
        if sha256(local.read_bytes()).hexdigest()!=digest:sys.exit('Unexpected build '+name)
        cores.append(local)
    shutil.copyfile(ROOT/'build/libs/armeabi-v7a/libcartridge.so',BASE/'cartridge.so')
    remote='/data/local/tmp/siii_'+secrets.token_hex(6)
    adb('shell',f'umask 077 && mkdir {remote} && chmod 700 {remote}')
    print('Temporary workspace',remote,flush=True)
    try:
        with TemporaryDirectory(dir=BASE) as tmp:
            stage=Path(tmp)/'rom'
            run(stage)
            shutil.copyfile(ROOT/'benchmark/ASTRA.txt',stage/'ASTRA.txt')
            adb('push',*cores,BASE/'cartridge.so',BASE/'probe',stage,remote+'/')
        adb('shell','chmod','700',remote+'/probe')
        for name in ('scan.jsonl','pal.jsonl','repeat.jsonl','fast.jsonl','alternate.jsonl','extended.jsonl','action.jsonl','matched.jsonl','grid.jsonl'):
            f=BASE/name
            if f.exists():f.rename(BASE/(name+'.'+remote.rsplit('_',1)[1]))
        run_checked([sys.executable,'benchmark/run.py','scan.jsonl',remote])
        extras(remote)
        run_checked([sys.executable,'benchmark/report.py'])
    finally:
        clear(remote)
def extras(remote):
    check_phone()
    for filename,mode,ids in [('pal.jsonl','pal',[1,2,3,4,5,6,7,8,10]),('repeat.jsonl','',[77]),
                              ('fast.jsonl','fast',[*range(25,35),86]),
                              ('alternate.jsonl','',[14,15,18,46,51,56]),
                              ('action.jsonl','action',[77,85]),
                              ('extended.jsonl','fast',[27,29]),
                              ('matched.jsonl','matched',[25,31,33]),
                              ('grid.jsonl','grid',[29])]:
        run_checked([sys.executable,'benchmark/run.py',filename,remote,*map(str,ids)],PROBE_MODE=mode)
if __name__=='__main__':suite()
