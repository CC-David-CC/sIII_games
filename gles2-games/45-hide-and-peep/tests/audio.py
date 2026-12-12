"""Build the twelve puppet voices, music and interface sounds using no samples."""
from pathlib import Path
from math import sin, cos, exp, tau, pi
from array import array
from random import Random
import wave
import sys

ROOT = Path(__file__).resolve().parents[1]/'app/src/main/res/raw'
ROOT.mkdir(parents=True, exist_ok=True)
HZ=22050


def store(name, frames, volume=.67):
    peak=max(map(abs, frames))
    assert peak>0
    gain=32766*volume/peak
    data=array('h',(round(x*gain) for x in frames))
    if sys.byteorder=='big':
        data.byteswap()
    with wave.open(str(ROOT/(name+'.wav')),'wb') as f:
        f.setparams((1,2,HZ,0,'NONE','NONE'))
        f.writeframes(data.tobytes())


def voice(name, phrases, weights, vibrato=0, flutter=0, breath=0):
    rng=Random(131)
    out=[0.] * round(HZ*.81)
    for start,duration,lo,hi,bow,amp in phrases:
        phase=0
        for i in range(round(HZ*duration)):
            t=i/HZ
            u=t/duration
            f=lo+u*(hi-lo)+bow*sin(pi*u)+vibrato*sin(44*t)
            phase+=tau*f/HZ
            form=sum(level*sin(phase*(k+1)+.08*k) for k,level in enumerate(weights))
            env=sin(pi*u)**.48*min(1,t*88,(duration-t)*36)
            env*=1-flutter*(.5+.5*cos(tau*14*t))
            out[round(HZ*start)+i]+=env*amp*(form+breath*rng.uniform(-1,1))
    store(name,out)


# Every voice has its own pitch contour, harmonic envelope and syllable lengths.
voice('cow',[(0,.77,147,119,58,1)],[.42,.8,.47,.25,.12],4,.03,.015)
voice('dog',[(0,.2,380,167,156,1),(.33,.29,344,172,124,.81)],[.57,1,.8,.5,.26],13,.13,.21)
voice('sheep',[(0,.64,294,244,101,1)],[.5,.3,.84,1,.4,.5],38,.52,.09)
voice('chick',[(0,.1,1319,1650,316,1),(.16,.11,1400,1724,210,.98),(.38,.2,1602,1082,398,.9)],[1,.17],11)
voice('duck',[(0,.27,485,202,84,1),(.32,.34,418,231,92,.85)],[.13,.8,.29,1,.17,.32],12,.15,.17)
voice('frog',[(0,.3,126,97,95,1),(.48,.19,114,103,63,.78)],[.23,.47,1,.13,.61,.35],14,.75,.07)
voice('cricket',[(.064*i,.052,2210,2350,36,.8) for i in range(4)]+[(.4+.064*i,.052,2260,2380,45,1) for i in range(4)],[1,.32])
voice('bird',[(0,.22,820,1390,510,.93),(.23,.17,1401,905,126,1),(.44,.28,913,1520,339,.92)],[1,.105],48)
voice('owl',[(0,.21,455,391,60,.78),(.29,.48,368,287,66,1)],[1,.31,.13],4,.04,.005)
voice('cat',[(0,.68,383,389,351,1)],[.62,.46,.79,.25,.08],12,.07,.05)
voice('fox',[(0,.24,738,394,263,1),(.29,.18,842,467,102,.84),(.53,.25,874,437,170,.92)],[.48,1,.31,.35,.18],15,.2,.12)
voice('mouse',[(0,.13,1180,2060,263,1),(.22,.13,1575,1222,495,.9)],[1,.12,.15],75)
voice('leaf',[(0,.12,213,748,108,.74)],[1,.1],7,.03,.18)


def music(name, notes, length):
    out=[0.]*round(HZ*length)
    for start,f,duration,amp in notes:
        for i in range(round(HZ*duration)):
            t=i/HZ
            p=t*tau*f
            env=exp(-4*t/duration)*min(1,t*105,(duration-t)*85)
            out[(round(start*HZ)+i)%len(out)]+=env*amp*(sin(p)+.27*sin(2*p)+.14*sin(3.017*p))
    store(name,out,.44)


music('chord',[(i*.088,f,.56,.54) for i,f in enumerate([587,739,880,1174])],1)
song=[]
for i,base in enumerate([293.66,246.94,220,196,293.66,246.94,196,220]):
    song.append((i*2,base*.5,1.6,.5))
    for j,k in enumerate([1,1.5,2,1.5]):
        song.append((i*2+j*.5,base*k,.93,.34))
    song.append((i*2+1.25,base*2.5,.65,.16))
music('theme',song,16)
