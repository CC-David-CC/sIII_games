package com.ksu.phonegames.game42;

import java.io.*;
import java.util.ArrayList;

/** One record per command change. A state digest every second localizes divergence.
 * Checkpoints only diagnose playback, they never update a simulated pose. */
final class Tape {
    static final int MAGIC=0x47343201, WORLD=1,TUNE=1;
    int model,event,duration,position,check,firstMismatch=-1;
    long seed;
    boolean busy,practice;
    double x,y,z,yaw;
    final ArrayList<Key> keys=new ArrayList<>();
    final ArrayList<long[]> probes=new ArrayList<>();
    static final class Key {
        final Controls value=new Controls();
        int tick;
        boolean same(Controls c){
            return c.gas==value.gas&&c.brake==value.brake&&c.hand==value.hand&&c.steer==value.steer&&
                c.look==value.look&&c.reverse==value.reverse;
        }
    }
    private Tape(){}
    Tape(Drive d){
        model=d.model;event=d.race.id;practice=d.race.practice;
        busy=d.count>1;seed=d.seed;x=d.player.x;y=d.player.y;z=d.player.z;yaw=d.player.yaw;
    }
    void init(Drive d){
        d.start(model,x,y,z,yaw);
        d.race=new Race(event,practice);
        if(busy)d.traffic(seed);
        position=check=0;firstMismatch=-1;
    }
    static long hash(Drive d){
        long h=0xcbf29ce484222325L;
        for(int i=0;i<d.count;i++){
            Car a=d.cars[i];
            h=mix(mix(mix(mix(h,a.x),a.y),a.z),a.yaw);
            h=mix(mix(mix(mix(h,a.vx),a.vy),a.vz),a.yawRate);
            h=mix(mix(mix(h,a.pitch),a.roll),a.steer);
            h=(h^a.deck)*1099511628211L;
        }
        return h^d.race.index^((long)d.race.time<<8)^((long)d.race.penalty<<40);
    }
    static long mix(long h,double x){return (h^Math.round(x*10000))*1099511628211L;}
    void add(Drive d,Controls c){
        if(duration%60==0)probes.add(new long[]{hash(d),Math.round(d.player.x*1000),
              Math.round(d.player.y*1000),Math.round(d.player.z*1000),Math.round(d.player.speed()*1000),d.race.index});
        if(keys.isEmpty()||!keys.get(keys.size()-1).same(c)){
            Key k=new Key();k.tick=duration;k.value.copy(c);keys.add(k);
        }
        duration++;
    }
    void read(Drive d,int tick,Controls out){
        if(tick%60==0 && tick<duration && firstMismatch<0 && hash(d)!=probes.get(tick/60)[0])firstMismatch=tick;
        if(tick>=duration){out.clear();out.brake=1;return;}
        while(position+1<keys.size()&&keys.get(position+1).tick<=tick)position++;
        out.copy(keys.get(position).value);
    }
    void save(File file)throws IOException{
        try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file)))){
            out.writeInt(MAGIC);out.writeInt(WORLD);out.writeInt(TUNE);
            out.writeInt(model);out.writeInt(event);out.writeBoolean(practice);out.writeBoolean(busy);out.writeLong(seed);
            out.writeDouble(x);out.writeDouble(y);out.writeDouble(z);out.writeDouble(yaw);
            out.writeInt(duration);out.writeInt(keys.size());
            for(Key k:keys){
                Controls c=k.value;out.writeInt(k.tick);
                out.writeDouble(c.steer);out.writeDouble(c.gas);out.writeDouble(c.brake);out.writeDouble(c.hand);
                out.writeBoolean(c.reverse);out.writeBoolean(c.look);
            }
            for(long[] probe:probes)for(long v:probe)out.writeLong(v);
        }
    }
    static Tape load(InputStream stream)throws IOException{
        Tape t=new Tape();
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(stream))){
            if(in.readInt()!=MAGIC||in.readInt()!=WORLD||in.readInt()!=TUNE)throw new IOException("Incompatible replay");
            t.model=in.readInt();t.event=in.readInt();t.practice=in.readBoolean();t.busy=in.readBoolean();t.seed=in.readLong();
            t.x=in.readDouble();t.y=in.readDouble();t.z=in.readDouble();t.yaw=in.readDouble();
            t.duration=in.readInt();int n=in.readInt();
            if(t.duration<=0||t.duration>180000||n<1||n>t.duration||t.model<0||t.model>2||t.event<0||t.event>6)throw new IOException("Invalid replay header");
            int prev=-1;
            for(int i=0;i<n;i++){
                Key k=new Key();k.tick=in.readInt();
                if(k.tick<=prev||k.tick>=t.duration||i==0&&k.tick!=0)throw new IOException("Input order");
                k.value.set(in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),in.readBoolean(),in.readBoolean());
                prev=k.tick;t.keys.add(k);
            }
            for(int j=0;j<t.duration;j+=60){
                long[] row=new long[6];for(int i=0;i<row.length;i++)row[i]=in.readLong();t.probes.add(row);
            }
        }
        return t;
    }
}
