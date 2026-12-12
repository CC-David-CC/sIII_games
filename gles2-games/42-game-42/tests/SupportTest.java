package com.ksu.phonegames.game42;

import static java.lang.Math.*;
import java.util.Locale;

/** Suspension and stacked crossing tests. Uses the real city for both traversals. */
public final class SupportTest {
    private static double maxSettled,maxCompression;
    static void step(World w,Car[] cars){
        Car.step(w,cars,cars.length);
        for(Car c:cars){
            ImpactTest.healthy(c);
            for(int j=0;j<4;j++)if(c.supported[j]){
                World.Hit h=c.hits[j];
                assert abs(c.wy[j]-h.y-c.radius)<1e-6;
                assert abs(h.nx*h.nx+h.ny*h.ny+h.nz*h.nz-1)<1e-6;
                maxCompression=max(maxCompression,c.compression[j]);
                assert c.compression[j]<.119:"wheel stop "+c.compression[j]+" at "+c.x+", "+c.y+", "+c.z;
            }
        }
    }
    private static void stacked(World w,int model){
        Car high=new Car(model),low=new Car(2);
        Car[] both={high,low};
        high.place(0,7,-150,0);
        low.place(0,0,-150,PI/2);
        assert high.align(w)&&low.align(w)&&high.clear(w,both,2)&&low.clear(w,both,2);
        assert high.deck==1 && low.deck==0;
        high.brake=low.brake=1;
        for(int i=0;i<180;i++){
            step(w,both);
            assert high.contacts+low.contacts==0;
            assert high.deck==1 && low.deck==0;
            assert abs(high.y-7)<.001 && abs(low.y)<.001;
        }
        for(int sense:new int[]{1,-1}){
            low.place(-sense*18,0,-150,sense*PI/2);
            high.place(0,7,-150,0);
            high.brake=1;low.gas=1;
            int i=0;
            while(sense*low.x<18 && i++<600){
                step(w,both);
                assert low.contacts+high.contacts==0 && low.deck==0 && abs(low.y)<.005;
            }
            assert i<600;
            low.place(0,0,-150,PI/2);
            low.brake=1;
            high.place(0,sense>0?0:12,sense>0?-40:-248,sense>0?0:PI);
            high.gas=1;
            int crossing=0;
            i=0;
            while((sense>0?high.z> -248:high.z< -40) && i++<1500){
                step(w,both);
                assert high.contacts+low.contacts==0:"bridge contact "+high.z;
                assert abs(high.y-World.bridgeY(high.z))<.55:"support transfer "+high.y+" at "+high.z;
                if(abs(high.z+150)<6){
                    crossing++;
                    assert high.deck==1 && low.deck==0;
                }
            }
            assert crossing>12 && i<1500;
        }
    }
    private static void curbAndRoof(int model){
        World w=HandlingTest.field(0);
        w.road("curb",0,3,0,0,0,20,0,0,20,.11,-1,0,.11,-1);
        w.flat("walk",0,3,0,-15,20,-1,.11);
        Car c=new Car(model);Car[] cars={c};
        c.place(0,0,4,0);c.vz=-4;
        double roll=0;
        for(int i=0;i<200;i++){
            step(w,cars);
            roll=max(roll,abs(c.roll));
            assert c.contacts==0;
        }
        assert roll>.025 && c.hits[0].material==0 && c.hits[1].material==3;
        // One wheel pair beyond an unguarded edge has no traction.
        World ledge=new World(true);
        ledge.flat("shelf",0,0,0,-50,50,50,0);
        c.place(0,0,0,0);c.gas=1;
        step(ledge,cars);
        assert !c.supported[0] && c.supported[1] && !c.supported[2] && c.supported[3];
        double partial=c.speed();
        c.place(0,0,0,0);c.gas=1;
        step(HandlingTest.field(0),cars);
        assert partial>0 && partial<c.speed()*.6;
        World roof=HandlingTest.field(0);
        roof.box("ceiling",World.DECK,0,0,0,12,12,3,3.35);
        c.place(0,0,0,0);c.vy=11;
        boolean hit=false;
        for(int i=0;i<150;i++){
            step(roof,cars);
            if(c.contacts>0){assert c.normalY[0]==-1;hit=true;}
            assert c.y+c.height<=3.0001;
        }
        assert hit && abs(c.y)<.01;
    }
    private static void kicker(World city,int model){
        Car c=new Car(model);Car[] cars={c};
        c.place(148,0,-120,PI);c.vz=20;
        double flight=0,peak=0;
        int n=0;
        while(c.z< -55 && n++<300){
            step(city,cars);
            assert c.contacts==0 && c.speed()>15 && c.deck==0;
            flight=max(flight,c.airtime);peak=max(peak,c.y);
        }
        assert n<300 && peak>1.3 && flight>.5 && abs(c.y)<.01 && abs(c.vy)<.05;
        System.out.printf(Locale.ROOT,"jump,%d,seconds=%.4f,peak_m=%.4f,exit_m_s=%.4f%n",model,flight,peak,c.speed());
    }
    private static void landing(int model){
        Car c=new Car(model);Car[] cars={c};
        World w=HandlingTest.field(0);
        w.flat("ledge",1,0,-30,0,30,20,7);
        c.place(0,7,9,0);c.vz=-20;
        boolean air=false;
        for(int i=0;i<300;i++){
            step(w,cars);
            air|=c.airtime>.5;
            if(c.z>=4)assert c.deck==1;
            if(c.z< -34)assert c.deck==0;
        }
        assert air && c.deck==0 && abs(c.y)<.01;
        // Regression. The original spring integrator could sink through a
        // support surface before the dampers arrested a 2 m drop.
        for(double h:new double[]{.5,1,1.5,2,3,5,7,9}){
            c.place(0,h,-10,0);
            c.gas=1;c.steering=1;
            for(int i=0;i<210;i++){
                double previous=c.vy;
                step(w,cars);
                if(c.airtime>0 && c.y>.4){
                    assert abs(c.vy-previous+Car.G/60)<1e-7;
                    assert c.vx==0 && c.vz==0 && c.yawRate==0;
                }else{c.gas=0;c.steering=0;}
                assert c.y>=-.117;
            }
            maxSettled=max(maxSettled,abs(c.y)+abs(c.vy));
            assert maxSettled<.001;
        }
    }
    public static void main(String[] args){
        World city=new World();
        for(int model=0;model<3;model++){
            stacked(city,model);
            curbAndRoof(model);
            landing(model);
            kicker(city,model);
        }
        System.out.printf(Locale.ROOT,"support,bridge_traversals=12,vertical_drops=24,max_compression_m=%.6f,max_settled_y_plus_vy=%.8f%n",maxCompression,maxSettled);
    }
}
