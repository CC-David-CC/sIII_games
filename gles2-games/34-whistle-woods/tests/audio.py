"""Synthesize plucked music box, sliding boards, steam whistle and forest chirps."""
import math,random,array,wave
from pathlib import Path
folder=Path('app/src/main/res/raw')
sr=22050
rng=random.Random(34)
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
for i,(root,melody) in enumerate(((50,(74,78,81,78,76,74)),(43,(71,74,79,83,81,79)),(45,(76,81,76,73,74,76)),(50,(78,81,86,81,78,74)),(47,(71,74,78,81,78,74)),(43,(79,83,86,83,81,79)),(45,(73,76,81,85,81,76)),(50,(78,81,86,81,78,74)))):
    for j,n in enumerate(melody):
        t=i*2.1+j*.35
        notes.append((t,n,.51,.23))
        notes.append((t,root+(7 if j%3 else 0),.39,.34))
        if j%3:notes.append((t,root+12,.41,.16))
save('theme',16.8,notes)
save('move',.2,[(.01,53,.13,.44),(.075,61,.11,.36)],.12)
save('knock',.22,[(0,52,.15,.38),(.055,47,.16,.25)],.04)
save('tip',.39,[(0,74,.27,.48),(.08,81,.27,.42)])
save('whistle',1.01,[(t,k,d,.26) for k in (62,69,74) for t,d in ((0,.27),(.32,.68))],.035)
save('hello',.31,[(0,78,.11,.32),(.07,83,.13,.36),(.14,86,.16,.27)])
save('finish',1.25,[(i*.11,n,.43,.46) for i,n in enumerate((62,66,69,74,78,81,86))])
