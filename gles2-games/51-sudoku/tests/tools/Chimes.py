"""Generate the original short wooden bell sounds with Python's standard library."""
import wave, math, struct
from pathlib import Path
root=Path('app/src/main/res/raw')
def cue(name,hz,duration,delay):
    data=[]
    for i in range(int(duration*22050)):
        t=i/22050
        v=0
        for j,f in enumerate(hz):
            a=t-j*delay
            if a<0:continue
            phase=2*math.pi*a*f
            v+=(math.sin(phase)+.23*math.sin(phase*2.01)+.12*math.sin(phase*3.97))*min(1,a*300)*math.exp(-10*a)
        data.append(int(8400*v*min(1,(duration-t)*50)))
    with wave.open(str(root/(name+'.wav')),'wb') as out:
        out.setparams((1,2,22050,0,'NONE',''))
        out.writeframes(struct.pack('<%dh'%len(data),*data))
cue('ink',[523.25],.20,0)
cue('paper',[349.23],.11,0)
cue('bell',[659.25,880],.44,.085)
cue('finish',[523.25,659.25,783.99,1046.5],.98,.142)
