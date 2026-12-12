"""Picnic polka and tiny parking sounds."""
import math,random,array,wave
from pathlib import Path
folder=Path('app/src/main/res/raw')
sr=22050
rng=random.Random(36)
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
for i,(root,melody) in enumerate(((48,(72,72,76,79)),(41,(77,76,74,72)),(43,(71,74,77,79)),(48,(76,74,72,67)),(45,(69,72,76,81)),(41,(79,77,76,72)),(43,(74,79,77,71)),(48,(72,76,79,84)))):
    for j,n in enumerate(melody):
        t=i*1.8+j*.45
        notes.append((t,n,.36,.27))
        notes.append((t,root+(7 if j%2 else 0),.39,.34))
        notes.append((t+.23,root+12,.2,.22))
        if j==1:notes.append((t+.23,n+4,.22,.13))
save('theme',14.4,notes)
save('roll',.24,[(.02,58,.14,.45),(.095,67,.14,.39)],.07)
save('stop',.21,[(0,50,.17,.31),(.07,43,.13,.28)],.11)
save('undo',.24,[(0,71,.16,.4),(.06,64,.16,.36)])
save('beep',.53,[(t,k,.21,.3) for k in (62,69,74) for t in (0,.26)])
save('tip',.33,[(0,76,.19,.37),(.09,83,.23,.29)])
save('cheer',1,[(i*.09,n,.38,.44) for i,n in enumerate((60,67,72,76,79,84))])
