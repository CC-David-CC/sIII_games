"""Stage the owner's data for independent private test apps. Never fetch ROMs."""
from pathlib import Path
import hashlib, zipfile, subprocess, tempfile, sys
ROOT=Path(__file__).resolve().parent
ARCHIVE=ROOT.parent/'Nano ROM Pack.zip'
META={'GBA':('gba','gpsp','gpSP','gpsp','5819380'),
      'SNES':('sfc','snes9x2005_plus','Snes9x 2005 Plus','snes9x2005','a79dfe9'),
      'NES':('nes','fceumm','FCEUmm','libretro-fceumm','fb919fb')}
ROWS=[line.split('\t') for line in (ROOT/'systems.tsv').read_text().splitlines()]
def sha(data):return hashlib.sha256(data).hexdigest()
def require(cond,msg):
    if not cond:raise ValueError(msg)
def local_core(system):
    _,engine,*_=META[system]
    digests={n:d for d,n in (x.split() for x in (ROOT/'benchmark/cores.sha256').read_text().splitlines())}
    path=ROOT/'build/probes'/(engine+'.so')
    path.parent.mkdir(exist_ok=True,parents=True)
    if not path.exists():
        with tempfile.TemporaryDirectory() as tmp:
            member=engine+'_libretro_android.so'
            archive=Path(tmp)/'core.zip'
            subprocess.run(['curl','-fLsS','https://buildbot.libretro.com/nightly/android/latest/armeabi-v7a/'+member+'.zip','-o',archive],check=True)
            with zipfile.ZipFile(archive) as z:data=z.read(member)
            require(sha(data)==digests[path.name],f'Upstream changed. Provide the pinned {engine} in build/probes.')
            path.write_bytes(data)
    require(sha(path.read_bytes())==digests[path.name],f'Incompatible {engine} build')
    return path
def put(path,data):
    path.parent.mkdir(exist_ok=True,parents=True)
    if not path.exists() or path.read_bytes()!=data:path.write_bytes(data)
def stage():
    require(len(ROWS)==len(set(row[0] for row in ROWS))==len(set(row[3] for row in ROWS))==36,'Duplicate or missing cartridge')
    for system in META:
        put(ROOT/'build/engines'/system/'armeabi-v7a/libretro.so',local_core(system).read_bytes())
    archive=zipfile.ZipFile(ARCHIVE) if ARCHIVE.exists() else None
    try:
        for slug,system,title,digest,color,profile,region,entry in ROWS:
            ext,engine,label,repo,commit=META[system]
            folder=ROOT/'originals'/slug
            source=folder/Path(entry).name
            if source.exists():data=source.read_bytes()
            elif archive:
                require(archive.getinfo(entry).file_size<=32*1024*1024,entry)
                data=archive.read(entry)
            else:raise FileNotFoundError(f'Supply your own copy in {source}')
            require(sha(data)==digest and entry.endswith('.'+ext),'Unexpected input '+entry)
            notice=f"""{title} · {system}
Astra technical test · Galaxy S III SPH-L710

This ROM is a random test sample. The owner chose it to extend Astra’s technical tests after it passed the previous tests. The owner reports having purchased the game legitimately.

Only for the owner’s test and development Galaxy S III. No sale, redistribution or recreational play. Others must legally own the ROM and have permission to use that copy. This notice grants no rights to the game.

Original source
https://archive.org/details/nano-rom-pack_202506
Nano ROM Pack.zip
{entry}

ROM SHA-256
{digest}

Emulator
{label} · Libretro and upstream contributors
https://github.com/libretro/{repo}/tree/{commit}
The emulator and the game have separate rights holders.
""".encode()
            put(source,data)
            put(folder/'ASTRA.txt',notice)
            put(ROOT/'app/src'/slug/'ASTRA.txt',notice)
            dest=ROOT/'build/ports/assets'/slug
            put(dest/'ASTRA.txt',notice)
            put(dest/('game.'+ext),data)
    finally:
        if archive:archive.close()
if __name__=='__main__':stage()
