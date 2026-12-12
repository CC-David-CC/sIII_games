package com.ksu.phonegames.game42;

import java.io.*;
import java.util.Locale;
import static java.lang.Math.*;

/** Verify the test driver against the production model before spending 17 min on device.
 * A host pass gives no evidence about latency, rendering, thermal limits or phone playback. */
public final class WorkloadTest {
    private static boolean near(Car p,double x,double z,double r){
        return hypot(p.x-x,p.z-z)<r;
    }
    private static void require(boolean pass,String where){
        if(!pass)throw new AssertionError(where);
    }
    public static void main(String[] args)throws IOException {
        Drive d=new Drive(); d.garage(0); d.traffic(42);
        Controls cmd=new Controls();
        Workload workload=new Workload(d);
        Tape tape=args.length==0?null:new Tape(d);
        d.feed=(drive,input)->{
            workload.control(drive,input);
            if(tape!=null)tape.add(drive,input);
        };
        for(int i=0;i<7200;i++)d.advance(cmd);
        System.out.println("lap,minute,startX,startZ,endX,endZ,peakMps,leastMps,maxBrake,queueTicks,airTicks,sideTicks,scrapeTicks,handTicks,absYawRad");
        for(int lap=1;lap<=3;lap++)for(int m=0;m<5;m++){
            Car a=d.player;
            double x=a.x,z=a.z,peak=0,least=100,maxBrake=0,turn=0;
            int queue=0,air=0,side=0,scrape=0,hand=0;
            boolean upper=false,crest=false,bend=false,land=false,
                lower=false,tunnel=false,alley=false,braking=false;
            String where="lap "+lap+" minute "+(m+1);
            for(int i=0;i<3600;i++){
                d.advance(cmd);
                require(d.count==9,where);
                peak=max(peak,a.speed());
                least=min(least,a.speed());
                if(a.speed()>10)maxBrake=max(maxBrake,d.streamed.brake);
                if(maxBrake>.75 && abs(a.speed())<.1 && near(a,181,105,3))braking=true;
                turn+=abs(a.yawRate)/60;
                if(d.queue>0)queue++;
                if(a.deck==1&&a.y>6&&near(a,0,-150,7))upper=true;
                if(upper&&a.y>11.8&&near(a,0,-236,12))crest=true;
                if(crest&&near(a,-61,-204,6))bend=true;
                if(a.airtime>0 && near(a,148,-100,18))air++;
                if(air>10 && a.airtime==0 && near(a,148,-87,11))land=true;
                if(near(a,0,-150,8)&&a.deck==0&&a.y<1)lower=true;
                if(lower&&near(a,-66,-150,8))tunnel=true;
                if(tunnel&&near(a,42,-26,3))alley=true;
                for(int j=0;j<a.contacts;j++){
                    double forward=a.normalX[j]*sin(a.yaw)-a.normalZ[j]*cos(a.yaw);
                    if(abs(forward)<.50 && a.contactId[j]<0)side++;
                    if(abs(forward)<.50 && a.contactId[j]>=0&&a.speed()>2)scrape++;
                }
                if(d.streamed.hand>.5 && abs(a.yawRate)>.4)hand++;
            }
            System.out.printf(Locale.ROOT,"%d,%d,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%d,%d,%d,%d,%d,%.2f%n",
                lap,m+1,x,z,a.x,a.z,peak,least,maxBrake,queue,air,side,scrape,hand,turn);
            switch(m){
            case 0:require(hypot(x+155,z-105)<18&&peak>30&&braking,where+" waterfront");break;
            case 1:require(turn>6&&queue>0,where+" traffic");break;
            case 2:require(bend&&land,where+" hill "+upper+" "+crest+" "+bend+" "+land);break;
            case 3:require(alley&&least< -3,where+" service road");break;
            case 4:require(side>0&&scrape>60&&hand>0&&near(a,-155,105,18),where+" contacts");break;
            }
        }
        require(d.ticks==61200,"clock");
        if(tape!=null){
            File file=new File(args[0]);
            tape.save(file);
            Tape replay=Tape.load(new FileInputStream(file));
            Drive copy=new Drive();
            replay.init(copy);
            for(int i=0;i<replay.duration;i++){
                replay.read(copy,i,cmd);
                copy.advance(cmd);
            }
            require(replay.firstMismatch<0&&Tape.hash(copy)==Tape.hash(d),"replay at "+replay.firstMismatch);
        }
    }
}
