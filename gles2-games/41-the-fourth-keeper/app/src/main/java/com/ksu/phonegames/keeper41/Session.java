package com.ksu.phonegames.keeper41;

import java.util.Arrays;

/** Tapes, attempts and observations. All operations run on the owner thread. */
final class Session {
    final Room room;
    final Loop world,review;
    final Tape[] tapes=new Tape[4];
    final boolean[] muted=new boolean[4];
    final byte[][] history=new byte[4][Loop.END];
    final int[][] fewest=new int[2][13],fastest=new int[2][13];
    boolean started,assisted;
    // Ordered occupied slots, oldest first. Replacing a tape makes it the newest.
    final int[] age=new int[3];
    int count;
    Session(int floor){this(Tower.room(floor));}
    Session(Room room){
        this.room=room;world=new Loop(room);review=new Loop(room);
        for(int i=0;i<2;i++){
            Arrays.fill(fewest[i],-1);
            Arrays.fill(fastest[i],-1);
        }
        retry();
    }
    Session select(int floor){
        Session s=new Session(floor);
        for(int i=0;i<2;i++){
            System.arraycopy(fewest[i],0,s.fewest[i],0,13);
            System.arraycopy(fastest[i],0,s.fastest[i],0,13);
        }
        return s;
    }
    boolean solved(int floor){return fastest[0][floor]>=0||fastest[1][floor]>=0;}
    int playing(){
        int n=0;
        for(int i=1;i<=3;i++)if(tapes[i]!=null&&!muted[i])n++;
        return n;
    }
    void retry(){
        tapes[0]=new Tape(room,0);started=false;assisted=false;
        for(int i=1;i<=3;i++)assisted|=muted[i];
        rebuild(0);
    }
    void start(){if(!world.won&&!world.timeout)started=true;}
    boolean order(int cell){
        if(world.won||world.timeout||!room.floorCell(cell))return false;
        int j=room.at[cell];
        if(j>=0&&room.nodes[j].kind!=Room.WINCH)j=-1;
        if(!tapes[0].add(room,world.tick,cell,j))return false;
        start();return true;
    }
    boolean waitHere(){
        if(world.won||world.timeout||!tapes[0].add(room,world.tick,-1,-1))return false;
        start();return true;
    }
    private void advanceWorld(){
        world.step(tapes);
        for(Loop.Actor a:world.actors)history[a.slot][world.tick-1]=(byte)a.mode;
    }
    void advance(){
        if(!started||world.won||world.timeout)return;
        advanceWorld();
        tapes[0].cut=world.tick;
        if(world.won&&room.floor<=12){
            int i=assisted?1:0,f=room.floor;
            if(fewest[i][f]<0||playing()<fewest[i][f])fewest[i][f]=playing();
            if(fastest[i][f]<0||world.tick<fastest[i][f])fastest[i][f]=world.tick;
        }
    }
    int keep(){
        for(int i=1;i<=3;i++)if(tapes[i]==null)return keep(i);
        return -1;
    }
    int keep(int slot){
        if(slot<1||slot>3||world.won||tapes[0].size==0)return -1;
        Tape replacement=tapes[0].copy(room,slot,Loop.END);
        if(tapes[slot]!=null)forget(slot);
        tapes[slot]=replacement;age[count++]=slot;
        muted[slot]=false;retry();return slot;
    }
    private void forget(int slot){
        int i=0;
        while(i<count&&age[i]!=slot)i++;
        if(i==count)throw new IllegalStateException("No tape in "+slot);
        for(;i<count-1;i++)age[i]=age[i+1];
        age[--count]=0;tapes[slot]=null;muted[slot]=false;
    }
    boolean remove(int slot){
        if(slot<1||slot>3||tapes[slot]==null)return false;
        forget(slot);retry();return true;
    }
    int undo(){
        if(count==0)return -1;
        int slot=age[count-1];remove(slot);return slot;
    }
    boolean mute(int slot){
        if(slot<1||slot>3||tapes[slot]==null)return false;
        muted[slot]=!muted[slot];retry();return true;
    }

