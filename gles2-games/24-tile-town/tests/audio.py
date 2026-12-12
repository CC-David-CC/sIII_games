"""Generate the construction sounds and town square theme."""
import math,random,array,wave
from pathlib import Path
folder=Path('app/src/main/res/raw')
sr=22050
rng=random.Random(24)
def save(name,duration,notes,noise=0):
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
        data[i]+=noise*(n-prev)*math.sin(math.pi*t)**2
        prev=n
    with wave.open(str(folder/(name+'.wav')),'w') as w:
        w.setparams((1,2,sr,0,'NONE',''))
        w.writeframes(array.array('h',(round(26000*max(-1,min(1,v))) for v in data)).tobytes())
notes=[]
for i,(root,third,fifth) in enumerate(((48,52,55),(45,48,52),(41,45,48),(43,47,50),(40,43,47),(45,48,52),(41,45,48),(43,47,50))):
    for j,n in enumerate((root,third,fifth,third,root,fifth)):
        t=i*1.8+j*.3
        notes.append((t,n+12,.53,.23))
        notes.append((t,root if j%3==0 else fifth,.24,.29))
        if j in (2,4):notes.append((t,n+19,.4,.15))
save('theme',14.4,notes)
save('build',.25,[(0,61,.15,.39),(.09,68,.14,.45)],.13)
save('undo',.24,[(0,69,.13,.44),(.08,62,.13,.46)])
save('coin',.46,[(0,83,.38,.34),(.11,88,.31,.27)])
save('end',.68,[(i*.1,n,.31,.4) for i,n in enumerate((55,52,48,43))])
save('error',.22,[(0,46,.19,.33),(.04,42,.16,.33)])
save('win',1.1,[(i*.1,n,.44,.52) for i,n in enumerate((60,64,67,72,76,79))])
