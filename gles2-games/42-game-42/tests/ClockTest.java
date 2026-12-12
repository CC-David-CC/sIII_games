package com.ksu.phonegames.game42;

import static java.lang.Math.*;

public final class ClockTest {
    static final long SECOND=1_000_000_000L;
    static final int TICKS=1200;
    static void schedule(int hz,long[] expected){
        Drive d=new Drive();d.event(6,0,false);
        FixedClock clock=d.clock;
        Controls command=new Controls();
        FixedClock.Step step=c->{
            int tick=(int)d.ticks;
            d.advance(c);
            assert d.ticks==tick+1;
            long h=Tape.hash(d);
            if(hz==60)expected[tick]=h;
            else assert h==expected[tick]:"diverged schedule="+hz+" tick="+tick;
        };
        clock.pump(0,step);
        long now=0,next=0;
        int[] irregular={8,87,33,41,11,23,123,4};
        for(int frame=1;now<20*SECOND;frame++){
            now=min(20*SECOND,hz==0?now+irregular[frame%8]*1_000_000L:frame*SECOND/hz);
            while(next<=now){
                double t=next/1e9;
                command.set(.4*sin(t),.65+.3*cos(t),sin(t*2)>.88?.7:0,t>11&&t<12?.65:0,false,t>15);
                clock.input(next,command);
                next+=28_117_421;
            }
            command.clear(); // Must retain a copy of the sampled event.
            clock.pump(now,step);
            assert clock.alpha()>=0 && clock.alpha()<1;
        }
        assert d.ticks==TICKS && clock.dropped==0 && !d.race.practice;
    }
    static void boundaries(){
        FixedClock clock=new FixedClock();
        Controls c=new Controls();
        int[] seen={0};
        FixedClock.Step step=v->{int t=++seen[0];assert v.gas==t*.25;};
        clock.pump(0,step);
        c.gas=.25;clock.input(16666666,c);
        c.gas=.50;clock.input(16666667,c);
        c.gas=.75;clock.input(50000000,c);
        clock.pump(50000000,step);
        clock.pump(3,step);
        assert seen[0]==3 && clock.units==0;
        clock.pump(100000000,v->clock.reset());
        assert clock.units==0 && clock.ticks==4 && clock.epoch<0;
    }
    static void stall(){
        Drive d=new Drive();d.event(1,0,false);
        Controls c=new Controls();c.gas=1;
        d.clock.input(0,c);
        d.pump(0);d.pump(SECOND/10);
        assert d.ticks==6 && d.race.time==6;
        d.pump(21*SECOND/10);
        assert d.ticks==14 && d.clock.dropped==112*SECOND/60 && d.race.practice;
        long hash=Tape.hash(d);
        d.page(1);d.pump(30*SECOND);d.page(0);d.pump(40*SECOND);
        assert Tape.hash(d)==hash && d.clock.alpha()==0;
        d.pump(40*SECOND+SECOND/20);
        assert d.ticks==17 && d.player.gas==0;
    }
    public static void main(String[] args){
        boundaries();stall();
        long[] reference=new long[TICKS];
        for(int hz:new int[]{60,30,20,0})schedule(hz,reference);
        System.out.println("clock,schedules=4,ticks_each="+TICKS+",hash_mismatches=0,stall_dropped_ticks=112");
    }
}
