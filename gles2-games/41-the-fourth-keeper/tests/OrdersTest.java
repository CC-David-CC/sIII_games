package com.ksu.phonegames.keeper41;

import java.util.Arrays;
import java.util.Random;

/** Boundary checks for one shutter and for the action-count independent machinery. */
public final class OrdersTest {
    static void ok(boolean pass,String label){if(!pass)throw new AssertionError(label);}
    static void same(Loop a,Loop b){
        String d=Replay.difference(a,b);
        if(d!=null)throw new AssertionError(d);
    }
    static void until(Session s,int tick){
        s.start();
        while(s.world.tick<tick&&!s.world.timeout&&!s.world.won)s.advance();
    }
    static int cell(Session s,String token){return s.room.nodes[s.room.index(token)].cell;}
    static void guidance(){
        Tower.Guide guide=new Tower.Guide();
        Session s=new Session(2);
        int w=s.room.index("W"),p=s.room.index("P");
        guide.prompt(s);
        ok(guide.target==w && !guide.keep,"first target");
        s.order(cell(s,"W"));until(s,90);
        guide.prompt(s);
        ok(guide.keep,"save blocked job");
        s.keep(3);guide.prompt(s);
        ok(guide.target==p,"guide finds third echo");
        s.mute(3);guide.prompt(s);
        ok(guide.target<0 && !guide.keep,"muted echo");
        s.mute(3);s.order(cell(s,"P"));until(s,15);
        guide.prompt(s);
        ok(guide.target<0,"wait for crossing");
        until(s,90);guide.prompt(s);
        ok(guide.target==s.room.at[s.room.exit],"target powered lift");
        s.order(s.room.exit);until(s,180);
        ok(s.world.won && !s.canBranch(s.world.tick) && s.canBranch(s.world.tick-1),"terminal review");
        s=new Session(2);
        s.order(cell(s,"W"));until(s,68);s.waitHere();s.keep();
        guide.prompt(s);
        ok(guide.target==s.room.index("W"),"explicit wait cancels the job");
        until(s,900);
        ok(!s.canBranch(900) && s.canBranch(899),"time out review");
    }
    static void cutAndCancel(){
        for(int stop=0;stop<2;stop++){
            Session s=new Session(2);
            int target=cell(s,"W");
            s.order(target);until(s,7);
            if(stop==1)s.waitHere();
            ok(s.keep()==1,"keep mid edge");
            s.order(cell(s,"P"));until(s,80);
            Loop.Actor a=s.world.actors[1];
            ok(a.cell==(stop==0?target:s.room.cell(2,2))&&a.step==0,"explicit Wait vs holding order");
        }
        Session s=new Session(2);
        s.order(cell(s,"W"));until(s,77);
        ok(s.world.actors[0].mode==Loop.BLOCKED,"blocked before reroute");
        s.order(s.room.exit);s.order(s.room.entry);until(s,80);
        s.keep();s.start();until(s,90);s.order(cell(s,"P"));until(s,180);
        ok(s.world.actors[1].cursor==3&&s.world.actors[1].cell==s.room.entry&&!s.world.occupied[s.room.index("W")],
            "abandoned order, same tick ordering");
        ok(s.tapes[1].tick[1]==77&&s.tapes[1].tick[2]==77,"preserve multiple touches");
    }
    static void doors(){
        for(int leave:new int[]{35,36,40,47,48}){
            Session s=Replay.read(Tower.room(2),"1 0 W\n1 3 cut\n2 "+(leave-35)+" W\n0 0 P\n0 "+leave+" @");
            int gate=s.room.index("S");
            until(s,36);
            ok(s.world.power[gate]==(leave>35),"previous power "+leave);
            until(s,leave+1);
            ok(!s.world.power[gate],"refuse new admissions");
            if(leave>=36&&leave<47)ok(s.world.clearance[gate]==1,"reservation");
            until(s,52);
            ok(s.world.clearance[gate]==0,"no jam");
            ok(s.world.actors[2].blocked==gate,"second stopped");
            until(s,100);
            ok(s.world.occupied[s.room.index("W")]==(leave>35),"first admitted "+leave);
            ok(s.world.actors[1].cursor==1&&s.world.actors[2].cursor==1,"one order each");
        }
        Session s=Replay.read(Tower.room(2),"1 0 W\n1 40 wait\n2 8 W\n0 0 P\n0 40 @");
        until(s,90);
        ok(s.world.actors[1].cell==s.room.cell(5,2)&&s.world.actors[2].blocked>=0,"wait clears threshold");
    }
    static void sharing(){
        Room r=Room.parse("tower1 13 Rig\n@...\n--\nplate A Mat 1,0\nwinch W Drum 2,0 60 1\nlift X Exit 3,0 A W");
        Session s=Replay.read(r,"0 0 A\n1 0 A\n2 0 W\n3 0 W\n0 33 @\n2 35 wait");
        until(s,33);
        ok(s.world.charge[1]==10&&s.world.workers[1]==12,"shared rate");
        ok(s.world.workers[0]==3&&s.world.lit(2)==1,"one plate, one input");
        until(s,36);
        ok(s.world.charge[1]==13&&s.world.workers[1]==8&&s.world.occupied[0],"handoff");
        until(s,90);ok(s.world.power[2],"powered");
    }
    static void boundaries(){
        Room r=Room.parse("tower1 13 Rig\n@...\n####\n--\nplate A Mat 1,0\nrelay R Drum 1,1 90 A\nlift X Exit 3,0 R");
        Session s=Replay.read(r,"0 0 A");
        until(s,100);
        ok(s.world.charge[1]==89&&!s.world.power[1],"89 ticks");
        s.advance();ok(s.world.charge[1]==90&&s.world.power[1],"90 ticks");
        s=Replay.read(r,"0 0 A\n0 100 @\n0 101 A");
        until(s,101);ok(s.world.charge[1]==0&&!s.world.power[1],"interrupted");
        until(s,212);ok(!s.world.power[1],"89 after restart");
        until(s,213);ok(s.world.power[1],"90 after restart");
        for(int t=864;t<=865;t++){
            s=Replay.read(r,"1 0 A\n0 "+t+" X");until(s,900);
            ok(s.world.tick==900&&s.world.won==(t==864)&&s.world.timeout==(t==865),"final tick");
        }
        // Exactly one tick off via the tide, independently of the crossing length.
        Room tide=Room.parse("tower1 13 Rig\n@..\n###\n--\ntide T Tap 0,0 1,0 90 89 1\nrelay R Drum 1,1 90 T\nlift X Exit 2,0 R");
        s=Replay.read(tide,"0 0 X");
        until(s,177);ok(s.world.charge[1]==89,"89 on");
        s.advance();ok(s.world.charge[1]==0,"one off");s.advance();ok(s.world.charge[1]==1,"restart");
        until(s,900);ok(s.world.timeout,"one off in 90 blocks");
    }
    static void roundtrip(Session s){
        byte[] data=s.save();
        Session restored=Session.load(data);
        ok(restored!=null,"restore");
        same(s.world,restored.world);
        ok(Arrays.equals(data,restored.save()),"roundtrip unchanged");
        until(s,900);until(restored,900);
        same(s.world,restored.world);
    }
    static void persistence(){
        Session s=new Session(2);
        s.order(cell(s,"W"));until(s,45);s.keep();
        s.order(cell(s,"P"));until(s,39);roundtrip(s);
        s.retry();s.start();until(s,899);roundtrip(s);
        s.retry();s.order(cell(s,"P"));until(s,80);s.order(s.room.exit);until(s,900);
        ok(s.world.won&&s.fastest[0][2]==140&&s.fewest[0][2]==1,"first win");
        byte[] winning=s.save();s.advance();
        ok(Arrays.equals(winning,s.save()),"duplicate win");
        roundtrip(s);
        byte[] corrupt=winning.clone();corrupt[corrupt.length-5]^=1;
        Session reset=Session.load(corrupt);
        ok(reset.solved(2)&&!reset.started&&reset.count==0,"corrupt attempt keeps progress");
        for(int length=0;length<winning.length;length++){
            Session q=Session.load(Arrays.copyOf(winning,length));
            if(q!=null)ok(q.solved(2)&&q.count==0,"truncated vs valid progress");
        }
        // Valid checksum, incompatible version in the first tape.
        java.nio.ByteBuffer bytes=java.nio.ByteBuffer.wrap(winning.clone());
        int offset=16+bytes.getInt(4);
        bytes.putInt(offset+7,Room.RULES+1);
        java.util.zip.CRC32 crc=new java.util.zip.CRC32();
        crc.update(bytes.array(),offset,bytes.capacity()-4-offset);
        bytes.putInt(bytes.capacity()-4,(int)crc.getValue());
        reset=Session.load(bytes.array());
        ok(reset!=null&&reset.solved(2)&&reset.count==0,"incompatible tape");
    }
    static void management(){
        Session s=new Session(2);
        for(int i=1;i<=3;i++){
            s.order(cell(s,"W"));until(s,12*i);ok(s.keep()==i,"slot");
        }
        s.waitHere();
        byte[] before=s.save();ok(s.keep()==-1&&Arrays.equals(before,s.save()),"silent eviction");
        ok(s.keep(2)==2&&s.count==3,"replace");
        s=Session.load(s.save());ok(s.undo()==2&&s.undo()==3,"newest first");
        s.mute(1);ok(s.assisted&&!s.world.actors[1].enabled,"mute");
        s.mute(1);ok(!s.assisted&&s.world.actors[1].enabled,"restore");
        s.remove(1);ok(s.count==0&&s.undo()==-1,"remove");
    }
    static void frameClock(){
        for(int fps:new int[]{15,30,60,0}){
            Session s=Replay.read(Tower.room(2),"1 0 W\n0 90 P");
            RoomClock clock=new RoomClock();
            Random rng=new Random(14);
            long ns=0;
            clock.pump(ns,s);
            for(int frame=1;ns<30_000_000_000L;frame++){
                ns=fps==0?ns+1+rng.nextInt(92_000_000):frame*1_000_000_000L/fps;
                clock.pump(ns,s,session->same(session.world,session.seek(session.world.tick)));
                int expected=(int)Math.min(900,ns*30/1_000_000_000L);
                ok(s.world.tick==expected,"clock at "+ns);
            }
            s.retry();s.start();clock.reset();clock.pump(0,s);clock.pump(1_000_000_000L,s);
            clock.reset();clock.pump(60_000_000_000L,s);ok(s.world.tick==30,"no pause catch-up");
        }
    }
    static void branch(int tick){
        String base="1 0 W\n1 60 cut\n0 0 P\n0 90 X";
        Session s=Replay.read(Tower.room(2),base);
        until(s,900);
        byte[] before=s.tapes[1].bytes();
        int best=s.fastest[0][2];
        ok(s.branch(tick)&&s.assisted,"assist");
        s.waitHere();
        Session reference=Replay.read(Tower.room(2),"1 0 W\n1 60 cut\n"+(tick>0?"0 0 P\n":"")+"0 "+tick+" wait");
        until(reference,tick);
        while(!s.world.timeout){s.advance();reference.advance();same(s.world,reference.world);}
        ok(Arrays.equals(before,s.tapes[1].bytes())&&s.fastest[0][2]==best,"immutable");
        s.retry();ok(!s.assisted,"fresh retry");
    }
    public static void main(String[] args){
        guidance();cutAndCancel();doors();sharing();boundaries();persistence();management();frameClock();
        branch(0);branch(40);branch(90);
        System.out.println("Cut, cancel, gates, shared work, relay, last tick, restore, slots, clock and branch passed");
    }
}
