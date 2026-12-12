"""Original music box, pizzicato and wood-block sounds. Standard Python only."""
import math, pathlib, random, wave, array, sys
out=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/res/raw'
out.mkdir(parents=True, exist_ok=True)
rate=22050
def song(name, keys, beat, timbre=0):
    rng=random.Random(481)
    data=array.array('h')
    for i in range(round(rate*len(keys)*beat)):
        k=int(i/(rate*beat))
        t=i/rate-k*beat
        f=440*2**((keys[k]-69)/12)
        a=math.tau*t*f
        x=math.sin(a)+.32*math.sin(2.01*a)+.16*math.sin(3*a)
        if timbre==1:x+=.19*rng.uniform(-1,1)+.3*math.sin(5*a)
        if timbre==2:x+=.39*math.sin(.5*a)
        v=x*min(1,230*t)*math.exp(-4*t/beat)*min(1,(beat-t)*110)
        data.append(round(v*10500))
    if sys.byteorder!='little':data.byteswap()
    with wave.open(str(out/(name+'.wav')),'wb') as w:
        w.setparams((1,2,rate,len(data),'NONE','not compressed'))
        w.writeframes(data.tobytes())
song('theme',[60,67,72,76,74,67,69,67,57,64,69,76,72,69,67,64,53,60,65,69,72,69,65,60,55,62,67,71,74,67,64,62],.29,2)
song('snap',[78,84],.048,1)
song('start',[60,64,67,72],.104)
song('hop',[72,76,81],.067)
song('gold',[84,91],.125)
song('pit',[64,60,55],.127,2)
song('pass',[79,84],.09)
song('home',[60,67,72,76,79,84],.158,2)
