package com.ksu.phonegames.game42;

import java.util.Locale;
import static java.lang.Math.*;

public final class ImpactTest {
    private static int thinTrials;
    private static double peakOverlap,peakGain,stoppedJitter;
    static final double FAST=48;   // 172.8 km/h, above the flat top speeds
    private static double halfZ(Car c){
        return .5*(abs(cos(c.yaw))*c.length+abs(sin(c.yaw))*c.width);
    }
    private static double halfX(Car c){
        return .5*(abs(sin(c.yaw))*c.length+abs(cos(c.yaw))*c.width);
    }
    private static boolean outside(Car c,double northFace){
        double penetration=halfZ(c)+northFace-c.z;
        peakOverlap=max(peakOverlap,penetration);
        return penetration<=.002;
    }
    static void healthy(Car c){
        assert Double.isFinite(c.x+c.y+c.z+c.vx+c.vy+c.vz+c.yaw+c.roll+c.pitch+c.yawRate):"nonfinite";
        assert c.exhaustions==0:"solver exceeded budget at "+c.x+", "+c.y+", "+c.z;
    }
    private static double energy(Car c){
        return c.mass*(c.vx*c.vx+c.vz*c.vz)*.5+.5*c.yawRate*c.yawRate/c.invI;
    }
    private static World grade(double slope){
        World w=new World(true);
        w.road("grade",0,0,-120,-120*slope,-120,120,-120*slope,-120,
               120,120*slope,120,-120,120*slope,120);
        return w;
    }
    private static void barrier(int model){
        Car c=new Car(model);Car[] cars={c};
        for(double grade:new double[]{0,.155}){
            World w=grade(grade);
            w.box("thin wall",World.WALL,0,0,0,180,.1,-1,3);
            for(int sense:new int[]{1,-1})for(double angle:new double[]{0,.42,-.42,1.32,-1.32}){
                for(int k=0;k<41;k++){
                    double phase=(.15+k)/41;
                    c.place(0,0,0,angle+(sense<0?PI:0));
                    c.z=halfZ(c)+.05+FAST*Car.DT*phase;
                    c.y=c.z*grade;
                    assert c.align(w);
                    c.vx=sin(angle)*FAST;c.vz=-cos(angle)*FAST;c.vy=grade*c.vz;
                    c.reverse=sense==-1;
                    double before=energy(c),peak=before;
                    boolean hit=false;
                    for(int i=0;i<30;i++){
                        Car.step(w,cars,1);
                        healthy(c);
                        peak=max(peak,energy(c));
                        hit|=c.contacts>0;
                        assert outside(c,.05):"wall passed, angle "+angle+" phase "+k+" model "+model;
                    }
                    assert hit:"wall missed";
                    // Potential drop down grade can add a little kinetic energy.
                    assert peak<=before*(grade==0?1.0001:1.04);
                    if(grade==0)peakGain=max(peakGain,peak-before);
                    thinTrials++;
                }
            }
        }
        // Negative control. A synthetic tunneling endpoint must fail the same test.
        c.place(0,0,-4,0);
        double realPeak=peakOverlap;
        assert !outside(c,.05);
        peakOverlap=realPeak;
        World w=grade(0);
        w.box("turn wall",World.WALL,0,0,0,180,.1,-1,3);
        c.place(0,0,c.length*.5+.08,0);
        c.yawRate=4;
        boolean hit=false;
        for(int i=0;i<60;i++){
            Car.step(w,cars,1);hit|=c.contacts>0;
            assert outside(c,.05);
        }
        assert hit:"rotating corner";
    }
    private static void clearance(int model){
        Car c=new Car(model);Car[] cars={c};
        for(double margin:new double[]{.2,-.1}){
            World w=grade(0);
            double half=(c.width+margin)*.5;
            for(int s:new int[]{-1,1})w.box("side",World.WALL,s*(half+.05),0,0,.1,25,-.1,2);
            c.place(0,0,26,0);c.vz=-FAST;
            boolean hit=false;
            for(int i=0;i<60;i++){
                Car.step(w,cars,1);healthy(c);
                hit|=c.contacts>0;
                if(margin<0)assert outside(c,12.5);
            }
            if(margin>0)assert !hit && c.z< -15;
            else assert hit && c.z>12;
            for(int s=-20;s<=20;s++){
                c.place(0,0,0,s*.013);
                assert c.patch.hit(c,w.solids.get(0),0)==(halfX(c)>half):"projected gap";
            }
        }
        // Compare renderer corner transforms to a moving support plane.
        Batch mesh=new Batch(32);
        for(int i=0;i<64;i++){
            double angle=i*.137;
            c.place(-3,0,2,angle);
            mesh.clear();mesh.frame(c.x,c.y,c.z,c.yaw,0,0);
            mesh.box(0,c.height*.5,0,c.width,c.height,c.length,0);
            double front=100;
            for(int k=0;k<8;k++)front=min(front,mesh.Z[k]);
            assert abs(c.z-halfZ(c)-front)<1e-10;
            World w=new World(true);
            World.Solid wall=w.box("check",World.WALL,0,front-.051,0,30,.1,0,2);
            assert !c.patch.hit(c,wall,0);
            wall.z+=.002;
            assert c.patch.hit(c,wall,0);
        }
    }
    private static void cars(){
        Car a=new Car(0),b=new Car(2);
        Car[] pair={a,b};
        World w=grade(0);
        for(int k=0;k<36;k++){
            a.place(0,0,5+Car.DT*FAST*k/36,0);a.vz=-FAST;
            b.place(0,0,-5,PI);b.vz=FAST;
            double start=energy(a)+energy(b);
            boolean hit=false;
            for(int j=0;j<30;j++){
                Car.step(w,pair,2);
                assert a.z-b.z>=(a.length+b.length)*.5-.002;
                assert energy(a)+energy(b)<=start+1;
                healthy(a);healthy(b);
                if(a.contacts>0){
                    assert a.contactId[0]==-2 && b.contactId[0]==-1;
                    hit=true;
                }
            }
            assert hit:"head on missed";
        }
        // Rear-end impact, center then offset.
        for(double side:new double[]{0,1.47}){
            a.place(side,0,7,0);a.vz=-28;
            b.place(0,0,0,0);
            double start=energy(a),peakYaw=0;
            for(int j=0;j<20;j++){
                Car.step(w,pair,2);
                peakYaw=max(peakYaw,abs(b.yawRate));
                assert energy(a)+energy(b)<=start+1;
                healthy(a);healthy(b);
            }
            assert b.vz< -3;
            if(side==0)assert peakYaw<.001;
            else assert peakYaw>.5:"offset yaw "+b.yawRate;
        }
        a.place(0,0,0,0);b.place(0,7,0,PI/2);
        assert !a.patch.hit(a,b,0);
    }
    private static void pinch(){
        World w=grade(0);
        Car a=new Car(2),b=new Car(0),c=new Car(2);
        Car[] cars={a,b,c};
        a.place(0,0,9,0);
        c.place(0,0,-9,PI);
        a.vz=-18;c.vz=18;
        b.brake=1;
        for(int t=0;t<600;t++){
            a.gas=c.gas=t<360?.48:0;
            if(t>=360)a.brake=c.brake=1;
            Car.step(w,cars,3);
            for(Car p:cars)healthy(p);
            double overlap=.5*(b.length+a.length)-min(a.z-b.z,b.z-c.z);
            peakOverlap=max(peakOverlap,overlap);
            assert overlap<.004:"pinch overlap "+overlap;
            if(t>540)assert abs(b.vz)<.02;
        }
    }
    private static void rest(){
        World w=grade(.14);
        w.box("stop",World.WALL,0,0,0,30,.1,-.1,3);
        Car c=new Car(0);Car[] cars={c};
        c.place(0,.98,7,0);
        assert c.align(w);
        double last=0;
        for(int i=0;i<1200;i++){
            Car.step(w,cars,1);
            healthy(c);
            assert outside(c,.05);
            if(i>900)stoppedJitter=max(stoppedJitter,abs(c.z-last));
            last=c.z;
        }
        assert c.contacts>0 && stoppedJitter<.001:"slope jitter "+stoppedJitter;
    }
    private static void scrape(){
        World w=grade(0);
        for(int j=-40;j<=40;j++)w.box("segment",World.WALL,0,j*2,0,.1,2,-.1,2);
        Car c=new Car(0);Car[] cars={c};
        c.place(1.15,0,70,-.07);
        c.vx=-1;c.vz=-22;
        c.steering=-.13;c.gas=.22;
        int rubs=0;
        double before=energy(c);
        for(int i=0;i<300;i++){
            Car.step(w,cars,1);
            if(c.contacts>0)rubs++;
            assert c.x>=halfX(c)+.05-.002;
            healthy(c);
            assert energy(c)<=before*1.25;
        }
        assert c.z<0 && c.speed()>12 && rubs>50:"scrape z="+c.z+" speed="+c.speed()+" rubs="+rubs;
    }
    public static void main(String[] args){
        for(int i=0;i<3;i++){barrier(i);clearance(i);}
        cars();pinch();rest();scrape();
        System.out.printf(Locale.ROOT,"impact,thin_trials=%d,max_overlap_m=%.7f,peak_gain_J=%.5f,slope_jitter_m=%.7f%n",
                           thinTrials,peakOverlap,peakGain,stoppedJitter);
    }
}
