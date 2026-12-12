"""Write original card, draw, error and scoring cues plus the lounge loop."""
import math,random,array,wave
from pathlib import Path
folder=Path('app/src/main/res/raw')
sr=22050
rng=random.Random(115)
def save(name,duration,notes,paper=0):
    data=[0.] * int(duration*sr)
    for start,key,length,amp in notes:
        f=440*2**((key-69)/12)
        for i in range(int(length*sr)):
            s=i/sr
            a=s*math.tau*f
            data[(i+int(start*sr))%len(data)] += amp*min(1,130*s)*(1-s/length)**2*(math.sin(a)+.16*math.sin(2*a)+.08*math.sin(3*a))
    prev=0
    for i in range(int(.087*sr)):
        n=rng.uniform(-1,1)
        t=i/(sr*.087)
        data[i]+=paper*(n-prev)*math.sin(math.pi*t)**2
        prev=n
    with wave.open(str(folder/(name+'.wav')),'w') as w:
        w.setparams((1,2,sr,0,'NONE',''))
        w.writeframes(array.array('h',(round(26000*max(-1,min(1,v))) for v in data)).tobytes())
notes=[]
for i,(root,third,fifth,seventh) in enumerate(((48,52,55,59),(45,48,52,55),(50,53,57,60),(43,47,50,53),(48,52,55,59),(53,57,60,64),(50,53,57,60),(43,47,50,53))):
    for j,n in enumerate((root,third,fifth,seventh,third,seventh,fifth,third)):
        at=i*2+j*.25
        notes.append((at,n+12,.44,.34))
        if j%4==0:notes.append((at,root,.75,.38))
        if j in (2,5):notes.append((at,fifth+19,.57,.11))
save('theme',16,notes)
save('place',.21,[(.02,71,.17,.58)],.18)
save('draw',.27,[(.02,54,.15,.43),(.105,61,.11,.35)],.25)
save('blocked',.21,[(0,49,.17,.36),(.02,44,.17,.35)])
save('clear',.95,[(i*.11,n,.34,.58) for i,n in enumerate((60,64,67,71,74,79))])
save('stuck',.65,[(i*.13,n,.25,.36) for i,n in enumerate((57,53,48))])
save('undo',.22,[(0,76,.12,.4),(.08,68,.11,.4)],.1)
