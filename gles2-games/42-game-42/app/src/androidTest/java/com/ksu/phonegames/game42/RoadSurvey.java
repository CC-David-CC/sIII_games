package com.ksu.phonegames.game42;

import android.os.SystemClock;
import android.util.Log;
import java.io.File;
import java.io.PrintWriter;
import java.util.Locale;
import static java.lang.Math.*;
import static junit.framework.Assert.*;

/** Opt-in case of RoadTour. Use the live feed and touch controls for the whole survey. */
final class RoadSurvey {
    private final RoadTour tour;
    private final Drive d;
    private final Workload route;
    private final PrintWriter manifest;
    private final String[] names={"upper","lower","landing","scrape"};

    private RoadSurvey(RoadTour tour,PrintWriter manifest){
        this.tour=tour;
        this.manifest=manifest;
        d=tour.drive;
        route=new Workload(d);
    }
    static void run(RoadTour tour)throws Exception{
        assertTrue(new File(tour.dir,"survey").isFile());
        try(PrintWriter out=new PrintWriter(new File(tour.dir,"survey.csv"),"UTF-8")){
            out.println("scene,view,tick,state_hash,x,y,z,yaw,deck,contacts,supported,impact,eye_x,eye_y,eye_z,target_x,target_y,target_z");
            RoadSurvey survey=new RoadSurvey(tour,out);
            try{survey.collect();}
            finally{synchronized(tour.drive){tour.drive.feed=null;}}
            assertFalse(out.checkError());
        }
    }
    private boolean scrape(Car car){
        for(int j=0;j<car.contacts;j++){
            if(car.contactId[j]<0)continue;
            double front=car.normalX[j]*sin(car.yaw)-car.normalZ[j]*cos(car.yaw);
            if(abs(front)<.5 && car.speed()>2)return true;
        }
        return false;
    }
    private boolean approach(int i){
        Car a=d.player;
        switch(i){
            case 0:return a.deck==1 && a.z< -147 && a.y>6;
            case 1:return a.deck==0 && a.x>=-13 && abs(a.z+150)<2 && a.vx>15;
            case 2:return a.airtime>.16 && abs(a.x-148)<3 && a.z> -104;
            default:return scrape(a);
        }
    }
    private boolean reached(int i,boolean airborne){
        Car a=d.player;
        switch(i){
            case 0:return a.deck==1 && abs(a.z+150)<.8 && a.y>6;
            case 1:return a.deck==0 && abs(a.x)<3.5 && abs(a.z+150)<2 && a.y<1;
            case 2:return airborne && a.airtime==0 && abs(a.x-148)<3 && abs(a.z+92)<8;
            default:return scrape(a);
        }
    }
    private void pause(int i){
        long deadline=SystemClock.uptimeMillis()+340000;
        while(true){
            synchronized(d){
                assertEquals("lost drive",0,d.screen);
                assertEquals(9,d.count);
                assertEquals(0,d.race.id);
                assertEquals(0,d.model);
                if(approach(i))break;
                assertTrue("missed "+names[i]+" at tick "+d.ticks,
                    d.ticks<25400 && SystemClock.uptimeMillis()<deadline);
            }
            SystemClock.sleep(9);
        }
        tour.tap(302,35);   // Pause
        tour.tap(180,248);  // Freeze & inspect
        for(int step=0;step<45;step++){
            long tick;
            boolean airborne;
            synchronized(d){
                assertEquals(2,d.screen);
                tick=d.ticks;
                airborne=d.player.airtime>0;
            }
            tour.tap(180,35);  // Tick +1, still using the original Workload
            synchronized(d){
                assertEquals(tick+1,d.ticks);
                if(reached(i,airborne))return;
            }
        }
        fail("Could not isolate "+names[i]+" at "+d.ticks);
    }
    private void capture(int i)throws Exception{
        long tick,hash;
        double x,y,z,tx,ty,tz;
        Chase a=d.cam;
        synchronized(d){
            tick=d.ticks;hash=Tape.hash(d);
            x=a.x;y=a.y;z=a.z;tx=a.tx;ty=a.ty;tz=a.tz;
            assertEquals(tick,(long)route.ticks);
        }
        Log.i("RoadSurvey","freeze "+names[i]+" tick="+tick+" hash="+hash);
        for(int m=0;m<4;m++){
            tour.tap(47+89*m,603);
            SystemClock.sleep(200);
            tour.shot("survey-"+names[i]+"-"+Drive.MODES[m]);
            synchronized(d){
                assertEquals(2,d.screen);
                assertEquals(m,d.mode);
                assertEquals(tick,d.ticks);
                assertEquals(hash,Tape.hash(d));
                assertTrue(d.blend==1 && x==a.x && y==a.y && z==a.z &&
                           tx==a.tx && ty==a.ty && tz==a.tz);
                Car c=d.player;
                int supported=0;
                for(boolean wheel:c.supported)if(wheel)supported++;
                manifest.printf(Locale.ROOT,"%s,%s,%d,%d,%.6f,%.6f,%.6f,%.7f,%d,%d,%d,%.5f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f%n",
                    names[i],Drive.MODES[m],tick,hash,c.x,c.y,c.z,c.yaw,c.deck,c.contacts,supported,
                    c.impact,x,y,z,tx,ty,tz);
                manifest.flush();
            }
        }
    }
    private void collect()throws Exception{
        tour.tap(302,35);tour.tap(96,500);tour.tap(70,50);
        boolean quiet;
        synchronized(d){quiet=d.count==1;}
        if(quiet)tour.tap(260,105);
        synchronized(d){
            assertEquals(3,d.screen);
            d.feed=route::control;
        }
        tour.tap(168,167); // Free drive, compact, eight peers, seed 42
        synchronized(d){assertEquals(42L,d.seed);}
        for(int i=0;i<names.length;i++){
            pause(i);
            capture(i);
            if(i+1<names.length)tour.tap(55,35); // Chase
        }
    }
}
