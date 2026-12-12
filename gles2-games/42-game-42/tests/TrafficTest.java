package com.ksu.phonegames.game42;

import static java.lang.Math.*;

public final class TrafficTest {
    static void parked(int seed){
        Drive d=new Drive();d.garage(seed%3);d.traffic(seed);
        Controls input=new Controls();input.brake=1;
        double[] travel=new double[9];
        int waiting=0;
        for(int t=0;t<180*60;t++){
            d.advance(input);
            assert d.count==9;
            for(int i=0;i<9;i++){
                Car c=d.cars[i];
                assert c.contacts==0&&c.exhaustions==0:"seed "+seed+" driver "+i+" tick "+t;
                travel[i]+=hypot(c.vx,c.vz)/60;
            }
            if(d.queue>0)waiting++;
        }
        assert travel[0]<.01;
        double shortest=Double.MAX_VALUE;
        for(int i=1;i<9;i++)shortest=min(shortest,travel[i]);
        assert shortest>1000;
        System.out.println("traffic,seed="+seed+",s=180,contacts=0,shortest_m="+(int)shortest+",queue_ticks="+waiting);
    }
    static void queue(){
        Drive d=new Drive();d.start(0,35,0,-52.55,-PI/2);d.traffic(42);
        Controls input=new Controls();
        int held=0,cleared=0;
        for(int t=0;t<57*60;t++){
            boolean block=t<46*60;
            input.gas=block?0:max(0,min(1,.08+.6*(9-d.player.speed())));
            input.brake=block?1:0;
            d.advance(input);
            for(Car c:d.cars)assert c.contacts==0:"queue contact at "+t;
            if(block&&d.queue>=2)held++;
            if(!block&&d.queue==0)cleared++;
        }
        assert held>600 && cleared>300 && d.queue==0;
        for(int i:new int[]{2,4,6})assert d.cars[i].x<0 && d.cars[i].speed()>5:"car "+i+" "+d.cars[i].x+" v="+d.cars[i].speed();
        System.out.println("queue,ticks_two_or_more="+held+",ticks_clear_after_release="+cleared);
    }
    static void layers(){
        Drive d=new Drive();d.traffic(42);
        Car a=d.cars[1];
        double x=a.x+5*sin(a.yaw),z=a.z-5*cos(a.yaw);
        for(int gap:new int[]{0,7,-7,0}){
            d.player.place(x,a.y+gap,z,a.yaw);
            d.drivers[1].tick(d.cars,2,1);
            assert d.drivers[1].waiting==(gap==0);
            assert (a.brake>.5)==(gap==0);
        }
    }
    public static void main(String[] args){
        layers();queue();
        for(int seed=0;seed<(args.length==0?0:Integer.parseInt(args[0]));seed++)parked(seed);
        if(args.length==0){parked(42);parked(64);}
    }
}
