"""Original six-key marimba, shell percussion, horn reed and tide loop."""
from pathlib import Path
from math import tau, sin, exp
import wave, random, array, sys

rate=22050
directory=Path(__file__).resolve().parents[1]/'app'/'src'/'main'/'res'/'raw'
directory.mkdir(parents=True,exist_ok=True)
scale=(0,2,4,7,9,12)
def write(name,span,sample,gain):
    data=array.array('h')
    for n in range(round(span*rate)):
        t=n/rate
        value=sample(t)*min(1,t*550,(span-t)*88)
        data.append(round(max(-30000,min(30000,value*gain))))
    if sys.byteorder!='little':
        data.byteswap()
    with wave.open(str(directory/(name+'.wav')),'wb') as w:
        w.setparams((1,2,rate,len(data),'NONE','none'))
        w.writeframes(data.tobytes())
def tone(i):
    rng=random.Random(490+i)
    key=i%6
    freq=261.625565*2**(scale[key]/12)
    def wave_at(t):
        a=tau*freq*t
        if i<6:
            return sin(2*a)*exp(-6*t)+.55*sin(a)*exp(-7*t)+.45*sin(4.02*a)*exp(-18*t)
        if i>=12:
            s=a+.15*sin(tau*5*t)+.25*exp(-26*t)
            return (sin(s)+.34*sin(2*s)+.2*sin(3*s)+.15*sin(4*s))*exp(-3.8*t)*min(1,t*95)
        noise=rng.random()*2-1
        if key==0:return (sin(tau*(93*t+2*(1-exp(-42*t))))+.22*noise*exp(-86*t))*exp(-12*t)
        if key==1:return (noise*.78+sin(tau*189*t)*.62)*exp(-15*t)
        if key==2:return (.6*noise+.2*sin(tau*3400*t)+.2*sin(tau*4701*t))*exp(-28*t)
        if key==3:return (sin(tau*209*t)+.35*sin(tau*347*t)) *exp(-11*t)
        if key==4:return noise*exp(-11*t)*(1 if t>.054 or int(t*124)%2==0 else .08)
        return (sin(tau*590*t)+.56*sin(tau*871*t))*exp(-14*t)
    write('note'+str(i),.52 if 6<=i<12 else .74,wave_at,11600)
for i in range(18):tone(i)
write('chime',.22,lambda t:sin(tau*1046.5*t)*exp(-20*t),9000)
write('bloom',.95,lambda t:sum(sin(tau*f*(t-d))*exp(-6*(t-d)) for f,d in
       [(392,0),(523.25,.1),(659.25,.2),(784,.3)] if t>=d),9100)
def surf(t):
    a=tau*t/16
    return (.65+.21*sin(3*a))*(sin(tau*130.8125*t)+.62*sin(tau*196*t+.28*sin(2*a)))+ \
        (.29+.23*sin(5*a))*sin(tau*329.625*t)+.25*sin(tau*523.25*t+.36*sin(4*a))
write('theme',16,surf,5300)
