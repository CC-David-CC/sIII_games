"""Astra device-only touch and restore tests, isolated from all ordinary copies."""
import pathlib,subprocess,sys,time
P=pathlib.Path(__file__).resolve().parents[1]
out=P/'build/astra'
out.mkdir(parents=True,exist_ok=True)
rows=[x.split('\t') for x in (P/'cartridges.tsv').read_text().splitlines()]
def adb(*argv):
    return subprocess.check_output(['adb',*argv],timeout=95)
def trace(slug,keys):
    result=adb('shell','am','instrument','-w','-e','game',slug,'-e','keys',keys,'com.ksu.carttouch/.Touch').decode()
    if 'PASS '+keys not in result:raise RuntimeError(result[:300])
    return result
def check(slug,battery):
    app='com.ksu.cartridge.'+slug+'.tour'
    before=adb('shell','pm','path',app)
    assert b'package:' in before
    keys='x,1650,s,1250,s,800,a,550,a,550,a,400,x,600,'
    if slug in ('land','land2','deluxe'): keys+='f,jump,f,'
    else:keys+='jump,l300,b,'
    keys+='1200,m,k,400,p,500,r220,m,o,y,550,m,350,q'
    log=trace(slug,keys)
    time.sleep(.5)
    adb('shell','am','force-stop',app)
    saved={}
    for f in ['bookmark','resume']+(['battery'] if battery=='yes' else []):
        raw=adb('exec-out','run-as',app,'cat','files/'+f)
        import zlib
        pos=int.from_bytes(raw[:2],'big')+10
        if len(raw)<=pos or zlib.crc32(raw[pos:])!=int.from_bytes(raw[pos-4:pos],'big'):raise ValueError('Bad '+f)
        saved[f]=len(raw)
    log+=trace(slug,'4100,m,q')
    logs=adb('logcat','-d','-s','Pocket:I').decode()
    lines=[x for x in logs.splitlines() if (' '+slug+' ') in x and ' I Pocket' in x]
    (out/(slug+'.log')).write_text(log+'\n'+'\n'.join(lines))
    recent=[x for x in lines if 'boot ' in x]
    if 'resume=true' not in recent[-1]:raise ValueError('Cannot resume')
    if not any('pad=384' in x or 'pad=385' in x for x in lines):raise ValueError('No multitouch')
    if slug in ('land','land2','deluxe') and not any('pad=385' in x for x in lines):raise ValueError('No run jump')
    return saved
if __name__=='__main__':
    if adb('get-serialno').strip()!=b'751ddf46':raise SystemExit('Use only the development S III')
    for row in rows:
        s=row[0]
        if sys.argv[1:] and s not in sys.argv[1:]: continue
        try: print('PASS',s,check(s,row[6]),flush=True)
        except Exception as e: print('FAIL',s,e,flush=True)
