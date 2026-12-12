"""Synthesize the original electro pinball theme and cabinet sounds."""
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
            samples[(int(rate*start)+i)%len(samples)]+=env*volume*(math.sin(phase)+.35*math.sin(phase*3)+.15*math.sin(phase*5))
    with wave.open(str(folder/(name+'.wav')),'wb') as w:
        w.setparams((1,2,rate,0,'NONE',''))
        w.writeframes(array.array('h',(int(22500*max(-1,min(1,x))) for x in samples)).tobytes())
notes=[]
for bar,root in enumerate([40,40,43,38,40,45,43,38]):
    for beat,offset in enumerate([12,19,24,27,31,24,19,15]):
        t=1.6*bar+.2*beat
        if beat%2==0:notes.append((t,root,.44,.53,0))
        notes.append((t,root+offset,.27,.23,.02))
render('theme',12.8,notes)
render('flip',.13,[(0,60,.1,.6,-.42),(0,72,.08,.25,-.2)])
render('catch_ball',.4,[(0,53,.25,.5,.26),(.13,72,.27,.4,.03)])
render('bump',.31,[(0,78,.29,.54,-.09),(0,85,.25,.34,-.04)])
render('gold',.69,[(i*.1,n,.31,.4,0) for i,n in enumerate([76,83,88,95])])
render('drain',.57,[(0,61,.56,.5,-.43),(.1,49,.41,.38,-.2)])
render('clear',1.1,[(i*.11,n,.38,.44,0) for i,n in enumerate([60,67,72,75,79,84,87])])
