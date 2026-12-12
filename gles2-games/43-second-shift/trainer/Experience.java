package com.ksu.phonegames.game42;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import static com.ksu.phonegames.game42.Observation.*;
import static java.lang.Math.*;

/** Host recorder. Entity, time and outcome are metadata only. Labels come from
 * the same restricted view, including on trajectories driven by the student. */
final class Experience {
    final DataOutputStream out;
    final PolicyBank bank;
    final float[] target=new float[15];
    final int[] last=new int[88];
    final double[] x=new double[88], z=new double[88];
    int trial;
    Experience(DataOutputStream stream,PolicyBank policy){out=stream;bank=policy;}
    void record(City c,int i,int reason)throws IOException{
        int tick=bank.lastTick(i);
        Observation o=bank.observe(i);
        Arrays.fill(target,0);
        PolicyBank.teach(o,target);
        double px=i<64?c.people[i].x:c.cars[i-64].x;
        double pz=i<64?c.people[i].z:c.cars[i-64].z;
        out.writeInt(trial);out.writeInt(i);out.writeInt(tick);
        out.writeInt(last[i]<0?0:tick-last[i]);
        out.writeInt(reason);
        out.writeFloat(last[i]<0?0:(float)hypot(x[i]-px,z[i]-pz));
        out.writeFloat(i<64?(float)c.people[i].pace:(float)c.cars[i-64].impact);
        out.writeInt(c.stage);
        for(float v:o.x)out.writeFloat(v);
        for(float v:target)out.writeFloat(v);
        for(float v:bank.scores(i))out.writeFloat(v);
        x[i]=px;z[i]=pz;last[i]=tick;
    }

    // Exercise rare situations at the real decision boundary. Vary placement
    // and assignments in a reset city, never fabricate the observation vector.
    void drills(int seed)throws IOException{
        Random rng=new Random(seed);
        Arrays.fill(last,-1);
        for(int j=0;j<840;j++){
            City c=new City(bank,seed+j);
            trial=seed+j;
            c.tick=600+rng.nextInt(3000);
            for(Person p:c.people)if(p.car>=0){
                c.driver[p.car]=-1;
                p.car=p.seat=-1;
            }
            for(int i=0;i<64;i++){
                Person p=c.people[i];
                p.assigned=-1;p.rest=0;p.reports=c.incident;
                int v=0;
                Car a=c.cars[v];
                a.place(0,0,0,0);
                a.vz=-rng.nextDouble()*10;
                p.pace=rng.nextDouble()*2;
                p.x=rng.nextDouble()*7-3.5;p.z=rng.nextDouble()*8-4;p.y=0;
                int drill=rng.nextInt(9);
                if(i==3){
                    c.stage=rng.nextInt(6);c.corrected=false;
                    c.correctAt=c.stage>=2&&rng.nextBoolean()?c.tick-1:-1;
                    c.reported=c.stage>0?c.tick-rng.nextInt(580):-1;
                }else if(i==1||i==2){
                    c.stage=rng.nextInt(6);p.told=c.stage>=2?c.tick-rng.nextInt(580):-1;
                    p.informed=c.stage>=3&&rng.nextBoolean()?c.tick-1:-1;
                    a.place(0,0,-150+rng.nextDouble()*24,PI/2);
                    a.vx=rng.nextDouble()*8;
                    c.board(i,v,0);c.sense(v);
                }else if(drill<3){
                    c.board(i,v,drill==2?1:0);
                    if(p.seat==1&&rng.nextBoolean())p.rest=c.tick+60;
                    c.sense(v);
                }else if(drill<6){
                    p.seen=c.tick-rng.nextInt(350);
                    p.x+=c.cars[3].x;p.z+=c.cars[3].z;
                }else if(drill<8){
                    a.vz=0;p.assigned=v;
                    p.x=1.52+rng.nextDouble()*.22;
                    p.z=rng.nextDouble()*3-1.5;
                }
                c.decide(p);
                record(c,i,1);
                last[i]=-1;
                if(p.car>=0){
                    c.driver[v]=c.passenger[v]=-1;
                    p.car=p.seat=-1;
                }
            }
        }
    }

    // Closed-loop driving on real city routes. Cover parked inventory and starts
    // in turns, unloaded acceleration and the approach to a stop.
    void roads(int seed)throws IOException{
        Random rng=new Random(seed);
        for(int k=0;k<8;k++){
            City c=new City(bank,seed+k);
            for(int v=0;v<24;v++){
                trial=seed+24*k+v;
                last[64+v]=-1;
                Car a=c.cars[v];
                if(c.driver[v]<0)c.board(v==0?0:v+1,v,0);
                c.lane[v]=k%4;
                double[][] route=City.ROUTES[c.lane[v]];
                int idx=rng.nextInt(route.length-1);
                double[] p=route[idx],q=route[idx+1];
                a.place(p[0],p[1],p[2],atan2(q[0]-p[0],p[2]-q[2])+.55*(rng.nextDouble()-.5));
                a.align(c.world);c.rejoin(v);
                c.stage=5;
                Car[] one={a};
                for(c.tick=0;c.tick<360;c.tick++){
                    if(c.tick%3==0){
                        c.sense(v);
                        if(c.tick>=270)c.people[c.driver[v]].action=STOP;
                        c.motor(v);
                        record(c,64+v,c.tick==357?2:0);
                    }
                    Car.step(c.world,one,1);
                }
            }
        }
    }
    void play(int seed,int duration)throws IOException{
        City c=new City(bank,seed);
        c.role(-1);trial=seed;
        if(seed%2==0)c.board(0,0,0);
        c.board(35,5,1);
        long[] count=new long[88];Arrays.fill(last,-1);
        for(int i=0;i<88;i++)count[i]=bank.passes(i);
        while(c.tick<duration){
            c.step();
            for(int i=0;i<88;i++)if(count[i]!=bank.passes(i)){
                count[i]=bank.passes(i);
                record(c,i,0);
            }
        }
    }
    public static void main(String[] args)throws Exception{
        PolicyBank b=args.length==1?new PolicyBank():PolicyBank.read(Files.readAllBytes(Paths.get(args[1])));
        int seed=args.length==1?10000:20000;
        try(DataOutputStream stream=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(args[0])))){
            Experience e=new Experience(stream,b);
            if(args.length==1)e.drills(seed);
            e.roads(seed+1000);
            for(int j=0;j<5;j++)e.play(seed+2000+j,1500);
        }
    }
}
