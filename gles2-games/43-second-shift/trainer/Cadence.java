package com.ksu.phonegames.game42;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import static java.lang.Math.*;

/** Scheduler audit with the real city, one fixed seed and no local player. */
final class Cadence {
    static final int SEED=73001;
    static class Sample {
        final City c;
        final long[] before=new long[88];
        final double[] x=new double[24],z=new double[24];
        int switches,peak;
        double maxStep;
        final Set<String> messages=new TreeSet<>();
        Sample(PolicyBank b,boolean full){
            c=new City(b,SEED);c.role(-1);c.board(0,0,0);c.board(35,5,1);
            c.allActive=full;
            for(int i=0;i<24;i++){x[i]=c.cars[i].x;z[i]=c.cars[i].z;}
        }
        void step(){
            boolean[] prior=c.near.clone();
            c.step();
            for(int i=0;i<24;i++){
                Car a=c.cars[i];
                if(c.tick>1&&prior[i]!=c.near[i]){
                    switches++;
                    maxStep=max(maxStep,hypot(x[i]-a.x,z[i]-a.z));
                }
                x[i]=a.x;z[i]=a.z;
            }
            for(Ledger.Change e:c.ledger.drain())if(e.kind.equals("RECEIPT"))
                messages.add(e.actor+"/"+e.subject+"/"+e.detail);
        }
        void summarize(PrintWriter out){
            int actors=0,passes=0,moving=0,duty=0,walkers=0;
            for(int i=0;i<88;i++){
                long n=c.policies.passes(i)-before[i];
                before[i]+=n;
                if(n==0)continue;
                actors++;passes+=n;
                if(i<64&&c.people[i].car<0&&c.people[i].near&&c.people[i].pace>.01)walkers++;
                if(i>=64&&c.near[i-64]&&c.driver[i-64]>=0&&abs(c.cars[i-64].speed())>.25){
                    if(i==65||i==66)duty++;else moving++;
                }
            }
            out.printf("%s,%d,%d,%d,%d,%d,%d%n",c.allActive?"all":"scheduled",
                c.tick/60,actors,passes,moving,duty,walkers);
            if(duty==2&&walkers>=12)peak=max(peak,moving);
        }
    }
    public static void main(String[] args)throws Exception{
        Path dir=Paths.get(args[0]);
        byte[] data=Files.readAllBytes(dir.resolve("city.nn"));
        Sample scheduled=new Sample(PolicyBank.read(data),false),all=new Sample(PolicyBank.read(data),true);
        try(PrintWriter out=new PrintWriter(dir.resolve("activity.csv").toFile())){
            out.println("mode,second,distinct,passes,nearMovingCivilianCars,nearMovingPatrolCars,nearMovingWalkers");
            for(int tick=1;tick<=4200;tick++){
                scheduled.step();all.step();
                if(tick%60==0){scheduled.summarize(out);all.summarize(out);}
            }
        }
        int messages=all.messages.size();all.messages.removeAll(scheduled.messages);
        System.out.printf(Locale.ROOT,"Seed %d scheduled range switches=%d max boundary car movement/tick=%.3fm common receipts=%d/%d missing=%s%n",
            SEED,scheduled.switches,scheduled.maxStep,messages-all.messages.size(),messages,all.messages);
        System.out.println("Peak nearby moving civilian vehicles alongside 2 moving units and >=12 walkers="+scheduled.peak);
        if(scheduled.peak<8||scheduled.switches==0||scheduled.maxStep>.5)throw new AssertionError("nearby workload");
    }
}
