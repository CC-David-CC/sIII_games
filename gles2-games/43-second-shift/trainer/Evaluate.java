package com.ksu.phonegames.game42;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import static com.ksu.phonegames.game42.Observation.*;
import static java.lang.Math.*;

/** Matched seed, fixed-tick city runs. No input injection and no fast-forward. */
final class Evaluate {
    final int[] calls=new int[6],errors=new int[6],interruptions=new int[6],ageMax=new int[6];
    final int[][] ages=new int[6][601];
    double km,stuck,smooth,absError;
    int ticksDriven,impacts,reversals,interventions,arrived,assigned,published,corrected,missed,walks,ack,reported;
    double worst=-1;
    int worstSeed;
    final String label;
    final byte[] data;
    final Path dir;
    final int duration;
    static final int FIRST=73001;
    Evaluate(String mode,byte[] bytes,Path path,int ticks){
        label=mode;data=bytes;dir=path;duration=ticks;
    }
    City scene(int seed){
        City c=new City(data==null?new PolicyBank():PolicyBank.read(data),seed);
        c.role(-1);
        c.allActive=label.equals("all");
        c.board(35,5,1);
        if(seed%2==0)c.board(0,0,0);
        c.people[35].rest=seed%3==0?180:0;
        return c;
    }
    void run(int seed,PrintWriter log)throws Exception{
        City c=scene(seed);
        PolicyBank bank=c.policies;
        float[] y=new float[15];
        double[] before=new double[24],speed=new double[24];
        long[] count=new long[88],start=new long[88];
        boolean[] visited=new boolean[64];
        double lost=0;
        int stalled=0;
        while(c.tick<duration){
            c.step();
            for(int i=0;i<88;i++){
                if(bank.lastTick(i)<0||i>=64&&c.driver[i-64]<0)continue;
                Observation o=bank.observe(i);
                int r=o.role,age=c.tick-1-bank.lastTick(i);
                ages[r][min(600,age)]++;ageMax[r]=max(ageMax[r],age);
                if(c.tick%60==0 && seed==FIRST){
                    log.printf("%s,%d,%d,%s,%d,%d%n",label,c.tick/60,i,role(r),bank.passes(i)-start[i],age);
                    start[i]=bank.passes(i);
                }
                if(count[i]==bank.passes(i))continue;
                count[i]=bank.passes(i);
                calls[r]++;
                Arrays.fill(y,0);PolicyBank.teach(o,y);
                if(i<64){
                    int a=c.people[i].action;
                    if(a<0||a>=15||y[a]<.5){
                        errors[r]++;
                        if(a!=PROCEED&&y[PROCEED]>.5)interruptions[r]++;
                    }
                }else{
                    Controls u=c.motors[i-64];
                    float[] score=bank.scores(i);
                    for(int j=0;j<3;j++)absError+=abs(y[j]-score[j])/3;
                    if(u.reverse||abs(u.brake-score[2])>.2)interventions++;
                }
            }
            for(int i=0;i<24;i++)if(c.driver[i]>=0){
                Car a=c.cars[i];
                double v=a.speed();
                km+=hypot(a.vx,a.vz)/60000;
                if(abs(v)<.25&&c.target[i]>2){lost+=1./60;stalled++;}
                smooth+=abs(v-speed[i]);speed[i]=v;ticksDriven++;
                if(a.steering*before[i]<-.09)reversals++;
                before[i]=a.steering;
            }
            for(int i=25;i<64;i++)if(c.people[i].leg!=0)visited[i]=true;
        }
        for(int i=25;i<64;i++){
            if(i==35)continue;
            walks++;if(!visited[i])missed++;
        }
        stuck+=lost;impacts+=c.collisionCount;
        if(c.stage>0)reported++;
        if(c.stage>=2)assigned++;
        if(c.stage>=3)ack++;
        if(c.stage>=4)arrived++;
        if(c.stage>=7)published++;
        if(c.corrected)corrected++;
        double cost=(7-c.stage)*1000+c.collisionCount+stalled/60.;
        if(cost>worst){worst=cost;worstSeed=seed;}
    }
    void replay()throws Exception{
        City c=scene(worstSeed);
        try(PrintWriter out=new PrintWriter(dir.resolve("worst-"+label+".csv").toFile())){
            out.println("seed,tick,stage,car,x,y,z,driver,action,steering,gas,brake,wear");
            while(c.tick<duration){
                c.step();
                if(c.tick%30!=0)continue;
                for(int i=0;i<24;i++){
                    Car a=c.cars[i];int id=c.driver[i];
                    out.printf("%d,%d,%d,%d,%.2f,%.2f,%.2f,%d,%s,%.3f,%.3f,%.3f,%d%n",
                        worstSeed,c.tick,c.stage,i,a.x,a.y,a.z,id,id<0?"Parked":action(c.people[id].action),
                        a.steering,a.gas,a.brake,c.wear[i]);
                }
            }
        }
        Files.write(dir.resolve("worst-"+label+".save"),c.save());
    }
    void report(int seeds){
        System.out.printf("%s n=%d duration=%ds reported=%d assigned=%d acknowledged=%d corrected=%d arrived=%d published=%d missedFoot=%d/%d worst=%d%n",
            label,seeds,duration/60,reported,assigned,ack,corrected,arrived,published,missed,walks,worstSeed);
        System.out.printf("km=%.2f impacts=%d impacts/km=%.2f stuckSec=%.2f reversals=%d intervention=%d/%d meanAbsAccel=%.3f motorMAE=%.5f%n",
            km,impacts,impacts/km,stuck,reversals,interventions,calls[VEHICLE],60*smooth/ticksDriven,absError/calls[VEHICLE]);
        for(int r=0;r<6;r++){
            int p95=0;
            int rank=(int)ceil(Arrays.stream(ages[r]).sum()*.95);
            while(p95<600&&(rank-=ages[r][p95])>0)p95++;
            System.out.printf("  %s calls=%d disagree=%d extraInterruptions=%d ageTicks(p95,max)=%d,%d%n",
                role(r),calls[r],errors[r],interruptions[r],p95,ageMax[r]);
        }
    }
    public static void main(String[] args)throws Exception{
        Locale.setDefault(Locale.ROOT);
        Path dir=Paths.get(args[0]);int seeds=Integer.parseInt(args[1]),ticks=Integer.parseInt(args[2]);
        try(PrintWriter log=new PrintWriter(dir.resolve("cadence.csv").toFile())){
            log.println("mode,second,identity,role,decisions,age");
            for(int a=3;a<args.length;a++){
                String mode=args[a];
                Evaluate e=new Evaluate(mode,mode.equals("teacher")?null:Files.readAllBytes(dir.resolve((mode.equals("all")?"city":mode)+".nn")),dir,ticks);
                for(int s=0;s<seeds;s++)e.run(FIRST+s,log);
                e.report(seeds);e.replay();
            }
        }
    }
}