    /** Reconstruct only in scratch memory. The display can also preview a future loop. */
    Loop seek(int tick){
        review.reset(tapes,muted);
        while(review.tick<tick&&!review.won&&!review.timeout)review.step(tapes);
        return review;
    }
    void rebuild(int tick){
        for(byte[] row:history)Arrays.fill(row,(byte)0);
        world.reset(tapes,muted);
        while(world.tick<tick&&!world.won&&!world.timeout)advanceWorld();
    }
    boolean canBranch(int tick){
        return tick>=0 && tick<=world.tick && tick<Loop.END && !(world.won && tick==world.tick);
    }
    boolean branch(int tick){
        if(!canBranch(tick))return false;
        tapes[0]=tapes[0].copy(room,0,tick);
        tapes[0].cut=tick;started=true;assisted=true;
        rebuild(tick);return true;
    }
    byte[] save(){return Archive.encode(this);}
    static Session load(byte[] bytes){return Archive.decode(bytes);}

    // The UI may cache these strings. Logic never reads them.
    private String target(int c){
        if(c<0)return "Wait";
        if(c==room.entry)return "Clock";
        int id=room.at[c];
        if(id>=0)return room.nodes[id].name;
        return "Tile "+(room.x(c)+1)+", "+(room.y(c)+1);
    }
    String describe(Loop w,int slot){
        Loop.Actor a=w.actors[slot];
        if(!a.enabled)return muted[slot]?"Muted for practice":"Empty tape";
        if(a.blocked>=0){
            Room.Node door=room.nodes[a.blocked];
            if(door.kind==Room.TIDE)return status(w,a.blocked);
            return "Waiting for "+door.name+" • "+w.lit(a.blocked)+"/"+door.inputs.length+" lit";
        }
        if(a.mode==Loop.WORK)return "Holding "+target(a.cell);
        if(a.step>0&&a.goal<0)return "Stopping on "+target(a.to);
        if(a.goal>=0&&a.goal!=a.cell)return "Walking to "+target(a.goal);
        return "At "+target(a.cell);
    }
    String nextOrder(Loop w,int slot){
        Tape t=tapes[slot];
        if(t==null)return "Empty tape";
        int k=w.actors[slot].cursor;
        if(k>=t.size)return "Last order holds";
        return (t.tick[k]/3/10)+"."+(t.tick[k]/3%10)+" s • "+target(t.cell[k]);
    }
    String status(Loop w,int i){
        Room.Node n=room.nodes[i];
        String name=n.name+" • ";
        if(n.kind==Room.TIDE){
            int phase=(w.tick+n.phase)%n.period;
            int time=(phase<n.duration?n.duration:n.period)-phase;
            return name+(w.power[i]?"Closes":"Opens")+" in "+((time+29)/30)+" s";
        }
        if(n.kind==Room.PLATE)return name+(w.power[i]?"Pressed":"Stand here");
        if(n.kind==Room.WINCH){
            if(w.power[i]&&n.decay==0)return name+"Locked";
            if(w.power[i]&&n.decay>1&&!w.occupied[i])return name+((w.remaining[i]+29)/30)+" s left";
            if(n.duration>1)return name+(w.charge[i]*100/n.duration)+"%";
            return name+(w.occupied[i]?"Turning":"Tap to turn");
        }
        if(n.kind==Room.RELAY&&w.power[i])return name+"Locked";
        if(n.kind==Room.SHUTTER&&w.clearance[i]>0&&!w.power[i])return name+"Closing";
        return name+w.lit(i)+"/"+n.inputs.length+" lit";
    }
    String unfinished(){
        int n=room.at[room.exit];
        if(world.power[n])return "Reach the "+room.nodes[n].name;
        for(Loop.Actor a:world.actors)if(a.blocked>=0)return describe(world,a.slot);
        for(int i:room.nodes[n].inputs)if(!world.power[i])return status(world,i);
        return status(world,n);
    }
    String hint(int level){return Tower.hint(room.floor,level);}
}
