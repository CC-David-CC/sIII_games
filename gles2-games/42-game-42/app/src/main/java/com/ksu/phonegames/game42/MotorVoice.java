package com.ksu.phonegames.game42;

import static java.lang.Math.*;

/** A mono procedural instrument. One producer (fixed-clock input) and one
 * PCM consumer. No game state is read or mutated on the sound thread. */
final class MotorVoice {
    static final int RATE=22050;
    private static final float[] WAVE=new float[2048];
    static { for(int i=0;i<WAVE.length;i++) WAVE[i]=(float)sin(i*PI/1024); }

    // Published by the simulation. An occasional one-chunk lag in another
    // envelope cannot tear a floating-point value or lose the impact trigger.
    private volatile float pitch=35,power=.08f,hiss,squeal,grit,reverse,scrape,hit;
    private volatile int trigger;
    private int gate,gear;
    private int played,noise=1103515245;
    private float crank,whine,skid,freq=35,level,wind,tires,stones,metal,rasp,bang;
    private float rough,low,tremor,growl;

    void update(Car car){
        double road=hypot(car.vx,car.vz),u=abs(car.speed());
        int wheels=0,loose=0,wet=0;
        for(int i=0;i<4;i++){
            if(!car.supported[i])continue;
            wheels++;
            if(car.hits[i].material==World.LOOSE)loose++;
            if(car.hits[i].material==World.DAMP)wet++;
        }
        // Hysteresis across ratio changes prevents a pitch wobble at cruise.
        if(car.reverse)gear=0;
        else if(gear<4 && u>8+gear*7)gear++;
        else if(gear>0 && u<6+(gear-1)*7)gear--;
        double note=car.model==0?32:car.model==1?41:26;
        pitch=(float)(note*(1+.28*car.gas)+u*10.5/(1+.70*gear));
        power=(float)((.053+.10*car.gas+min(.065,road*.004))*(car.model==2?1.13:1));
        reverse=car.reverse?(float)min(.04,u*.007):0;
        hiss=(float)(min(1,road/27)*(.032+.008*wet));
        grit=(float)(min(1,road/10)*.041*loose);
        squeal=(float)(car.slip*min(1,road/6)*.037*wheels*(1-.12*loose));
        scrape=car.contacts>0 && wheels>0?(float)min(.068,road*.005):0;
        if(gate>0)gate--;
        if(car.impact>1.1 && gate==0){
            hit=(float)min(.60,.07+.042*car.impact);
            trigger++;
            gate=14;
        }
    }

    private static float tone(float phase){
        return WAVE[(int)phase&2047];
    }

    // Harmonic exhaust, reverse gear, rubber chirp and three noise bands.
    void render(short[] pcm){
        int pulse=trigger;
        if(pulse!=played){bang=hit;played=pulse;}
        float target=pitch,loud=power,air=hiss,skidding=squeal,loose=grit,contact=scrape,back=reverse;
        for(int i=0;i<pcm.length;i++){
            freq+=.0009f*(target-freq);
            level+=.004f*(loud-level);
            wind+=.002f*(air-wind);
            tires+=.002f*(skidding-tires);
            stones+=.002f*(loose-stones);
            rasp+=.002f*(contact-rasp);
            metal+=.002f*(back-metal);
            noise=noise*1664525+1013904223;
            float n=noise*(1f/2147483648f);
            low+=.035f*(n-low);
            rough+=.37f*(n-rough);
            tremor+=.012f*(low-tremor);
            crank+=freq*(2048f/RATE)*(1+.055f*tremor);
            whine+=(390+freq*4)*(2048f/RATE);
            skid+=(870+1200*tires+280*low)*(2048f/RATE);
            if(crank>=2048)crank-=2048;
            if(whine>=2048)whine-=2048;
            if(skid>=2048)skid-=2048;
            float exhaust=tone(crank)*.39f+tone(crank*2)*.28f+tone(crank*4)*.22f+tone(crank*5)*.10f;
            float road=wind*rough+stones*(rough+n*.32f)+rasp*(n-rough);
            float tire=tires*(.41f*tone(skid)+.31f*tone(2*skid)+.35f*n);
            growl+=.018f*(bang-growl);
            float impact=bang*(rough+.33f*n)+growl*(.5f*tone(crank)+low);
            bang*=.99914f;
            if(bang<.00005f)bang=0;
            float mix=level*(exhaust+.19f*rough)+metal*tone(whine)+road+tire+impact;
            pcm[i]=(short)(30000*min(.999f,max(-.999f,mix)));
        }
    }
}
