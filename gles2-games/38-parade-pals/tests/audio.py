"""Instrument responses in each of the five parade keys."""
import math,random,array,wave
from pathlib import Path
folder=Path('app/src/main/res/raw')
sr=22050
rng=random.Random(38)
def save(name,duration,notes,noise=0):
    data=[0.] * int(duration*sr)
    for start,key,length,amp in notes:
        f=440*2**((key-69)/12)
        for i in range(int(length*sr)):
            s=i/sr
            a=s*math.tau*f
            data[(i+int(start*sr))%len(data)] += amp*min(1,130*s)*(1-s/length)**2*(math.sin(a)+.24*math.sin(3*a)+.12*math.sin(5*a))
    prev=0
    for i in range(int(.087*sr)):
        n=rng.uniform(-1,1)
        t=i/(sr*.087)
        data[i]+=noise*(n-prev)*math.sin(math.pi*t)**2
        prev=n
    with wave.open(str(folder/(name+'.wav')),'w') as w:
        w.setparams((1,2,sr,0,'NONE',''))
        w.writeframes(array.array('h',(round(26000*max(-1,min(1,v))) for v in data)).tobytes())
for i,key in enumerate([60,65,62,67,64]):
    for j,offset in enumerate([0,4,7,12]):
        save(f'voice{i}{j}',.51,[(0,key+offset,.46,.5),(.03,key+offset+12,.33,.21)],.05 if j==1 else 0.)
save('cheer',1.14,[(i*.11,k,.46,.4) for i,k in enumerate([60,64,67,72,79,76,84])])
save('try_again',.32,[(0,62,.15,.3),(.12,60,.19,.28)])
save('wood',.25,[(0,72,.2,.34)],.12)
