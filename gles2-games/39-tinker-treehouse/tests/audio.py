"""A lilting acorn waltz, wooden rollers and a clock spring."""
import math,random,array,wave
from pathlib import Path
folder=Path('app/src/main/res/raw')
sr=22050
rng=random.Random(39)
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
notes=[]
for i,(root,melody) in enumerate(((48,[76,79,84]),(53,[81,77,76]),(55,[74,76,79]),(48,[76,72,67]),
                                (45,[69,72,76]),(50,[77,76,74]),(43,[71,74,79]),(48,[72,67,72]))):
    for beat,pitch in enumerate(melody):
        t=1.8*i+.6*beat
        notes.append((t,pitch,.68,.19))
        notes.append((t,root+(0 if beat==0 else 7),.62,.42 if beat==0 else .22))
        if i%2==0:notes.append((t+.3,pitch+3,.26,.1))
save('theme',14.4,notes)
save('place',.18,[(0,61,.14,.52),(.035,68,.12,.29)],.15)
save('roll',.27,[(0,54,.13,.33),(.11,57,.13,.33)],.14)
save('boing',.45,[(i*.028,50+i*3,.18,.33) for i in range(10)])
save('fork',.4,[(0,72,.25,.4),(.08,76,.25,.4),(.14,79,.25,.34)])
save('light',.53,[(0,83,.44,.46),(.1,90,.4,.35)])
save('win',1.27,[(i*.12,n,.51,.39) for i,n in enumerate([67,72,76,79,84,79,84])])
save('stop',.4,[(0,67,.3,.36),(.11,62,.25,.35)])
