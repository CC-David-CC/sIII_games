"""Toy wood, a steam whistle, buoy bells and a soft harbour waltz, no external samples."""
from pathlib import Path
from math import sin, tau, exp
from array import array
import sys
import wave

RATE = 22050
OUT = Path(__file__).resolve().parents[1] / 'app/src/main/res/raw'
OUT.mkdir(parents=True, exist_ok=True)


def emit(name, length, notes):
    buf = [0.] * round(length * RATE)
    for start, freq, dur, vol, voice in notes:
        for i in range(round(dur * RATE)):
            t = i / RATE
            phase = tau * freq * t
            if voice == 'glass':
                v = (sin(phase) + .24 * sin(phase * 2.71)) * exp(-5*t/dur)
            elif voice == 'steam':
                v = sin(phase + .9*sin(22*t) - 3*sin(9*t)) * .6
            elif voice == 'drop':
                v = sin(phase*(1+.8*t/dur)) * exp(-4*t/dur)
            else:
                v = sin(phase) * exp(-3*t/dur) + .32 * sin(2*phase) * exp(-7*t/dur)
            buf[(round(start*RATE)+i) % len(buf)] += v * vol * min(1, t*120, (dur-t)*45)
    pcm = array('h', (int(22000 * max(-1,min(1,v))) for v in buf))
    if sys.byteorder=='big':
        pcm.byteswap()
    with wave.open(str(OUT/(name+'.wav')),'wb') as w:
        w.setparams((1,2,RATE,0,'NONE','NONE'))
        w.writeframes(pcm.tobytes())


emit('pop', .17, [(0, 405,.15,.86,'drop')])
emit('water',.43, [(0,313,.19,.74,'drop'),(.13,213,.28,.68,'drop')])
emit('bell',.69, [(0,698,.51,.79,'glass'),(.087,1047,.58,.53,'glass')])
emit('cheer',1.2, [(i*.13,f,.56,.64,'glass') for i,f in enumerate([523,659,784,1047,1319])])
emit('whistle',.75, [(t,f,d,.53,'steam') for t,d in [(0,.18),(.25,.46)] for f in (415,523)])
song=[]
for i,root in enumerate([261.63,196,220,174.61,261.63,220,196,261.63]):
    for j,r in enumerate((1,1.5,2,2.5,3,2)):
        song.append((i*2+j/3,root*r,.53,.31,'wood'))
    song.append((i*2,root*.5,1.4,.32,'wood'))
    song.append((i*2+1.34,root*4,.62,.1,'glass'))
emit('theme',16,song)
