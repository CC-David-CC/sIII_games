package com.ksu.phonegames.kart_time;

import java.util.Random;

public final class KartRaceTest {
    private static void require(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }

    private static void clearance(KartRace r) {
        Circuit c = r.track;
        Circuit.Point p = c.points[r.nearest];
        require(Math.abs(p.across(r.x,r.z)) < 2.43, "left roadway envelope");
        for (Circuit.Rail rail : c.rails) {
            if (Math.abs(rail.x-r.x)>2 || Math.abs(rail.z-r.z)>2) continue;
            double f = rail.projection(r.x,r.z);
            double d = Math.hypot(rail.x+f*rail.dx-r.x,rail.z+f*rail.dz-r.z);
            require(d >= KartRace.RADIUS-0.00001,"rail overlap " + d);
        }
    }

    private static void tour(Circuit track, int interval, int seed) {
        Random random = new Random(seed);
        KartRace r = new KartRace(track,false,3,0);
        int next = 0, direction = 0, combined = 0;
        boolean brake = false;
        for (int i=0; i<120*120 && !r.finished(); i++) {
            if (i == next) {
                next += interval + (seed==0 ? 0 : random.nextInt(9)-4);
                direction = r.suggestedSteer();
                brake = r.suggestedBrake();
                if (direction != 0 && brake) combined++;
            }
            r.step(direction,brake);
            clearance(r);
        }
        System.out.printf("%s interval %d seed %d laps %d contacts %d combined %d best %.2f%n",
                track.name,interval,seed,r.laps,r.hits,combined,r.best);
        require(r.finished(), "cannot finish");
        if (seed==0) {
            require(r.hits==0,"unexpected rail contact");
            require(r.best <= track.goldSeconds,"unattainable gold");
        }
        if (track.name.contains("Hairpin")) require(combined>0,"no trail braking");
    }

    // Queue observations separately from taps. Even a player checking the
    // bar frequently may still be reacting to the previous recommendation.
    private static void delayed(Circuit c) {
        int total=0;
        for(int lag:new int[]{0,12,18,24,30}) {
            int hits=0;
            for(int period:new int[]{12,18,24}) {
                KartRace r=new KartRace(c,false,3,0);
                int[] steering=new int[lag+1];
                boolean[] braking=new boolean[lag+1];
                int command=0;
                boolean brake=false;
                for(int i=0;i<14400 && !r.finished();i++) {
                    if(i%period==0) {
                        command=r.suggestedSteer();
                        brake=r.suggestedBrake();
                    }
                    steering[(i+lag)%steering.length]=command;
                    braking[(i+lag)%braking.length]=brake;
                    r.step(steering[i%steering.length],braking[i%braking.length]);
                    clearance(r);
                }
                require(r.finished(),"delayed cue stalled");
                hits+=r.hits;
            }
            System.out.printf("%s delay %d ms contacts %d%n",c.name,lag*1000/120,hits);
            if(lag<=18)require(hits<=2,"overcorrection at moderate latency");
            total+=hits;
        }
        require(total<40,"too many delayed contacts");
    }

    private static void impact(Circuit c) {
        KartRace r = new KartRace(c,false,3,0);
        for (int i=0;i<7200;i++) r.step(0,false);
        require(r.laps==0 && r.escapeDirection!=0,"idle progress");
        r.step(r.escapeDirection,false);
        require(r.speed>0,"stuck");
        Random rng = new Random(23);
        int input = 0;
        boolean brake = false;
        for (int i=0; i<60000; i++) {
            if (i%36==0) {
                input = rng.nextInt(3)-1;
                brake = rng.nextInt(5)==0;
            }
            r.step(input,brake);
            clearance(r);
            if (r.finished()) r = new KartRace(c,false,3,0);
        }
    }

    private static void gates(Circuit c) {
        KartRace r = new KartRace(c,false,1,0);
        r.speed = 12;
        r.yaw = Math.PI;
        r.z = -0.05;
        r.nextGate = 4;
        r.step(0,false);
        require(!r.finished(),"reverse credit");
        r.yaw = 0;
        r.nextGate = 2;
        r.step(0,false);
        require(!r.finished() && r.invalid,"missed gate");
        r = new KartRace(c,false,1,0);
        while (r.nextGate==1 && r.elapsed<30) r.step(r.suggestedSteer(),r.suggestedBrake());
        double start = r.elapsed;
        r.recover();
        require(r.elapsed==start+2 && r.x==c.gates[1].x && r.z==c.gates[1].z,"recovery");
        for(int i=0;i<6000 && !r.finished();i++) r.step(r.suggestedSteer(),r.suggestedBrake());
        require(r.finished() && r.best==0,"recovery record");
        r = new KartRace(c,true,1,0);
        for(int i=0;i<6000 && !r.finished();i++) r.step(0,false);
        require(r.finished() && r.best==0,"practice record");
    }

    private static void response(Circuit c) {
        KartRace r = new KartRace(c,false,1,0);
        for (int i=0; i<120; i++) r.step(0,false);
        require(r.speed>6.2 && r.speed<6.5, "throttle");
        r.speed = KartRace.LIMIT;
        double start = r.z;
        for (int i=0; i<45; i++) r.step(1,true);
        require(r.speed<7.51 && r.speed>7.49 && start-r.z<3.7 && r.yaw>0.4, "braking turn");
        for (int i=0;i<240;i++) r.step(1,false);
        require(r.hits>0, "barrier bypass");
    }

    public static void main(String[] args) {
        for (int i=0;i<3;i++) {
            Circuit c = Circuit.create(i);
            tour(c,18,0);
            for (int seed=1;seed<=5;seed++) tour(c,25,seed);
            response(c);
            delayed(c);
            impact(c);
            gates(c);
        }
    }
}
