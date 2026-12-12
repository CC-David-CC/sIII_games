"""Synthesize original wooden percussion, reed melody and marsh sound effects."""
import math,random,array,wave
from pathlib import Path
folder=Path('app/src/main/res/raw')
sr=22050
rng=random.Random(15)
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
for i,(root,melody) in enumerate(((50,(74,76,78,81)),(43,(79,78,74,71)),(47,(74,78,81,83)),(45,(81,76,73,69)))):
    for j,n in enumerate(melody):
        at=i*3+j*.75
        notes.append((at,root,.69,.35))
        notes.append((at+.25,n,.48,.26))
        notes.append((at+.5,root+19,.23,.22))
        if j%2:notes.append((at,n-12,.46,.32))
save('theme',12,notes)
save('hop',.16,[(0,62,.09,.52),(.045,69,.105,.4)])
save('raft',.21,[(0,53,.17,.31),(.05,58,.11,.35)],.075)
save('bank',.31,[(0,74,.14,.37),(.09,78,.2,.31)])
save('clear',1,[(i*.11,n,.31,.51) for i,n in enumerate((62,66,69,74,76,81))])
save('bump',.51,[(i*.08,n,.24,.39) for i,n in enumerate((54,52,47,42))],.17)
save('splash',.53,[(i*.057,n,.2,.31) for i,n in enumerate((78,62,70,51,62,48))],.29)
