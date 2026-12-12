"""Synthesize the original clock tower music box and bell cues."""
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
            env=min(t/.007,1)*(1-t/duration)**2
            samples[(int(rate*start)+i)%len(samples)]+=env*volume*(math.sin(phase)+.14*math.sin(phase*2)+.07*math.sin(phase*3))
    with wave.open(str(folder/(name+'.wav')),'wb') as w:
        w.setparams((1,2,rate,0,'NONE',''))
        w.writeframes(array.array('h',(int(22500*max(-1,min(1,x))) for x in samples)).tobytes())
notes=[]
for bar,root in enumerate([50,45,46,43,50,53,48,45]):
    for beat,delta in enumerate([0,19,24,31,26,19]):
        notes.append((3*bar+beat*.5,root+delta,1.3,.36 if beat else .55,0))
render('theme',24,notes)
render('step',.12,[(0,42,.115,.44,-.25)])
render('lock',.31,[(0,45,.16,.43,-.04),(.12,41,.17,.48,-.05)])
render('key',.84,[(0,74,.62,.43,0),(.16,81,.61,.48,0)])
render('crystal',.76,[(0,83,.55,.41,0),(.1,90,.56,.39,0),(.2,95,.51,.36,0)])
render('escape',1.42,[(i*.16,n,.57,.44,0) for i,n in enumerate([57,62,69,74,78,81])])
