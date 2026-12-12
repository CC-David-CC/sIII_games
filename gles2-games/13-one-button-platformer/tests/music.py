"""Synthesize the original sixteenth-note mountain theme and soft chime kit."""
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
for bar,root in enumerate([50,45,47,43,50,54,55,45]):
    for beat,delta in enumerate(([12,19,16,24,19,26,24,19],[19,12,24,19,16,19,24,31])[bar%2]):
        pitch=root+delta-(1 if root in (47,54) and delta==16 else 0)
        notes.append((2*bar+beat*.25,pitch,.34,.35,0))
        if beat%2==0:notes.append((2*bar+.25*beat,root-12+(7 if beat==4 else 0),.52,.46,0))
render('theme',16,notes)
render('hop',.15,[(0,65,.14,.6,.47)])
render('spring',.32,[(0,56,.25,.72,1.3),(.09,71,.23,.36,.27)])
render('step',.10,[(0,51,.09,.46,-.25)])
render('sun',.34,[(0,83,.21,.39,0),(.08,90,.25,.43,0)])
render('fall',.55,[(0,64,.54,.62,-.34)])
render('flag',.85,[(i*.105,n,.31,.51,0) for i,n in enumerate([62,66,69,74,78,81])])
