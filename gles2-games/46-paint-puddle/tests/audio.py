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

voices = {"tap":[[76,0.1]],"draw":[[72,-0.47],[74,0.1]],"wipe":[[65,-0.34],[55,-0.2]],"drop":[[57,0.67],[72,0.24]],"stamp":[[64,0.08],[76,0.12]],"tada":[[72,0.01],[76,-0.02],[79,0.04],[84,0.01]]}
for name, motif in voices.items():
    make(name, .34+len(motif)*.098,
         [(i*.098, key, .31, .69, sweep) for i,(key,sweep) in enumerate(motif)])

melody = [[72,0,76,0,79,0,74],[69,72,0,76,0,72],[65,0,69,0,72,0,77],[67,0,71,0,74],[72,76,79,0,84,0,79],[69,0,72,76,0,72],[65,0,69,0,72,74,72],[67,0,74,0,72]]
notes = []
for bar, phrase in enumerate(melody):
    start = 2*bar
    notes.append((start,phrase[0]-24,1.45,.24,-.002))
    notes.append((start+1,phrase[0]-17,.86,.19,.003))
    for i, note in enumerate(phrase):
        if note:
            notes.append((start+i*.25,note,min(2-i*.25,.59),.19,.002))
make('theme',len(melody)*2,notes)
