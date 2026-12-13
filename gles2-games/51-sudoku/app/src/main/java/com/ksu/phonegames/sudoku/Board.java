package com.ksu.phonegames.sudoku;

import java.io.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.zip.CRC32;

/** One independent playthrough. Clues are never writable. */
public final class Board {
    public static final int NOTE = 16, ERASE = 32, FILL = 33;
    private static final int HISTORY = 512, VERSION = 0x53554401;
    public final Puzzle puzzle;
    private final int cells;
    private final ArrayList<Frame> history = new ArrayList<>();
    private int cursor, assists;
    public int selected;
    public boolean pencil, zoom;
    public long elapsedMs;

    private static final class Frame {
        final int[] value, notes;
        final int cell, command;
        Frame(int[] value, int[] notes, int cell, int command) {
            this.value=value;
            this.notes=notes;
            this.cell=cell;
            this.command=command;
        }
    }

    public Board(Puzzle p) {
        puzzle=p;
        cells=p.size*p.size;
        history.add(new Frame(p.start(),new int[cells],0,0));
        for(int i=0;i<cells;i++)if(p.given(i)<0) {selected=i;break;}
    }
    private Frame frame(){ return history.get(cursor); }
    public int value(int i){ return frame().value[i]; }
    public int notes(int i){ return frame().notes[i]; }
    public int options(int i){ return puzzle.available(frame().value,i); }
    public boolean conflict(int i){ return value(i)>=0 && (options(i)&(1<<value(i)))==0; }
    public boolean wrong(int i){ return value(i)>=0 && value(i)!=puzzle.solution(i); }
    public int firstWrong(){
        for(int i=0;i<cells;i++) if(wrong(i))return i;
        return -1;
    }
    public int left(){
        int count=0;
        for(int d:frame().value)if(d<0)count++;
        return count;
    }
    public boolean solved(){ return left()==0 && firstWrong()<0; }
    public int assists(){ return assists; }
    public void usedHelp(){ if(assists<1_000_000)assists++; }

    /** Return a deduction, or identify a blocking entry before reasoning further. */
    public Puzzle.Step hint() {
        int bad=firstWrong();
        if(bad>=0)return new Puzzle.Step(bad,-1,"mistake");
        return puzzle.step(frame().value);
    }
    public boolean canUndo(){return cursor>0;}
    public boolean canRedo(){return cursor+1<history.size();}
    public boolean undo(){
        if(!canUndo())return false;
        selected=frame().cell;
        cursor--;
        return true;
    }
    public boolean redo(){
        if(!canRedo())return false;
        cursor++;
        selected=frame().cell;
        return true;
    }
    public boolean play(int target, int command) {
        int n=puzzle.size;
        if(target<0 || target>=cells || command<0 || command>FILL || solved())return false;
        if(command!=FILL && puzzle.given(target)>=0)return false;
        int[] v=frame().value.clone(), notes=frame().notes.clone();
        if(command==FILL){
            for(int i=0;i<cells;i++) notes[i]=v[i]<0 ? options(i) : 0;
        }else if(command==ERASE){
            v[target]=-1;
            notes[target]=0;
        }else if(command>=NOTE){
            int digit=command-NOTE;
            if(digit>=n || v[target]>=0)return false;
            notes[target]^=1<<digit;
        }else{
            if(command>=n || v[target]==command)return false;
            v[target]=command;
            notes[target]=0;
            for(int i=0;i<cells;i++)if(puzzle.peers(i,target))notes[i]&=~(1<<command);
        }
        if(Arrays.equals(v,frame().value)&&Arrays.equals(notes,frame().notes))return false;
        while(canRedo())history.remove(history.size()-1);
        history.add(new Frame(v,notes,target,command));
        cursor++;
        if(cursor>HISTORY){ history.remove(0); cursor--; }
        selected=target;
        return true;
    }

    /** Store one base position and the exact actions, including the redo branch. */
    public byte[] encode() {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeInt(VERSION);
            out.writeInt(puzzle.id);
            out.writeInt(Arrays.hashCode(puzzle.start()));
            out.writeLong(elapsedMs);
            out.writeInt(assists);
            out.writeByte(selected);
            out.writeBoolean(pencil);
            out.writeBoolean(zoom);
            Frame base=history.get(0);
            for(int i=0;i<cells;i++){
                out.writeByte(base.value[i]);
                out.writeShort(base.notes[i]);
            }
            out.writeShort(cursor);
            out.writeShort(history.size()-1);
            for(int i=1;i<history.size();i++) {
                out.writeByte(history.get(i).cell);
                out.writeByte(history.get(i).command);
            }
            CRC32 crc=new CRC32();
            crc.update(bytes.toByteArray());
            out.writeInt((int)crc.getValue());
            return bytes.toByteArray();
        }catch(IOException e){ throw new AssertionError(e); }
    }
    public static Board restore(Puzzle p,byte[] data) {
        if(data==null || data.length<35 || data.length>2048)return null;
        try{
            CRC32 crc=new CRC32();
            crc.update(data,0,data.length-4);
            DataInputStream tail=new DataInputStream(new ByteArrayInputStream(data,data.length-4,4));
            if(tail.readInt()!=(int)crc.getValue())return null;
            DataInputStream in=new DataInputStream(new ByteArrayInputStream(data,0,data.length-4));
            if(in.readInt()!=VERSION || in.readInt()!=p.id || in.readInt()!=Arrays.hashCode(p.start()))return null;
            Board b=new Board(p);
            b.elapsedMs=in.readLong();
            b.assists=in.readInt();
            int selected=in.readUnsignedByte();
            b.pencil=in.readBoolean();
            b.zoom=in.readBoolean();
            if(selected>=b.cells || b.elapsedMs<0 || b.elapsedMs>1_000_000_000_000L ||
                    b.assists<0 || b.assists>1_000_000)return null;
            for(int i=0;i<b.cells;i++){
                int digit=in.readByte(), bits=in.readUnsignedShort();
                if(digit< -1 || digit>=p.size || bits>p.mask || (digit>=0 && bits!=0)
                        || (p.given(i)>=0 && digit!=p.given(i)))return null;
                b.frame().value[i]=digit;
                b.frame().notes[i]=bits;
            }
            int cursor=in.readUnsignedShort(), length=in.readUnsignedShort();
            if(cursor>length || length>HISTORY || in.available()!=length*2)return null;
            for(int k=0;k<length;k++) if(!b.play(in.readUnsignedByte(),in.readUnsignedByte()))return null;
            b.cursor=cursor;
            b.selected=selected;
            return b;
        }catch(IOException invalid){ return null; }
    }
}
