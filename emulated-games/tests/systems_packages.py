"""Build validation and in-place installation on the single designated development device."""
from pathlib import Path
import os,sys,subprocess as sp,hashlib,zipfile,shutil,re
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from systems import ROWS,META,ROOT,require,sha,local_core
SDK=Path(os.environ.get("ANDROID_HOME",Path.home()/"Android/Sdk"))
TOOLS=SDK/"build-tools/35.0.0"
OUT=ROOT/'build/ports'
def adb(*args):
    return sp.check_output(['adb',*args],text=True,timeout=100).strip()
def target():
    require(adb('get-serialno')=='751ddf46' and adb('shell','getprop','ro.product.model')=='SPH-L710','Use only the development S III')
def package(slug,tour):
    return 'com.ksu.cartridge.'+slug+('.tour' if tour else '')
def apkfile(slug,tour):
    return OUT/('tour' if tour else 'ordinary')/(slug+'.apk')
def verify(row,tour,copy=False):
    slug,system,title,digest,*_,entry=row
    pkg=package(slug,tour)
    output=apkfile(slug,tour)
    apk=(ROOT/f'app/build/outputs/apk/{slug}/debug/app-{slug}-debug.apk') if copy else output
    data=sp.check_output([TOOLS/'aapt','dump','badging',apk],text=True)
    require(f"package: name='{pkg}'" in data and 'uses-permission:' not in data and
            "launchable-activity: name='com.ksu.cartridge.Play'" in data,pkg)
    sp.run([TOOLS/'apksigner','verify',apk],check=True)
    with zipfile.ZipFile(apk) as f:
        ext=META[system][0];game='assets/game.'+ext
        require(sorted(x for x in f.namelist() if x.startswith('assets/'))==['assets/ASTRA.txt','assets/GPL-2.0.txt',game],slug)
        notice=f.read('assets/ASTRA.txt')
        require(notice==(ROOT/'app/src'/slug/'ASTRA.txt').read_bytes()==(ROOT/'originals'/slug/'ASTRA.txt').read_bytes(),slug)
        require(all(x.encode() in notice for x in (digest,entry,'legally own','Astra','No sale','https://archive.org/details/nano-rom-pack_202506')),slug)
        require(sha(f.read(game))==digest and sha((ROOT/'originals'/slug/Path(entry).name).read_bytes())==digest,slug)
        require(f.read('lib/armeabi-v7a/libretro.so')==local_core(system).read_bytes(),slug)
        require(f.read('lib/armeabi-v7a/libcartridge.so')==(OUT/'bridge/armeabi-v7a/libcartridge.so').read_bytes(),slug)
        require(len([x for x in f.namelist() if x.startswith('lib/')])==2,slug)
    if copy:
        output.parent.mkdir(exist_ok=True,parents=True)
        shutil.copyfile(apk,output)
    return sha(output.read_bytes())
def install(slug,tour):
    apk=apkfile(slug,tour)
    result=adb('install','-r',apk)
    require('Success' in result,result)
def installed(slug,tour,expected):
    pkg=package(slug,tour)
    result=adb('shell',f'p=$(pm path {pkg}) && sha256sum "${{p#package:}}" && run-as {pkg} id -u')
    require(result.startswith(expected),pkg+' hash '+result)
    return int(result.splitlines()[-1])
if __name__=='__main__':
    import argparse
    parser=argparse.ArgumentParser()
    for flag in ('tour','copy','install','phone'):parser.add_argument('--'+flag,action='store_true')
    parser.add_argument('slugs',nargs='*')
    args=parser.parse_args()
    if args.install or args.phone:target()
    uids=set()
    selected=[r for r in ROWS if not args.slugs or r[0] in args.slugs]
    require(len(selected)==(len(args.slugs) or 36),'Unknown selector')
    for row in selected:
        slug=row[0]
        digest=verify(row,args.tour,args.copy)
        if args.install:install(slug,args.tour)
        uid='host'
        if args.phone or args.install:
            uid=installed(slug,args.tour,digest)
            require(uid not in uids,'Duplicate Android UID')
            uids.add(uid)
        print('PASS',package(slug,args.tour),uid,digest,flush=True)
