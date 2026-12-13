"""Text-only Android touch tests. All interaction stays inside disposable .tour variants."""
from systems_packages import *
import zlib
logs=OUT/'runs'
logs.mkdir(exist_ok=True,parents=True)
def check(row):
    slug,system,_,digest,_,profile,*_=row
    pkg=package(slug,True)
    # Replacing a bookmark requires confirmation on a repeat run.
    old='bookmark' in adb('shell',f'run-as {pkg} ls files 2>/dev/null || true').split()
    # Verify that boot and the first audio period can finish even on 16 MiB copies.
    controls=('1850,' if system=='GBA' else '')+'s,350,'
    if system!='NES':controls+='L,R,'
    if system=='SNES':controls+='X,Y,B,'
    if profile=='point':controls+='P,'
    if profile=='run':controls+='f,'
    if profile=='sprint':controls+='D,'
    controls+=('jump,1100,m,k,' if system=='NES' else 'jump,850,m,k,')+('y,' if old else '')+'300,p,l200,m,o,y,360,m,q'
    result=adb('shell','am','instrument','-w','-e','game',slug,'-e','keys',controls,'com.ksu.carttouch/.Touch')
    require('PASS '+controls in result,result[:500])
    adb('shell','am','force-stop',pkg)
    remote=adb('shell','run-as',pkg,'sha256sum','files/resume','files/bookmark')
    hashes={line.split()[1]:line.split()[0] for line in remote.splitlines()}
    for name in ['resume','bookmark']:
        for attempt in range(3):
            raw=sp.check_output(['adb','exec-out','run-as',pkg,'cat','files/'+name],timeout=20)
            if sha(raw)==hashes['files/'+name]:break
        else:raise RuntimeError('ADB transfer mismatch for '+name)
        h=('PC1/'+digest+'/'+name).encode()
        pos=len(h)+10
        require(raw[2:pos-8]==h and len(raw)>pos and int.from_bytes(raw[pos-8:pos-4],'big')==len(raw)-pos and
                zlib.crc32(raw[pos:])==int.from_bytes(raw[pos-4:pos],'big'),'Invalid '+name)
    # Cold launch uses the same entry point, with no save or input injection.
    start=adb('shell',f'am start -W -n {pkg}/com.ksu.cartridge.Play; sleep 1.25; am force-stop {pkg}')
    require('Status: ok' in start,start)
    lines=[x for x in adb('logcat','-d','-t','1200','-s','Pocket:I').splitlines() if ' '+slug+' ' in x]
    boots=[i for i,l in enumerate(lines) if 'boot '+slug in l]
    if len(boots)>=2:lines=lines[boots[-2]:]
    log='\n'.join(lines)
    (logs/(slug+'.txt')).write_text(result+'\n'+log+'\n')
    require(len(boots)>=2 and 'resume=true' in [l for l in lines if 'boot '+slug in l][-1],'cold resume')
    chord={'run':385,'sprint':386}.get(profile,384)
    for key in ['video=','saved bookmark','loaded bookmark','pad='+str(chord),'emulated fps=','track=true']:
        require(key in log,'missing '+key)
    if profile=='point':require('point=' in log,'pointer')
    if system!='NES':require('pad=1024' in log and 'pad=2048' in log,'shoulders')
    if system=='SNES':require(all(re.search(r'pad='+str(k)+r'\b',log) for k in (512,2,1)),'face buttons')
    return next(l.split('emulated ')[1] for l in lines if 'emulated fps=' in l)
if __name__=='__main__':
    target()
    failed=[]
    selected=sys.argv[1:] or [r[0] for r in ROWS]
    for slug in selected:
        row,=[r for r in ROWS if r[0]==slug]
        try:print('PASS',slug,check(row),flush=True)
        except Exception as e:
            print('FAIL',slug,str(e)[:400],flush=True)
            failed.append(slug)
    if failed:sys.exit(1)
