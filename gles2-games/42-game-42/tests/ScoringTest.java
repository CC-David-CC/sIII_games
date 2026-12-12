package com.ksu.phonegames.game42;

import static java.lang.Math.*;

/** Isolated trigger probes. RecordEvents drives all 18 complete challenges and replays. */
public final class ScoringTest {
    static Pose pose(double x,double y,double z,double yaw){
        Pose p=new Pose();p.x=x;p.y=y;p.z=z;p.yaw=yaw;return p;
    }
    static Car sample(double x,double y,double z,double yaw,int deck){
        Car a=new Car(2);a.place(x,y,z,yaw);a.deck=deck;a.gas=.5;return a;
    }
    static void swept(){
        Race r=new Race(3,false);
        Car top=sample(0,7,-151,0,1);
        Pose approach=pose(0,7,-152,0);
        // Wrong order, spawn inside, backwards, wrong deck, wrong height, outside width.
        r.step(pose(-24,12,-280,0),sample(-24,12,-284,0,1));
        r.step(pose(0,7,-149.99,0),top);
        r.step(approach,sample(0,7,-148,PI,1));
        approach.z=-148;
        top.deck=0;r.step(approach,top);
        top.deck=1;top.y=approach.y=0;r.step(approach,top);
        top.y=approach.y=7;top.x=approach.x=7;r.step(approach,top);
        top.x=approach.x=0;top.airtime=.4;r.step(approach,top);
        assert r.index==0;
        top.airtime=0;top.x=8;top.z=-154; // Swept center lies inside, endpoint outside.
        r.step(approach,top);
        assert r.index==1 && r.splits[0]==r.time;
        r.step(approach,top);assert r.index==1;
        top.impact=2;r.step(approach,top);
        for(int i=0;i<44;i++)r.step(approach,top);
        assert r.penalty==30 && r.marks==1;
        top.impact=6;r.step(approach,top);
        assert r.penalty==150 && r.marks==2;
    }
    static void park(Race r,Car c,int ticks){
        Pose p=new Pose();p.capture(c);
        for(int i=0;i<ticks;i++)r.step(p,c);
    }
    static void parking(){
        Race r=new Race(1,false);
        r.step(pose(-128,0,45,0),sample(-124,0,45,PI/2,0));
        Car a=sample(-72,0,45,0,0);
        park(r,a,66);assert !r.done && r.hold==0; // Van overhangs the side lines.
        a.yaw=PI/2;a.x=-69;park(r,a,66);assert r.hold==0;
        a.x=-72;park(r,a,59);a.vx=.25;park(r,a,1);assert r.hold==0;
        a.vx=0;park(r,a,59);assert !r.done;park(r,a,1);assert r.done;
        r=new Race(2,false);r.index=r.size;
        a=sample(-7,0,27,-PI/2,0);
        park(r,a,61);assert !r.done;
        a.reverse=true;a.vx=.4;park(r,a,5);a.vx=0;park(r,a,61);
        assert !r.done && !r.backed;
        a.vx=.4;a.x=-9.90;r.step(pose(-9.92,0,27,-PI/2),a);
        a.vx=0;park(r,a,60);assert r.done;
    }
    static void branches(){
        Race r=new Race(5,false);
        r.step(pose(0,5.9,-120,0),sample(0,6.1,-121,0,1));
        r.step(pose(-24,12,-280,0),sample(-24,12,-284,0,1));
        r.step(pose(0,6.1,-121,0),sample(0,5.9,-120,PI,1));
        Car garage=sample(0,0,0,0,0);park(r,garage,61);
        assert r.index==1 && r.outbound==1 && r.inbound==1 && !r.done;
        r.step(pose(-129,6.1,-186,0),sample(-128,5.9,-186,PI/2,1));
        park(r,garage,60);
        assert r.done && r.inbound==3;
    }
    static void recovery(){
        Drive d=new Drive();
        for(int deck:new int[]{0,1}){
            d.start(0,0,7*deck,-150,deck==1?0:PI/2);
            d.race=new Race(3,false);
            d.player.place(0,7*(1-deck),-150,0);
            assert d.recover();
            assert d.race.practice && d.player.deck==deck && abs(d.player.y-7*deck)<.05;
            assert d.last[0].y==d.player.y;
            d.cars[1]=sample(0,7*deck,-150,0,deck);d.count=2;
            assert !d.recover();
        }
        d.event(1,0,false);
        Controls c=new Controls();c.gas=1;
        for(int i=0;i<50;i++)d.advance(c);
        assert d.race.armed;
        assert d.recover() && d.race.practice && !d.race.armed && d.race.index==0;
    }
    static void mismatch(){
        Drive d=new Drive();d.event(1,0,false);
        Tape t=new Tape(d);
        Controls c=new Controls();c.gas=1;
        for(int i=0;i<120;i++){t.add(d,c);d.advance(c);}
        t.init(d);
        for(int i=0;i<120;i++){t.read(d,i,c);if(i==30)c.gas=0;d.advance(c);}
        assert t.firstMismatch==60;
    }
    public static void main(String[] args){
        swept();parking();branches();recovery();mismatch();
        System.out.println("scoring,sweep=pass,parking=pass,branches=pass,recovery=pass,mismatch_tick=60");
    }
}
