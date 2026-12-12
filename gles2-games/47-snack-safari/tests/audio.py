"""Regenerate the original small percussive voices and looping accompaniment."""
from pathlib import Path
from math import pi, exp, sin, tanh
import struct
import wave

RATE = 22050
out = Path(__file__).resolve().parents[1] / 'app/src/main/res/raw'
out.mkdir(exist_ok=True)

def make(name, duration, notes):
    track = [0.] * round(RATE*duration)
    for start, key, length, gain, glide in notes:
        f = 440 * 2 ** ((key-69)/12)
        for i in range(round(length*RATE)):
            n = i + round(RATE*start)
            if n >= len(track):
                break
            x = i/RATE
            t = x/length
            phase = 2*pi*f*(x + glide*x*t*.5)
            env = min(1., x*180)*max(0., 1-t)**2 * exp(-1.6*t)
            track[n] += gain*env*(sin(phase)+.25*sin(2*phase)+.12*sin(3.01*phase))
    data = b''.join(struct.pack('<h',round(29000*tanh(s))) for s in track)
    with wave.open(str(out / (name+'.wav')), 'wb') as target:
        target.setparams((1, 2, RATE, 0, 'NONE', 'NONE'))
        target.writeframes(data)

voices = {"one":[[60,0.005],[72,-0.08]],"two":[[62,0.005],[74,-0.08]],"three":[[64,0.005],[76,-0.08]],"four":[[67,0.005],[79,-0.08]],"five":[[69,0.005],[81,-0.08]],"six":[[72,0.005],[84,-0.08]],"back":[[64,-0.02],[60,-0.12]],"hint":[[69,0.02],[67,-0.08]],"feast":[[67,0.01],[72,0.01],[76,0.02],[79,0.01],[84,0.02]]}
for name, motif in voices.items():
    make(name, .34+len(motif)*.098,
         [(i*.098, key, .31, .69, sweep) for i,(key,sweep) in enumerate(motif)])

melody = [[65,0,72,0,74,0,72],[70,0,77,0,74,72],[65,0,69,72,0,69,0,72],[60,0,67,0,64,0,67],[62,0,69,0,72,0,74],[65,69,0,72,0,69,0,65],[70,0,74,0,77,0,74],[60,0,67,0,72,0,65]]
notes = []
for bar, phrase in enumerate(melody):
    start = 2*bar
    notes.append((start,phrase[0]-24,1.45,.24,-.002))
    notes.append((start+1,phrase[0]-17,.86,.19,.003))
    for i, note in enumerate(phrase):
        if note:
            notes.append((start+i*.25,note,min(2-i*.25,.59),.19,.002))
make('theme',len(melody)*2,notes)
