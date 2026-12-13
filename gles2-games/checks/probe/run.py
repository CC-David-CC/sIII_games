"""Independent S III input probes. Never open or reset regular games."""
from pathlib import Path
import argparse,hashlib,json,re,subprocess,sys,time
ROOT=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(ROOT))
from verify_restore import START
from checks.probe.sound import check_sound
from checks.persist import preferences, run as reopen
from qualify import digest
from verify_tour import valid_capture
HELPER='com.ksu.arcade.playcheck'
APK=ROOT/'build/playcheck/check.apk'

def targets():
    items={}
    for g in sorted(ROOT.glob('[0-9][0-9]-*')):
        n=int(g.name[:2])
        script=(g/'app/build.gradle.kts').read_text()
        if 'applicationIdSuffix = ".tour"' not in script:
            raise RuntimeError(g.name)
        name=re.search('applicationId = "(com[.]ksu[.]phonegames[.][a-z0-9_]+)"',script)[1]
        items[n]=(g,name+'.tour')
    if set(items)!=set(range(1,52)):
        raise RuntimeError("Incomplete arcade")
    return items

def adb(*args):
    return subprocess.check_output(['adb','-s',args_serial,*args],text=True,timeout=75).strip()
def shell(*args):
    return adb('shell',*args)
def require(ok,what):
    if not ok:raise RuntimeError(what)
def probe(n,out,mode,sleep):
    g,app=targets()[n]
    require(app.endswith('.tour') and shell('pm','path',app).startswith('package:'),app)
    before=digest(g)
    apk=g/'app/build/outputs/apk/debug/app-debug.apk'
    built=hashlib.sha256(apk.read_bytes()).hexdigest()
    path=shell('pm','path',app).split('package:')[-1]
    require(re.fullmatch('/data/app/[a-z0-9_.-]+/base.apk',path),app+' APK path')
    require(shell('sha256sum',path).split()[0]==built,app+' installed build differs')
    out.mkdir(parents=True,exist_ok=False)
    require(shell('pm','clear',app)=='Success','Could not reset tour')
    shell('input','keyevent','KEYCODE_WAKEUP')
    if options.sound:
        passed = check_sound(n,app,shell,out)
        print("sound settings",n,"PASS" if passed else "REVIEW",flush=True)
        require(shell('pm','clear',app)=='Success','Could not prepare gesture test')
    sequence='_'.join('%dx%d'%xy for xy in START[n])
    command=['adb','-s',args_serial,'shell','am','instrument','-w','-e','game',app,
             '-e','sequence',sequence,'-e','mode',mode,'-e','sleepOnInput',
             str(options.sleep_on_input).lower(),HELPER+'/.Probe']
    if mode=='endurance':
        with (out/'events.txt').open('w') as events:
            start=time.monotonic()
            with subprocess.Popen(command,stdout=events,stderr=subprocess.STDOUT) as job:
                samples=[]
                while job.poll() is None:
                    try:
                        job.wait(timeout=30)
                    except subprocess.TimeoutExpired:
                        mem=shell('dumpsys','meminfo',app)
                        pss=re.search(r'TOTAL:\s+(\d+)',mem)
                        temp=re.search(r'temperature:\s+(\d+)',shell('dumpsys','battery'))
                        row={'seconds':round(time.monotonic()-start,2),
                             'pss_kib':int(pss[1]) if pss else None,
                             'temp_tenths':int(temp[1]) if temp else None}
                        samples.append(row)
                        (out/'samples.json').write_text(json.dumps(samples,indent=2)+'\n')
                        if time.monotonic()-start>1450:
                            job.terminate()
                            shell('am','force-stop',HELPER)
                            raise RuntimeError("Long game stalled")
        log=(out/'events.txt').read_text()
        require(job.returncode==0,"Long instrumentation failed")
    else:
        try:
            log=subprocess.check_output(command,text=True,timeout=85).strip()
        except Exception:
            if options.sleep_on_input:
                shell('input','keyevent','KEYCODE_WAKEUP')
            raise
        if options.sleep_on_input and 'PASS gesture ' not in log:
            shell('input','keyevent','KEYCODE_WAKEUP')
    (out/'events.txt').write_text(log+'\n')
    require('PASS '+mode+' '+app in log,log[-540:])
    def focus(timeout=0):
        until=time.monotonic()+timeout
        while True:
            if app+'/' in shell('dumpsys','window','windows','|','grep','mCurrentFocus'):
                return
            require(time.monotonic()<until,'lost tour focus')
            time.sleep(.25)
    def capture(name):
        focus()
        for _ in range(3):
            raw=subprocess.check_output(['adb','-s',args_serial,'exec-out','screencap','-p'],timeout=15)
            focus()
            if valid_capture(raw):
                (out/(name+'.png')).write_bytes(raw)
                return
        raise RuntimeError('Invalid image')
    if not options.sleep_on_input:
        focus()
    result=dict(number=n,app=app,digest=before,apk=built,mode=mode)
    if mode=='endurance':
        elapsed=max([int(x) for x in re.findall(r'active_ms=(\d+)',log)]+[0])
        require(elapsed>=900000,'Short endurance run')
        result['active_ms']=elapsed
        capture('after-long-play')
    elif mode=='cold':
        for key in ['menu_ms','after_release_ms','from_menu_ms']:
            result[key]=int(re.search(r'\b'+key+r'=(\d+)',log)[1])
        frames=shell('dumpsys','gfxinfo',app,'framestats')
        (out/'frames.txt').write_text(frames)
        frame_ms=[]
        for line in frames.splitlines():
            if not re.match('^[0-9]+,',line):continue
            values=line.rstrip(',').split(',')
            if len(values)>=14 and all(v.isdigit() for v in values):
                duration=(int(values[13])-int(values[1]))/1e6
                if duration>=0:frame_ms.append(round(duration,2))
        result['gfx_frame_ms']=frame_ms
        capture('notebook')
    else:
        old=shell('pidof',app)
        require(old.isdigit(),'Missing process')
        if options.sleep_on_input:
            require("sleep_at=" in log, "Early sleep marker missing")
            result['sleep_on_input']=True
        else:
            capture('after-input')
        if sleep:
            try:
                if not options.sleep_on_input:
                    shell('input','keyevent','KEYCODE_SLEEP')
                time.sleep(.9)
                require('Display Power: state=OFF' in shell('dumpsys','power'),'sleep not observed')
            finally:
                shell('input','keyevent','KEYCODE_WAKEUP')
            # Some Android 7 builds show the ordinary swipe screen on wake.
            # Refuse to interact with a credential screen or an unknown window.
            time.sleep(1.5)
            state=shell("dumpsys","window","policy")
            if "showing=true" in state:
                require("secure=false" in state and "mInputRestricted=true" in state and
                        "StatusBar" in shell("dumpsys","window","windows","|","grep","mCurrentFocus"),
                        "Handset needs owner unlock")
                shell("input","swipe","360","1100","360","160","220")
                result['swipe_screen']=True
            focus(8)
            time.sleep(1.2)
            capture('awake')
            result['screen_return']=True
        require(old==shell('pidof',app),'Unexpected process change')
    shell('input','keyevent','HOME')
    if mode=='endurance':
        time.sleep(.85)
        reopen(n,out/'reopen',args_serial)
        restart=json.loads((out/'reopen/summary.json').read_text())
        require(not restart['changed_or_missing'],'Save changed on cold launch')
        if n==1:
            saved=preferences(shell,app)['tap_dodge.xml']
            record=int(saved['record3'][1])
            require(int(saved['best'][1])>=record>0,'Lost endless best')
            result['endless_best']=record
    require(before==digest(g),'Game changed')
    (out/'result.json').write_text(json.dumps(result,indent=2)+'\n')
    print('PASS',out.name,mode,{k:v for k,v in result.items() if k.endswith('_ms') and not isinstance(v,list)},flush=True)

