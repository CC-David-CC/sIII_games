package com.ksu.phonegames.keeper41;

import java.nio.file.*;
import java.util.Arrays;
import java.util.Random;

/** Independent invariants for randomized tapes and small malformed external rooms. */
public final class WeatherTest {
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static int rewinds,blocked,invalid,conflicts,branches;
    private final StringBuilder log=new StringBuilder();
    private final int[] expected=new int[32],inside=new int[32];

    void verify(Loop w){
        Room r=w.room;
        Arrays.fill(expected,0);Arrays.fill(inside,0);
        for(Loop.Actor a:w.actors)if(a.enabled){
            check(r.floorCell(a.cell)&&r.floorCell(a.to),"Keeper on rock");
            int distance=Math.abs(r.x(a.cell)-r.x(a.to))+Math.abs(r.y(a.cell)-r.y(a.to));
            check(a.step>=0&&a.step<12&&distance==(a.step==0?0:1),"Transit geometry");
            if(a.step>0){
                int gate=r.door(a.cell,a.to);
                if(gate>=0)inside[gate]++;
            }else{
                int i=r.at[a.cell];
                if(i>=0){
                    int kind=r.nodes[i].kind;
                    if(kind==Room.PLATE||kind==Room.WINCH&&a.job==i)expected[i]|=1<<a.slot;
                }
            }
            if(a.blocked>=0){
                blocked++;
                check(a.step==0&&a.goal>=0&&r.door(a.cell,r.next(a.cell,a.goal))==a.blocked,"Wrong gate");
            }
        }
        for(int i=0;i<r.nodes.length;i++){
            Room.Node n=r.nodes[i];
            check(w.occupied[i]==(expected[i]!=0)&&w.workers[i]==expected[i],"False station occupancy");
            check(w.clearance[i]==inside[i],"Wrong number in doorway");
            check(w.charge[i]>=0&&w.charge[i]<=n.duration,"Illegal charge");
            if(n.kind==Room.PLATE)check(w.power[i]==w.occupied[i],"Ghost pressure");
            if(n.kind==Room.RELAY)check(w.power[i]==(w.charge[i]==n.duration),"Relay");
            if(n.kind==Room.TIDE)check(w.power[i]==((w.tick+n.phase)%n.period<n.duration),"Tide");
            if(n.kind==Room.SHUTTER||n.kind==Room.LIFT||n.kind==Room.BEACON){
                boolean all=true;
                for(int source:n.inputs)all&=w.power[source];
                check(w.power[i]==all,"Circuit");
            }
        }
        Loop.Actor live=w.actors[0];
        check(w.won==(live.enabled&&live.step==0&&live.cell==r.exit&&w.power[r.at[r.exit]]),"Illegal win");
    }
    void random(Session s,Random rng,int steps){
        s.start();
        for(int j=0;j<steps&&!s.world.won&&!s.world.timeout;j++){
            int t=s.world.tick;
            if(j==0||rng.nextInt(24)==0){
                int n=rng.nextInt(4)==0?3:1;
                if(n>1)conflicts++;
                for(int k=0;k<n;k++){
                    int c;
                    do{c=rng.nextInt(s.room.walk.length);}while(!s.room.floorCell(c));
                    if(rng.nextInt(8)==0)c=-1;
                    log.append(t).append(" ").append(c).append('\n');
                    check(c==-1?s.waitHere():s.order(c),"valid order rejected");
                }
            }
            if(rng.nextInt(19)==0){
                invalid++;
                int size=s.tapes[0].size;
                check(!s.order(0)&&!s.order(-1)&&!s.order(s.room.walk.length)&&size==s.tapes[0].size,"invalid order accepted");
            }
            for(Loop.Actor a:s.world.actors)if(a.enabled&&a.step==0&&a.goal>=0) {
                // Validate admission below against the previous power rather than current power.
                check(s.room.next(a.cell,a.goal)>=0,"Missing route");
            }
            long gates=0;
            for(int i=0;i<s.world.power.length;i++)if(s.world.power[i])gates|=1L<<i;
            s.advance();check(s.world.tick==t+1,"time");
            for(Loop.Actor a:s.world.actors)if(a.step==1){
                int g=s.room.door(a.cell,a.to);
                check(g<0||(gates&(1L<<g))!=0,"Closed-door admission");
            }
            verify(s.world);
        }
    }
    void run(int seed)throws Exception{
        Random rng=new Random(seed);
        int floor=seed%12+1;
        Session s=new Session(floor);
        log.setLength(0);log.append("floor ").append(floor).append(" seed ").append(seed).append('\n');
        for(int j=1;j<=3;j++){
            random(s,rng,15+rng.nextInt(145));
            if(s.world.won){
                s.retry();s.waitHere();log.append("retry wait\n");
            }
            log.append("cut ").append(s.world.tick).append('\n');
            check(s.keep()==j,"keep");rewinds++;
        }
        random(s,rng,300+rng.nextInt(601));
        int t=rng.nextInt(s.world.tick);
        Tape old=s.tapes[0];byte[][] before=new byte[4][];
        for(int i=1;i<4;i++)before[i]=s.tapes[i].bytes();
        log.append("branch ").append(t).append('\n');
        check(s.branch(t),"branch");branches++;
        int prefix=0;
        while(prefix<old.size&&old.tick[prefix]<t)prefix++;
        check(s.tapes[0].size==prefix,"future order leaked");
        for(int i=0;i<prefix;i++)check(s.tapes[0].tick[i]==old.tick[i]&&s.tapes[0].cell[i]==old.cell[i]&&
            s.tapes[0].job[i]==old.job[i],"prefix modified");
        random(s,rng,180);
        OrdersTest.same(s.world,s.seek(s.world.tick));
        for(int i=1;i<4;i++)check(Arrays.equals(before[i],s.tapes[i].bytes()),"echo modified");
    }
    static void reject(String text,String needle){
        try{Room.parse(text);}catch(IllegalArgumentException expected){
            check(expected.getMessage().contains(needle),expected.getMessage());return;
        }
        throw new AssertionError("Accepted bad map "+needle);
    }
    public static void main(String[] args)throws Exception{
        String data=Replay.file("tests/fixtures/west-window.room");
        reject(data.replace("5,3 4,3 K","5,3 4,3 Q"),"Unknown apparatus");
        reject(data.replace("Mast_drum 1,3","Mast_drum 6,1"),"Overlapping");
        reject(data.replace("5,3 4,3 K","5,3 1,3 K"),"adjacent");
        reject(data.replace("Foot_switch 6,1","Foot_switch 3,3"),"Self-locked");
        reject(data.replace("#.....@##","#..#..@##").replace("##...#.##","##.#.#.##"),"Unreachable");
        WeatherTest run=new WeatherTest();
        int first=args.length==0?0:Integer.parseInt(args[0]),count=args.length==0?1200:1;
        for(int seed=first;seed<first+count;seed++){
            try{run.run(seed);}catch(Exception|AssertionError problem){
                Path p=Path.of("build/first-failure.txt");
                Files.createDirectories(p.getParent());
                Files.writeString(p,run.log.toString());
                throw new AssertionError("Reproduce seed "+seed+" in "+p,problem);
            }
        }
        System.out.println(count+" seeded attempts, "+rewinds+" rewinds, "+branches+" branches, "+invalid+
            " rejected rock/outside sets, "+conflicts+" same-tick conflicts, "+blocked+" blocked keeper ticks");
    }
}
