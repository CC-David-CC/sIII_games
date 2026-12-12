package com.ksu.phonegames.game42;

import static java.lang.Math.*;
import java.util.Arrays;

public final class AudioTest {
    static double rms(short[] pcm){
        double e=0;
        for(short s:pcm){assert abs(s)<30000;e+=(double)s*s;}
        return sqrt(e/pcm.length);
    }
    static double pitch(short[] pcm){
        int peak=0;double best=0;
        for(int hz=20;hz<170;hz++){
            double a=0,b=0;
            for(int i=0;i<pcm.length;i++){
                double w=i*(2*PI*hz/MotorVoice.RATE);
                a+=pcm[i]*sin(w);b+=pcm[i]*cos(w);
            }
            if(hypot(a,b)>best){best=hypot(a,b);peak=hz;}
        }
        return peak;
    }
    public static void main(String[] args){
        Car car=new Drive().player;
        MotorVoice a=new MotorVoice(),b=new MotorVoice();
        short[] p=new short[MotorVoice.RATE],q=new short[p.length];
        a.update(car);a.render(p);
        double idle=rms(p),low=pitch(p);
        car.vz=-6;car.gas=1;
        a.update(car);a.render(p);
        double full=rms(p),high=pitch(p);
        assert idle>200 && full>2*idle && low==32 && high>3*low;
        a=new MotorVoice();
        p=new short[368];q=new short[p.length];
        double hit=0;
        for(int i=0;i<30;i++){
            car.impact=i==0?14:0;a.update(car);a.render(p);
            car.impact=i<=14?14:0;b.update(car);b.render(q);
            if(i==0)hit=rms(p);
            assert Arrays.equals(p,q)==(i<14);
            if(i==14)assert rms(q)>2*rms(p);
        }
        assert hit>2*full;
        System.out.println("audio,idle_hz="+low+",drive_hz="+high+",idle_rms="+(int)idle+",drive_rms="+(int)full+",hit_rms="+(int)hit);
    }
}
