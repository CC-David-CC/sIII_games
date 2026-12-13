"""Read the local cartridges once. The review includes source paths, not ROM downloads."""
import hashlib, json, pathlib, zipfile
from collections import defaultdict,Counter
ROOT=pathlib.Path(__file__).resolve().parents[1]
BASE=ROOT/'build/probes'
ROM=BASE/'rom'
NANO='https://archive.org/details/nano-rom-pack_202506'
DELUXE='https://archive.org/download/super-mario-bros.-deluxe-usa-europe'
NAMES=['kirby','awakening','blue','red','land2','land','mystic','metroid','ages','seasons','deluxe']
cores={'NES':'fceumm','SNES':'snes9x2005_plus','N64':'mupen64plus_next_gles2','GBA':'gpsp','Mega Drive':'genesis_plus_gx','Master System':'genesis_plus_gx','Game Gear':'genesis_plus_gx','GB':'cartridge','GBC':'cartridge'}
def run(destination=ROM):
    destination.mkdir(parents=True,exist_ok=True)
    seen={}
    for name,expected in [('Nano ROM Pack.zip','adef2ebbeb4c4aeac0c96603bde6d01656b486ad'),('GB,GBC.zip','e3d244bf36bfe01816c96156de9cd0503e08ab8c'),('GBA.zip','fa928c1dae1fb8cd429ce1ef36cf492e27509023'),('Super Mario Bros. Deluxe (USA, Europe).gbc','f84f26f22751b58ed57bd332274e18131660729a')]:
        path=ROOT.parent/name
        with path.open('rb') as f:
            h=hashlib.sha1()
            for b in iter(lambda:f.read(1048576),b''):h.update(b)
        if h.hexdigest()!=expected:raise ValueError('File does not match source '+name)
        def add(entry,b):
            sha=hashlib.sha256(b).hexdigest()
            if sha in seen:
                seen[sha]['copies'].append(name+' / '+entry)
                return
            stem=pathlib.Path(entry).stem.removeprefix('! ')
            ext=entry.split('.')[-1]
            platform={'nes':'NES','sfc':'SNES','md':'Mega Drive','gb':'GB','gbc':'GBC','gba':'GBA','n64':'N64','z64':'N64','sms':'Master System','gg':'Game Gear'}[ext]
            if ext in ['sms','gg']:
                assert b[0x7ff0:0x7ff8]==b'TMR SEGA'
                platform='Master System' if b[0x7fff]>>4==4 else 'Game Gear'
                ext='sms' if platform=='Master System' else 'gg'
            if platform=='N64': assert b[:4].hex() in ['37804012','80371240']
            title=stem.split(' (')[0].replace('Legend of Zelda, The - ','Zelda — ').replace('Pokemon - ','Pokémon ').replace(' Version','')
            file=f'{len(seen)+1:02d}.'+ext
            (destination/file).write_bytes(b)
            seen[sha]=dict(sha256=sha,title=title,system=platform,archive=name,entry=entry,copies=[],file=file,engine=cores[platform],bytes=len(b),source=DELUXE if name.endswith('.gbc') else NANO)
        if name.endswith('.zip'):
            with zipfile.ZipFile(path) as z:
                for i in z.infolist():
                    if not i.is_dir() and not i.filename.endswith('.sav'):add(i.filename,z.read(i))
        else:add(name,path.read_bytes())
    assert len(seen)==87
    rows=list(seen.values())
    (BASE/'inventory.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2))
    print(Counter(x['system'] for x in rows))
    for x in rows:print(x['file'],x['title'])
if __name__=='__main__':run()
