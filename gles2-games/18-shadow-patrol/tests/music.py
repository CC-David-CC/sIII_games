"""Synthesize the original nighttime gallery theme and soft chime kit."""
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
for bar,root in enumerate([45,41,43,40,45,50,41,40]):
    for beat,delta in enumerate([19,12,24,15,10,19,24,31]):
        pitch=root+delta
        notes.append((2.5*bar+.3125*beat,pitch,.49,.22,0))
        if beat in (0,3,5):notes.append((2.5*bar+.3125*beat,root+7*(beat==3),.84,.41,0))
render('theme',20,notes)
render('foot',.13,[(0,58,.11,.51,-.15)])
render('wait',.22,[(0,73,.20,.45,-.03)])
render('seal',.44,[(0,76,.24,.49,0),(.13,83,.29,.48,0)])
render('danger',.60,[(0,59,.31,.44,-.16),(.23,54,.35,.59,-.17)])
render('escape',.93,[(i*.12,n,.35,.50,0) for i,n in enumerate([57,64,72,76,79])])
