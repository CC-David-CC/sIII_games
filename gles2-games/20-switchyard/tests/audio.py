"""Write station bells, whistle, lever clicks and a rail rhythm."""
import math,random,array,wave
from pathlib import Path
folder=Path('app/src/main/res/raw')
sr=22050
rng=random.Random(20)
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
for i,root in enumerate((43,48,45,50,43,52,45,50)):
    for j,tone in enumerate((0,12,7,16,0,7,12,19)):
        at=2*i+j*.25
        notes.append((at,root+tone,.36,.27))
        if j%2==0:notes.append((at,root+7,.3,.19))
        if j in (1,3,6):notes.append((at,root+24,.23,.15))
save('theme',16,notes)
save('lever',.13,[(0,55,.07,.46),(.035,64,.09,.57)],.13)
save('lock',.24,[(0,45,.2,.47),(.09,46,.12,.45)])
save('depart',.56,[(0,69,.51,.38),(.045,76,.51,.31)],.04)
save('bell',.47,[(0,79,.46,.44),(.08,86,.31,.23)])
save('clear',1,[(i*.12,n,.35,.5) for i,n in enumerate((55,62,67,71,74,79))])
save('halt',.69,[(i*.12,n,.31,.47) for i,n in enumerate((57,53,50,45))])
