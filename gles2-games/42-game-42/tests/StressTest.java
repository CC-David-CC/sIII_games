package com.ksu.phonegames.game42;

import java.io.*;
import java.util.*;
import static java.lang.Math.*;

/** 100 production drives. Inputs are generated in human-sized holds, including
 * reverse requests while moving. Preserve the first failure's ordinary inputs. */
public final class StressTest {
    static final double[][] STARTS={
        {0,0,0,0}, {4,7,-150,PI/2},{0,0,-150,0},{-60,0,-150,-1.28},
        {30,0,108,PI},{150,0,-120,PI},{42,0,-27,0},{0,12,-270,0},
        {-145,0,-110,-PI/2},{-155,0,45,PI/2}
    };
    int contactTicks,playersHitCars,queueTicks,reverseTicks,skids,air,high,solidStarts;
    int peakCandidates,peakContacts;
    double peakSpeed,peakPenetration,metres;
    final int[] material=new int[4];

    private void drive(int seed) throws IOException {
        Drive d=new Drive();
        double[] pose=STARTS[seed%STARTS.length];
        d.start(seed%3,pose[0],pose[1],pose[2],pose[3]);
        d.traffic(seed);
        assert d.player.clear(d.world,d.cars,d.count):"bad start "+seed;
        Tape record=new Tape(d);
        Controls u=new Controls();
        Random r=new Random(42L+seed*65537L);
        int until=0,stuck=0;
        boolean touched=false;
        for(int tick=0;tick<3600;tick++){
            Car p=d.player;
            if(tick==0){
                u.gas=1;
                until=seed%STARTS.length==0?480:seed%STARTS.length==5?210:125;
            }else if(tick>=until || stuck>50){
                boolean reverse=stuck>50?!p.reverse:r.nextInt(6)==0;
                boolean stop=r.nextInt(6)==0 && stuck<5;
                u.set(r.nextBoolean()?(r.nextBoolean()?1:-1):2*r.nextDouble()-1,
                    stop?0:r.nextBoolean()?1:.75,stop?1:0,
                    r.nextInt(7)==0?1:0,reverse,r.nextInt(12)==0);
                until=tick+18+r.nextInt(120);
                stuck=0;
            }
            record.add(d,u);
            try {
                d.advance(u);
                assert d.ticks==tick+1 && p==d.player && d.count==9;
                for(int i=0;i<d.count;i++){
                    Car a=d.cars[i];
                    ImpactTest.healthy(a);
                    assert abs(a.x)<236 && a.z<124 && a.z> -346 && a.y>-.5 && a.y<20:
                        "out of bounds car "+i;
                    assert abs(a.yawRate)<22;
                    double v=hypot(a.vx,a.vz);
                    peakSpeed=max(peakSpeed,v);
                    assert v<50 && abs(a.vy)<17:"runaway car "+i;
                    Pose old=d.last[i];
                    assert hypot(old.x-a.x,old.z-a.z)<1.1 && abs(old.y-a.y)<.4:"teleport car "+i;
                    peakCandidates=max(peakCandidates,a.candidates);
                    peakContacts=max(peakContacts,a.contacts);
                    for(int k=0;k<a.candidates;k++){
                        World.Solid b=a.nearby[k];
                        if(a.patch.hit(a,b,0)){
                            peakPenetration=max(peakPenetration,a.patch.depth);
                            assert a.patch.depth<.012:"embed "+i+" in #"+b.id+" "+b.name+" depth "+a.patch.depth;
                        }
                    }
                    for(int j=0;j<i;j++)if(a.patch.hit(a,d.cars[j],0)){
                        peakPenetration=max(peakPenetration,a.patch.depth);
                        assert a.patch.depth<.012:"pinch "+i+" vs "+j+" depth "+a.patch.depth;
                    }
                }
            }catch(Throwable error){
                File folder=new File("build/failures");
                folder.mkdirs();
                File out=new File(folder,"stress-"+seed+".g42");
                record.save(out);
                for(int k=0;k<d.count;k++){
                    Car c=d.cars[k];
                    System.err.printf(Locale.ROOT,"%d x %.3f y %.3f z %.3f yaw %.4f v %.3f N %d bumps %d%n",
                                      k,c.x,c.y,c.z,c.yaw,c.speed(),c.candidates,c.contacts);
                }
                throw new AssertionError("seed="+seed+" tick="+tick+" replay="+out,error);
            }
            stuck=abs(p.speed())<.25?stuck+1:0;
            if(p.contacts>0){
                contactTicks++;
                if(tick<125)touched=true;
                for(int k=0;k<p.contacts;k++)if(p.contactId[k]<0){playersHitCars++;break;}
            }
            if(p.reverse)reverseTicks++;
            if(p.hand>.5)skids++;
            if(p.airtime>0)air++;
            if(p.deck==1)high++;
            if(d.queue>0)queueTicks++;
            material[p.material]++;
            metres+=hypot(p.vx,p.vz)/60;
        }
        if(touched)solidStarts++;
    }

    public static void main(String[] args)throws Exception{
        StressTest s=new StressTest();
        if(args.length>0){s.drive(Integer.parseInt(args[0]));return;}
        for(int i=0;i<100;i++)s.drive(i);
        assert s.solidStarts>15 && s.playersHitCars>20 && s.reverseTicks>2000 && s.skids>100;
        assert s.queueTicks>100 && s.air>10 && s.high>1000;
        for(int ticks:s.material)assert ticks>0;
        System.out.printf(Locale.ROOT,"stress,seeds=0..99,ticks=360000,traffic=8,metres=%.1f,early_contact_drives=%d,"+
            "contact_ticks=%d,car_ticks=%d,queue_ticks=%d,reverse_ticks=%d,hand_ticks=%d,air_ticks=%d,upper_ticks=%d,"+
            "dry=%d,loose=%d,damp=%d,curb=%d,max_speed_m_s=%.3f,peak_candidates=%d,peak_contacts=%d,max_overlap_m=%.6f,first_failure=none%n",
            s.metres,s.solidStarts,s.contactTicks,s.playersHitCars,s.queueTicks,s.reverseTicks,s.skids,s.air,s.high,
            s.material[0],s.material[1],s.material[2],s.material[3],s.peakSpeed,s.peakCandidates,s.peakContacts,s.peakPenetration);
    }
}