if __name__=='__main__':
    opt=argparse.ArgumentParser(description=__doc__)
    opt.add_argument('numbers',nargs='+',type=int,choices=range(1,52))
    opt.add_argument('--serial',required=True)
    opt.add_argument('--cold',type=int,default=0)
    opt.add_argument('--screen-off',action='store_true')
    opt.add_argument('--sleep-on-input',action='store_true',
                     help="Sleep immediately from play before transferring any screenshot")
    opt.add_argument('--endurance',action='store_true')
    opt.add_argument('--sound',action='store_true')
    opt.add_argument('--output',required=True,type=Path)
    options=opt.parse_args()
    args_serial=options.serial
    require(not options.sleep_on_input or (options.screen_off and not options.cold and
                not options.endurance), 'Use early sleep with screen off gestures only')
    require(args_serial=='751ddf46' and adb('get-serialno')==args_serial and
            shell('getprop','ro.product.model')=='SPH-L710' and
            '720x1280' in shell('wm','size'),'Verify authorized S III')
    require(0<=options.cold<=20 and (not options.cold or options.numbers==[33]),'Cold launch checks target Game 33')
    if options.endurance:
        require(not options.cold and not options.screen_off and
                set(options.numbers)<={1,24,39,40,46,49},'Use dedicated long game scripts')
    require(not options.sound or not (options.cold or options.endurance), "Use sound checks with gestures")
    require('package:'+HELPER not in shell('pm','list','packages',HELPER).splitlines(),'Helper already installed')
    options.output.mkdir(parents=True,exist_ok=False)
    require('Success' in adb('install',str(APK)),'Install failed')
    try:
        flags=[]
        for n in options.numbers:
            if options.cold:
                for i in range(1,options.cold+1):
                    probe(n,options.output/f'{n:02}-{i}','cold',False)
            else:
                probe(n,options.output/f'{n:02}',
                      'endurance' if options.endurance else 'gesture',options.screen_off)
            if options.sound:
                if not json.loads((options.output/f'{n:02}'/'sound.json').read_text())['passed']:
                    flags.append(n)
        require(not flags,"Sound settings need review "+str(flags))
    finally:
        require('Success' in adb('uninstall',HELPER),'Check helper cleanup')
