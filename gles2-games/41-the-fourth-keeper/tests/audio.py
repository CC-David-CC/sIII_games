"""Generate Game 41's original keeper voices, storm loop and mechanism sounds."""
from array import array
from math import exp, pi, sin
from pathlib import Path
from random import Random
import sys
import wave

RATE = 22050
TURN = 2 * pi
ROOT = Path(__file__).resolve().parents[1] / "app/src/main/res/raw"
ROOT.mkdir(parents=True, exist_ok=True)
rng = Random(41419)


def write(name, samples, peak):
    scale = peak * 32767 / max(map(abs, samples))
    pcm = array("h", (round(scale * v) for v in samples))
    if sys.byteorder != "little":
        pcm.byteswap()
    with wave.open(str(ROOT / (name + ".wav")), "wb") as f:
        f.setparams((1, 2, RATE, 0, "NONE", "PCM"))
        f.writeframes(pcm.tobytes())


def blank(sec):
    return [0.0] * round(sec * RATE)


def bell(out, offset, duration, hz, gain, ratio=2.01, pitch=0.0, attack=.012):
    start = round(offset * RATE)
    for i in range(min(round(duration * RATE), len(out) - start)):
        t = i / RATE
        a = TURN * (hz * t + pitch * t * t / 2)
        amp = min(1.0, t / attack, (duration - t) / attack) * exp(-4.6 * t / duration)
        out[start + i] += gain * amp * (sin(a) + .25 * sin(ratio * a) + .11 * sin(a * 3))


# A lantern, two struck lengths of brass, and a glass rim spell D add9.
notes = (587.3295, 440.0, 739.989, 659.255)
for index, freq in enumerate(notes):
    out = blank(.86)
    bell(out, 0, .81, freq, 1, (2.002, 2.71, 3.11, 2.04)[index])
    bell(out, .017, .83, freq / 2, .42, 1.992)
    write("note" + str(index), out, .42)

out = blank(.89)
for i, n in enumerate((3, 2, 1, 0)):
    bell(out, .11 * i, .54, notes[n], .8)
write("rewind", out, .43)

out = blank(1.7)
for i, freq in enumerate((293.6648, 440, 587.3295, 739.989, 880, 1174.659)):
    bell(out, .087 * i, 1.15, freq, .74, 2.006, attack=.023)
write("resolve", out, .64)

out = blank(2.7)
for i in range(len(out)):
    t = i / RATE
    gain = min(1, t / .18, (2.7 - t) / 1.4) ** 1.4
    a = TURN * (146.8324 * t + .07 * sin(9 * t) + .2 * exp(-10 * t))
    out[i] = gain * (sin(a) + .6 * sin(2 * a) + .25 * sin(3 * a)
                     + .3 * sin(a * 1.498) + .06 * sin(a * 5))
write("harbor", out, .62)

for name, hz, cycles, length in (("tick", 1820, 1, .065), ("clutch", 440, 3, .31),
                                  ("latch", 980, 2, .21), ("wheel", 660, 1, .13)):
    out = blank(length)
    for i in range(cycles):
        bell(out, i * length / cycles, length / cycles, hz + 48 * i, .6, 3.24, -920, .0014)
    for i in range(len(out)):
        out[i] += .36 * rng.uniform(-1, 1) * exp(-130 * ((i / RATE) % (length / cycles)))
    write(name, out, .36)

out = blank(8)
air = water = 0
for i in range(len(out)):
    t = i / RATE
    air = .71 * air + .29 * rng.uniform(-1, 1)
    water = .983 * water + .017 * rng.uniform(-1, 1)
    out[i] = (.62 + .14 * sin(TURN * t / 4) + .07 * sin(TURN * t / 8)) * air + water
for i in range(360):
    bell(out, rng.uniform(0, 7.9), .087, rng.uniform(780, 2500), rng.uniform(.023, .19), 2.64, 1800, .001)
for i in range(180):
    out[i] *= i / 180
    out[-1 - i] *= i / 180
write("weather", out, .37)
