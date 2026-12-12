package com.ksu.phonegames.top_down_space_shooter;

public class OrbitTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[]args){
        Orbit idle=new Orbit(1,false);
        idle.advance(35);
        check(idle.lost && !idle.won);
        Orbit test=new Orbit(4,false);
        test.advance(.6);
        test.lives=1;
        test.shield=0;
        test.drones[0].hp=1;
        Orbit.Body a=test.orbs[0],b=test.rays[0];
        a.live=b.live=true;
        a.x=test.x;a.y=Orbit.LINE;
        b.x=test.drones[0].x;b.y=test.drones[0].y;
        test.advance(.02);
        check(test.lost && !test.won);
        Orbit retry=new Orbit(0,false);
        retry.advance(40);
        check(!retry.won && retry.cleared<6);
        retry.next(2);
        check(retry.cleared==0 && retry.spawned==0);
        for(Orbit.Body[] group:new Orbit.Body[][]{retry.drones,retry.orbs,retry.rays,retry.stars})
            for(Orbit.Body item:group)check(!item.live);
        int wins=0;
        for(int rate=100;rate<270;rate+=10){
            Orbit o=new Orbit(0,false);
            double total=0;
            int level=0;
            for(;level<5;level++){
                o.next(level);
                for(int i=0;i<2400 && !o.lost && !o.won;i++){
                    double p=(i/30.*rate)%600;
                    o.steer(30+Math.abs(p-300));
                    o.advance(1./30);
                }
                total+=o.time;
                if(!o.won)break;
            }
            if(level==5)wins++;
            System.out.println(rate+" cleared="+level+" lives="+o.lives+" t="+total);
        }
        check(wins>=15);
    }
}
