package com.ksu.phonegames.keeper41;

import java.util.Arrays;
import java.util.Collections;
import java.util.ArrayList;
import java.util.Random;
import java.util.HashSet;

public final class CampaignTest {
    private static final int[] FINISH={0,168,210,180,252,312,270,228,420,522,270,264,612};

    static void ok(boolean pass,String detail){if(!pass)throw new AssertionError(detail);}
    static void same(Loop a,Loop b){OrdersTest.same(a,b);}
    static void until(Session s,int tick){OrdersTest.until(s,tick);}
    static void solved(Session s){until(s,900);ok(s.world.won,"No win on floor "+s.room.floor);}

    // Build solutions again by the same player actions as Android including cuts before arrival.
    static void interactive(Session expected){
        Session play=new Session(expected.room);
        for(int i=1;i<=4;i++){
            int slot=i%4;
            Tape tape=expected.tapes[slot];
            if(tape==null)continue;
            for(int j=0;j<tape.size;j++){
                until(play,tape.tick[j]);
                ok(tape.cell[j]<0?play.waitHere():play.order(tape.cell[j]),"Command failed");
            }
            if(slot==0)break;
            until(play,tape.cut);
            ok(play.keep()==slot,"Unrecordable echo");
            ok(Arrays.equals(tape.bytes(),play.tapes[slot].bytes()),"Unexpected tape");
        }
        solved(play);same(expected.world,play.world);
    }
    // Snapshot every field before each step. Compare to seeks in random order.
    static void seeks(Session s){
        ArrayList<Integer> ticks=new ArrayList<>();
        ArrayList<Object> snapshots=new ArrayList<>();
        do{
            snapshots.add(Replay.fields(s.world));
            ticks.add(s.world.tick);
            if(s.world.won||s.world.timeout)break;
            s.advance();
        }while(true);
        byte[] before=s.save();
        Collections.shuffle(ticks,new Random(s.room.floor));
        for(int t:ticks){
            if(!snapshots.get(t).equals(Replay.fields(s.seek(t))))throw new AssertionError("Seek mismatch floor "+s.room.floor+" at "+t);
        }
        ok(Arrays.equals(before,s.save()),"Seek side effect");
    }
    static void perturb(Session s){
        int checked=0,minRadius=900;
        // Move one order at a time in both directions, preserving legal command order.
        for(Tape t:s.tapes)if(t!=null)for(int j=0;j<t.size;j++){
            int center=t.tick[j];
            for(int sign:new int[]{-1,1}){
                int boundary=sign<0?(j==0?0:t.tick[j-1]):(j==t.size-1?899:t.tick[j+1]);
                int radius=0;
                while(center+sign*radius!=boundary){
                    radius++;
                    t.tick[j]=center+sign*radius;
                    Loop w=s.seek(900);
                    checked++;
                    if(!w.won){minRadius=Math.min(minRadius,radius-1);break;}
                }
                t.tick[j]=center;
            }
        }
        // Vary all orders at once. A cut can always be made after the last order.
        Random rng=new Random(79+s.room.floor);
        for(int run=0;run<200;run++){
            Session varied=new Session(s.room);
            for(Tape orig:s.tapes)if(orig!=null){
                Tape t=varied.tapes[orig.slot]=new Tape(s.room,orig.slot);
                for(int k=0;k<orig.size;k++){
                    int when=Math.max(0,orig.tick[k]+rng.nextInt(31)-15);
                    ok(t.add(s.room,when,orig.cell[k],orig.job[k]),"Invalid variation");
                }
                t.cut=Math.max(t.cut,orig.cut);
            }
            if(!varied.seek(900).won)throw new AssertionError("Brittle timing on floor "+s.room.floor+" run "+run);
        }
        ok(minRadius>=15,"Less than half a second margin on floor "+s.room.floor);
        System.out.printf("%02d   win=%3d   echoes=%d   minimum=%3d   single=%4d   combined=200%n",
            s.room.floor,s.world.tick,s.playing(),minRadius,checked);
    }
    static void permutations(Session s,int step,int[] order){
        if(step<order.length){
            for(int j=step;j<order.length;j++){
                int x=order[step];order[step]=order[j];order[j]=x;
                permutations(s,step+1,order);
                x=order[step];order[step]=order[j];order[j]=x;
            }
            return;
        }
        Loop a=new Loop(s.room),b=new Loop(s.room);
        Loop.Actor[] refs=b.actors.clone();
        for(int i=0;i<4;i++)b.actors[i]=refs[order[i]];
        a.reset(s.tapes,s.muted);b.reset(s.tapes,s.muted);
        while(!a.won&&!a.timeout){
            a.step(s.tapes);b.step(s.tapes);same(a,b);
        }
        ok(b.won&&b.tick==s.world.tick,"Storage order changed result");
    }
    static void finale(Session s){
        Room r=s.room;
        Room.Node relay=r.nodes[r.index("R")];
        HashSet<Integer> cells=new HashSet<>();
        ok(relay.duration==90&&relay.inputs.length==4,"Wrong lens logic");
        for(int i:relay.inputs){
            Room.Node n=r.nodes[i];
            ok(n.kind==Room.PLATE&&cells.add(n.cell),"Power must come directly from four disjoint positions");
        }
        int consecutive=0,firstLatch=-1;
        Loop w=new Loop(r);w.reset(s.tapes,s.muted);
        while(!w.won&&!w.timeout){
            w.step(s.tapes);
            HashSet<Integer> occupied=new HashSet<>();
            for(Loop.Actor a:w.actors)if(a.enabled&&a.step==0)occupied.add(a.cell);
            consecutive=occupied.containsAll(cells)?consecutive+1:0;
            if(firstLatch<0&&consecutive>=90)firstLatch=w.tick;
            ok((firstLatch>=0)==w.power[r.index("R")],"Wrong latch tick");
            if(w.tick==510)ok(consecutive==73,"Lens at 17 s");
        }
        ok(w.won&&w.tick<=840&&firstLatch==527&&w.tick>firstLatch,"Final margin");
        for(int slot=0;slot<4;slot++){
            s.muted[slot]=true;
            Loop check=s.seek(900);ok(!check.power[r.index("R")]&&!check.won,"Absent keeper "+slot);
            s.muted[slot]=false;
        }
        // Branch one tick before commit. The recorded exit order must disappear.
        byte[][] echo=new byte[4][];
        for(int i=1;i<=3;i++)echo[i]=s.tapes[i].bytes();
        ok(s.branch(526)&&s.tapes[0].size==2,"Remove future");
        s.order(s.room.exit);until(s,900);
        ok(!s.world.won&&!s.world.power[r.index("R")],"Left focus before latch");
        String reference="1 0 A\n2 0 B\n3 0 C\n0 0 P\n0 150 D\n0 526 X";
        Session fresh=Replay.read(s.room,reference);until(fresh,900);same(s.world,fresh.world);
        ok(s.branch(526),"Retry edit");
        until(s,527);s.order(s.room.exit);solved(s);
        ok(s.fastest[0][12]==612&&s.fastest[1][12]==539,"Record separation");
        for(int i=1;i<=3;i++)ok(Arrays.equals(s.tapes[i].bytes(),echo[i]),"Overwrote echo");
    }
    static void dryDock()throws Exception{
        String tape=Replay.file(Replay.solution(8));
        Session late=Replay.read(Tower.room(8),tape.replace("0 0 P","0 180 P"));
        until(late,900);
        ok(late.world.timeout&&late.world.actors[1].blocked==late.room.index("H"),"Late order should strand walker");
        int old=late.seek(240).actors[1].cell;
        byte[] before=late.tapes[1].bytes();
        late.branch(45);late.order(late.room.nodes[late.room.index("P")].cell);
        until(late,240);ok(old!=late.world.actors[1].cell,"Same position despite shutter");
        until(late,360);late.order(late.room.exit);solved(late);
        ok(Arrays.equals(before,late.tapes[1].bytes())&&late.assisted,"Repair affected tape");
    }
    public static void main(String[] args)throws Exception{
        for(int i=1;i<=12;i++){
            Session s=Replay.canonical(i);
            seeks(s);interactive(s);perturb(s);
            ok(s.world.tick==FINISH[i],"Completion changed "+i);
            for(int slot=1;slot<=s.count;slot++){
                s.muted[slot]=true;ok(!s.seek(900).won,"Missing echo "+slot+" floor "+i);s.muted[slot]=false;
            }
            if(i==7){
                Session east=Replay.read(s.room,Replay.file("tests/solutions/07-east.tape"));
                seeks(east);interactive(east);perturb(east);
                ok(east.world.won&&east.count==2&&s.count==1,"Split Stair alternatives");
                ok(east.seek(95).actors[0].cell==s.room.cell(7,1)||s.room.x(east.seek(95).actors[0].cell)==7,"Used east stair");
                ok(s.room.x(s.seek(191).actors[0].cell)==2,"Used west stair");
            }
            if(i==12){permutations(s,0,new int[]{0,1,2,3});finale(s);}
        }
        dryDock();
        System.out.println("Canonical states including alternate stair, 24 keeper permutations, 4 absences and final latch passed");
    }
}
