package com.ksu.phonegames.keeper41;

import java.util.Arrays;

/** State at tick t includes ticks 0 through t-1. All actors sample the same door snapshot. */
final class Loop {
    static final int STEP=12,END=900,IDLE=0,WALK=1,BLOCKED=2,WORK=3;
    static final class Actor {
        final int slot;
        boolean enabled;
        int cell,to,step,goal,job,blocked,mode,cursor,facing;
        Actor(int slot){this.slot=slot;}
        void reset(int entry,boolean active){
            enabled=active;cell=to=entry;step=cursor=0;mode=IDLE;goal=job=blocked=-1;facing=2;
        }
        float x(Room r){return r.x(cell)+(r.x(to)-r.x(cell))*step/(float)STEP;}
        float y(Room r){return r.y(cell)+(r.y(to)-r.y(cell))*step/(float)STEP;}
    }
    final Room room;
    final Actor[] actors={new Actor(0),new Actor(1),new Actor(2),new Actor(3)};
    final boolean[] power,occupied;
    final int[] charge,clearance,remaining,workers;
    int tick;
    boolean won,timeout;
    Loop(Room room){
        this.room=room;
        int n=room.nodes.length;
        power=new boolean[n];occupied=new boolean[n];
        charge=new int[n];clearance=new int[n];remaining=new int[n];workers=new int[n];
    }
    void reset(Tape[] tapes,boolean[] muted){
        tick=0;won=timeout=false;
        Arrays.fill(power,false);Arrays.fill(occupied,false);
        Arrays.fill(charge,0);Arrays.fill(clearance,0);Arrays.fill(remaining,0);Arrays.fill(workers,0);
        for(Actor a:actors)a.reset(room.entry,tapes[a.slot]!=null&&!muted[a.slot]);
        for(int i=0;i<power.length;i++){
            Room.Node n=room.nodes[i];
            if(n.kind==Room.TIDE)power[i]=n.phase<n.duration;
        }
    }
    private void move(Actor a,Tape t){
        while(a.cursor<t.size&&t.tick[a.cursor]==tick){
            a.goal=t.cell[a.cursor];a.job=t.job[a.cursor++];
        }
        a.mode=IDLE;a.blocked=-1;
        if(a.step==0&&a.goal>=0&&a.goal!=a.cell){
            int v=room.next(a.cell,a.goal);
            int d=room.door(a.cell,v);
            a.facing=v==a.cell-1?3:v==a.cell+1?1:v<a.cell?0:2;
            if(d>=0&&!power[d]){a.blocked=d;a.mode=BLOCKED;}
            else a.to=v;
        }
        if(a.to!=a.cell){
            if(++a.step==STEP){a.cell=a.to;a.step=0;}
            else{
                a.mode=WALK;int door=room.door(a.cell,a.to);
                if(door>=0)clearance[door]++;
                return;
            }
        }
        int j=room.at[a.cell];
        if(j<0)return;
        int kind=room.nodes[j].kind;
        if(kind==Room.PLATE || (kind==Room.WINCH&&a.goal==a.cell&&a.job==j)){
            occupied[j]=true;workers[j]|=1<<a.slot;
            if(a.mode==IDLE)a.mode=WORK;
        }
    }
    int lit(int i){
        int n=0;
        for(int s:room.nodes[i].inputs)if(power[s])n++;
        return n;
    }
    private void resolve(int i){
        Room.Node n=room.nodes[i];
        switch(n.kind){
            case Room.PLATE:power[i]=occupied[i];break;
            case Room.WINCH:
                if(occupied[i]){
                    if(charge[i]<n.duration)charge[i]++;
                    if(charge[i]==n.duration){power[i]=true;remaining[i]=n.decay;}
                }else if(n.decay>0){
                    if(remaining[i]>0){
                        remaining[i]--;
                        charge[i]=(remaining[i]*n.duration+n.decay-1)/n.decay;
                        power[i]=remaining[i]>0;
                    }else if(charge[i]>0)charge[i]--;
                }else if(!power[i])charge[i]=0;
                break;
            case Room.RELAY:
                if(!power[i]){
                    charge[i]=lit(i)==n.inputs.length?charge[i]+1:0;
                    power[i]=charge[i]==n.duration;
                }
                break;
            case Room.TIDE:power[i]=(tick+1+n.phase)%n.period<n.duration;break;
            default:power[i]=lit(i)==n.inputs.length;
        }
    }
    void step(Tape[] tapes){
        if(tick>=END||won)return;
        Arrays.fill(occupied,false);Arrays.fill(clearance,0);Arrays.fill(workers,0);
        for(Actor a:actors)if(a.enabled)move(a,tapes[a.slot]);
        for(int i=0;i<power.length;i++)resolve(i);
        for(Actor a:actors)if(a.slot==0&&a.enabled&&a.step==0&&a.cell==room.exit&&power[room.at[room.exit]])won=true;
        tick++;timeout=tick==END&&!won;
    }
}
