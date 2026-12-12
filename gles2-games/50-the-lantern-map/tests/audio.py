"""Generate the lantern's tuned wood and glass notes with a soft, looping waltz."""
from math import exp, pi, sin
from pathlib import Path
from struct import pack
import wave

OUT = Path(__file__).resolve().parents[1] / "app/src/main/res/raw"
RATE = 22050
def make(name, melody, beat=.13, tail=.55, loop=False):
    size = round(RATE * (beat * len(melody) + (0 if loop else tail)))
    signal = [0.] * size
    for i, midi in enumerate(melody):
        if not midi:
            continue
        freq = 440 * 2 ** ((midi - 69) / 12)
        for n in range(int(tail * RATE)):
            t = n / RATE
            ph = 2 * pi * t * freq
            gain = min(1, 80*t) * exp(-5*t/tail) * min(1, 100*(tail-t))
            tone = sin(ph) + .22*sin(2.01*ph) + .11*sin(ph*3)*exp(-13*t)
            signal[(int(i * beat * RATE)+n) % size] += tone*gain
    with wave.open(str(OUT / (name + ".wav")), "wb") as f:
        f.setparams((1, 2, RATE, 0, "NONE", ""))
        f.writeframes(b"".join(pack("<h", int(x*12000)) for x in signal))

for tag, note in zip(("low","mid","high","soft"), [67,71,74,55]):
    make(tag, [note])
make("page",[62,67])
make("spark",[79,86,91],.08)
make("stamp",[67,71,74,79,0,78,79], .14,.87)
make("theme",[55,67,71,62,69,74,59,67,71,62,0,69,52,64,67,57,66,69,50,62,69,55,0,0],.4,1.16,True)
