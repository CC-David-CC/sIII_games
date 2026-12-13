"""Check both the Git index and all addable files. Never stage or publish anything."""
from pathlib import Path
import hashlib, re, struct, subprocess
here=Path(__file__).resolve().parents[1]
def git(*args):
    return subprocess.check_output(['git',*args],cwd=here)
def reviewed_images():
    entries = {}
    for line in (here/'gallery/reviewed.sha256').read_text().splitlines():
        match = re.fullmatch(r'([a-f0-9]{64})  (gallery/[a-z0-9]+\.png)', line)
        if not match or match[2] in entries:
            raise ValueError('Invalid screenshot manifest entry')
        entries[match[2]] = match[1]
    return entries
images = reviewed_images()

def check_capture(path, data):
    if hashlib.sha256(data).hexdigest() != images[path]:
        raise ValueError('Unreviewed screenshot contents in '+path)
    if (not data.startswith(b'\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR') or
            struct.unpack('>II',data[16:24]) != (720,1280)):
        raise ValueError('Expected portrait S III PNG in '+path)
    pos=8
    while pos+12<=len(data):
        size,tag=struct.unpack('>I4s',data[pos:pos+8])
        pos+=size+12
        if tag==b'IEND' and size==0 and pos==len(data):
            return
        if tag not in (b'IHDR',b'sBIT',b'IDAT'):
            break
    raise ValueError('Extra or truncated data in '+path)

def check(path,data):
    if path in images:
        return check_capture(path,data)
    p=Path(path)
    whitelisted={'.cpp','.java','.py','.sh','.xml','.tsv','.properties','.sha256','.md','.kts','.mk','.html','.bat'}
    plain={'gradlew','.gitignore','ASTRA.txt','GPL-2.0.txt'}
    if (p.name not in plain and p.suffix not in whitelisted or
        any(d in {'build','captures','screenshots','originals','recordings','.gradle'} for d in p.parts) or
        len(data)>160000 or b'\0' in data or re.search(rb'[a-zA-Z0-9+/]{512,}',data) or
        re.search(rb'data:(image|audio|video)/',data)):
        raise ValueError('Non-source file or embedded media in '+path)
    data.decode('utf-8')
tracked=git('ls-files','-z').decode().split('\0')[:-1]
files=git('ls-files','--cached','--others','--exclude-standard','-z','--','.').decode().split('\0')[:-1]
for name in tracked:
    check(name,git('show',':./'+name))
for name in files:
    item=here/name
    if item.is_symlink():raise ValueError(name)
    if item.is_file():check(name,item.read_bytes())
variants = set()
catalog=(here/'APPS.md').read_text()
for table in ('cartridges.tsv','systems.tsv'):
    for row in (here/table).read_text().splitlines():
        slug,_,_,digest,*_=row.split('\t')
        folder='app/src/'+slug+'/'
        readme=folder+'README.md'
        if slug in variants or readme not in files or f']({readme})' not in catalog:
            raise ValueError('Missing or duplicate app entry '+slug)
        variants.add(slug)
        text=(here/readme).read_text()
        if ('ROM missing from Git' not in text or 'com.ksu.cartridge.'+slug not in text or
                digest not in (here/folder/'ASTRA.txt').read_text()):
            raise ValueError('Invalid ROM notice for '+slug)
        image='gallery/'+slug+'.png'
        if (image in images) != (f']({image})' in catalog):
            raise ValueError('Screenshot link mismatch for '+slug)
if len(variants)!=49 or not set(images)<=set(files) or not set(images)<={'gallery/'+v+'.png' for v in variants}:
    raise ValueError('App or screenshot inventory mismatch')
paths=['../local/silo.GBC','../other/Demo.Apk','../files/a.ROM','../backup/other.aab',
       'originals/test.gba','originals/sample/ASTRA.txt','build/ports/ordinary/test.apk',
       'gallery/other.png','gallery/yellow.apk','gallery/yellow.gbc','gallery/backup.zip',
       'app/src/demo.GBA','build/test.xml','app/demo.APK','example.rom','shot.JPG','shot.HEIC',
       'test.zip','screenshots/report.md','unknown.bin','new.engine','files/resume','files/bookmark','app/src/q/test.sfc','app/thing.nes',
       'native/libretro.so','app/src/screen.png','demo.bmp','demo.mp4','app/build/test.apk',
       '../Nano ROM Pack.zip','../GBA.zip','../GB,GBC.zip','../Super Mario Bros. Deluxe (USA, Europe).gbc']
for path in paths:
    if subprocess.run(['git','check-ignore','--no-index','-q',path],cwd=here).returncode:raise ValueError(path)
# Include the rest of the checkout in the package and ROM check, including staged files.
root=Path(git('rev-parse','--show-toplevel').decode().strip())
all_files=subprocess.check_output(['git','ls-files','--cached','--others','--exclude-standard','-z'],cwd=root)
for path in all_files.decode().split('\0'):
    if Path(path).suffix.lower() in {'.apk','.aab','.apks','.xapk','.gb','.gbc','.gba','.nes',
                                     '.smc','.sfc','.rom','.n64','.z64','.sms','.gg','.sav'}:
        raise ValueError('Private package or cartridge in repository listing '+path)
print(f'PASS {len(variants)} app notices, {len(images)} reviewed screenshots, '
      f'{len(files)} files, {len(tracked)} indexed here, {len(paths)} private paths ignored')
