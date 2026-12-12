"""A nocturne in six, wheel cadence, paper rustle and investigative cues."""
import math,random,array,wave
from pathlib import Path
folder=Path('app/src/main/res/raw')
sr=22050
rng=random.Random(33)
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
for i,(root,third,fifth,seventh) in enumerate(((45,48,52,55),(41,45,48,52),(43,47,50,53),(40,43,47,50),(38,41,45,48),(45,48,52,55),(41,45,48,52),(40,44,47,50))):
    for j,n in enumerate((root,fifth,third,seventh,fifth,third)):
        at=i*2.4+j*.4
        notes.append((at,n+12,.78,.18))
        notes.append((at,root-2,.13,.18))
        notes.append((at+.14,root,.12,.11))
        if j==0:notes.append((at,root,1.8,.32))
        if j in (0,3):notes.append((at,third+24 if j==0 else seventh+12,1.22,.18))
save('theme',19.2,notes)
save('paper',.16,[(0,60,.07,.16)],.125)
save('key',.18,[(0,53,.08,.46),(.04,62,.12,.36)],.09)
save('link',.51,[(0,69,.36,.44),(.09,76,.4,.32)])
save('doubt',.32,[(0,55,.29,.36),(.04,50,.22,.29)])
save('done',1.45,[(i*.16,n,.57,.46) for i,n in enumerate((57,64,69,72,76,81))])
save('train',.86,[(0,62,.72,.35),(.1,69,.74,.29),(.12,78,.71,.15)],.06)
