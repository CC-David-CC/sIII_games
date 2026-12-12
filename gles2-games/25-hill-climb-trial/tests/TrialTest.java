package com.ksu.phonegames.hill_climb;

import java.io.*;
import java.util.Random;
class TrialTest{
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static Trial copy(Trial t)throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        new ObjectOutputStream(bytes).writeObject(t);
        return (Trial)new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray())).readObject();
    }
    static Trial drive(int route,int style,int lag,boolean practice){
        Trial t=new Trial(route,practice);
        boolean gas=true;
        int reaction=0;
        double minGap=0;
        while(t.seconds()<50 && t.state<2){
            boolean want=style==0 || (style==1?t.vx<4:t.guide()!=2);
            if(want!=gas){
                if(reaction++>=lag){gas=want;reaction=0;}
            }else reaction=0;
            t.advance(.01667,gas,false);
            for(int i=-1;i<=1;i+=2)
                minGap=Math.min(minGap,t.separation(t.wheelX(i),t.wheelY(i),Trial.R));
            check(t.vx>=0 && t.y>=-.5 && Double.isFinite(t.angle));
        }
        check(minGap>-.004);
        return t;
    }
    public static void main(String[]args)throws Exception{
        for(int i=0;i<6;i++){
            Trial full=drive(i,0,0,false),slow=drive(i,1,0,false);
            check(full.state==(i==0?Trial.WIN:Trial.CRASH));
            check(slow.state==Trial.WIN && slow.biggest<.09);
            int wins=0;
            for(int lag=0;lag<=24;lag++){
                Trial t=drive(i,2,lag,false);
                if(lag==0){
                    check(t.state==Trial.WIN && t.seconds()<Trial.GOLD[i]);
                    check(t.jumps>0 && t.jumps==t.landings && t.contact==3);
                }
                if(t.state==Trial.WIN)wins++;
            }
            check(drive(i,2,14,true).state==Trial.WIN);
            System.out.println(Trial.ROUTES[i]+" passed "+wins+" / 25 response delays (0–400 ms)");
            check(wins>=22);
        }
        Trial a=new Trial(2,false);
        a.advance(.2,true,true);
        check(a.ticks==0);
        a.advance(4.8,true,false);
        Trial b=copy(a);
        a.advance(.8,false,false);
        for(int i=0;i<8;i++)b.advance(.1,false,false);
        check(Math.abs(a.x-b.x)<.10 && Math.abs(a.y-b.y)<.1);
        check(a.y<a.ground(70)+1 && a.flightTicks>0);
        a.advance(4,false,true);
        check(a.vx<.1 || a.state==Trial.CRASH);
        Random rng=new Random(25);
        for(int i=0;i<150;i++){
            Trial t=new Trial(i%6,false);
            for(int f=0;f<500 && t.state<2;f++){
                t.advance(.1,rng.nextInt(4)!=0,rng.nextInt(10)==0);
                check(Double.isFinite(t.y) && t.x>=2 && t.x<=t.finish+20);
            }
            check(t.state>=2);
        }
        System.out.println("150 mixed throttle and brake runs finished");
    }
}
