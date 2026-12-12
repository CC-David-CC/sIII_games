package com.ksu.phonegames.keeper41;

import java.io.*;
import java.util.Arrays;

/** Append-only orders. A cut is editing metadata and does not halt the last order. */
final class Tape {
    static final int LIMIT=4096;
    final int slot,floor,revision;
    int size,cut;
    int[] tick=new int[8],cell=new int[8],job=new int[8];
    Tape(Room r,int slot){this.slot=slot;floor=r.floor;revision=r.revision;}
    boolean add(Room r,int t,int c,int j){
        if(size>=LIMIT||r.floor!=floor||r.revision!=revision||t<0||t>=Loop.END||size>0&&t<tick[size-1])return false;
        if(c!=-1&&!r.floorCell(c))return false;
        if(j!=-1&&(c<0||r.at[c]!=j||r.nodes[j].kind!=Room.WINCH))return false;
        if(size==tick.length){
            tick=Arrays.copyOf(tick,size*2);cell=Arrays.copyOf(cell,size*2);job=Arrays.copyOf(job,size*2);
        }
        tick[size]=t;cell[size]=c;job[size]=j;size++;cut=t;
        return true;
    }
    Tape copy(Room r,int newSlot,int before){
        Tape t=new Tape(r,newSlot);
        for(int i=0;i<size&&tick[i]<before;i++)if(!t.add(r,tick[i],cell[i],job[i]))
            throw new IllegalArgumentException("Incompatible tape");
        t.cut=Math.min(cut,before);return t;
    }
    void write(DataOutputStream out)throws IOException{
        out.writeInt(Room.RULES);out.writeInt(floor);out.writeInt(revision);out.writeInt(slot);
        out.writeInt(cut);out.writeInt(size);
        for(int i=0;i<size;i++){out.writeInt(tick[i]);out.writeInt(cell[i]);out.writeInt(job[i]);}
    }
    static Tape read(Room r,int slot,DataInputStream in)throws IOException{
        if(in.readInt()!=Room.RULES||in.readInt()!=r.floor||in.readInt()!=r.revision||in.readInt()!=slot)
            throw new IOException("Wrong tape revision or identity");
        Tape t=new Tape(r,slot);
        int cut=in.readInt(),size=in.readInt();
        if(size<0||size>LIMIT||cut<0||cut>Loop.END)throw new IOException("Invalid tape length");
        for(int i=0;i<size;i++)if(!t.add(r,in.readInt(),in.readInt(),in.readInt()))
            throw new IOException("Invalid order");
        if(t.cut>cut)throw new IOException("Order after cut");
        t.cut=cut;return t;
    }
    byte[] bytes(){
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try{write(new DataOutputStream(out));}catch(IOException impossible){throw new AssertionError(impossible);}
        return out.toByteArray();
    }
}
