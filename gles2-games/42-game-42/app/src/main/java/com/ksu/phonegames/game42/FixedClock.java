package com.ksu.phonegames.game42;

import static java.lang.Math.*;

/** Nanoseconds times 60 retain fractional ticks exactly. */
final class FixedClock {
    interface Step {void advance(Controls controls);}
    static final long ONE=1_000_000_000L;
    long epoch=-1,last,units,ticks,dropped,discardUnits;
    final long[] time=new long[256];
    final Controls[] commands=new Controls[256];
    final Controls active=new Controls();
    int read,write;
    FixedClock(){for(int i=0;i<commands.length;i++)commands[i]=new Controls();}
    void reset(){epoch=-1;read=write=0;units=0;active.clear();}
    void input(long ns,Controls state){
        if(write-read==256)read++;
        int i=write++&255;
        commands[i].copy(state);time[i]=ns;
    }
    void pump(long ns,Step step){
        if(epoch<0)epoch=last=ns;
        if(ns<=last)return;
        units+=(ns-last)*60;last=ns;
        if(units>=9*ONE){
            long lost=(units/ONE-8)*ONE;
            discardUnits+=lost;dropped=discardUnits/60;units-=lost;
        }
        while(units>=ONE){
            long end=ns-(units-ONE+59)/60; // floor the exact tick boundary
            while(read!=write&&time[read&255]<=end)active.copy(commands[read++&255]);
            // A recovery can reset the clock inside advance. Consume this tick first.
            units-=ONE;ticks++;step.advance(active);
        }
    }
    double alpha(){return units/(double)ONE;}
}
