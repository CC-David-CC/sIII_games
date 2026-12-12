"""Synthesize the original sunny shore theme and wooden mallet kit."""
import array, math, wave
from pathlib import Path
folder=Path(__file__).resolve().parents[1]/'app/src/main/res/raw'
folder.mkdir(exist_ok=True,parents=True)
rate=22050
def render(name,length,notes):
    samples=[0.]*int(rate*length)
    for start,pitch,duration,volume,sweep in notes:
        f=440*2**((pitch-69)/12)
        for i in range(int(rate*duration)):
            t=i/rate
            phase=math.tau*f*t*(1+sweep*t/duration)
            env=min(t/.007,1)*(1-t/duration)**3
            samples[(int(rate*start)+i)%len(samples)]+=env*volume*(math.sin(phase)+.25*math.sin(phase*4)+.08*math.sin(phase*9.9))
    with wave.open(str(folder/(name+'.wav')),'wb') as w:
        w.setparams((1,2,rate,0,'NONE',''))
        w.writeframes(array.array('h',(int(22500*max(-1,min(1,x))) for x in samples)).tobytes())
notes=[]
for bar,root in enumerate([48,53,55,48,57,50,55,48]):
    for beat,offset in enumerate([12,16,19,24,19,16,24,19]):
        t=2*bar+beat*.25
        if beat in [0,3,6]:notes.append((t,root,.5,.57,0))
        if beat!=4:notes.append((t,root+offset-(1 if offset==16 and bar in (4,5) else 0),.39,.35,0))
render('theme',16,notes)
render('pick',.13,[(0,75,.12,.49,.05)])
render('step',.24,[(0,50,.14,.57,0),(.09,57,.14,.63,0)])
render('shell',.52,[(0,79,.38,.5,0),(.14,84,.34,.52,0)])
render('miss',.27,[(0,48,.25,.53,-.25)])
render('win',1,[(i*.13,n,.3,.52,0) for i,n in enumerate([62,66,69,74,78,81])])
