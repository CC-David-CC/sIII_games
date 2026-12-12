package com.ksu.phonegames.keeper41;

import java.io.*;
import java.util.zip.CRC32;

/** Separate checksummed blocks keep a bad or obsolete tape from taking records with it. */
final class Archive {
    static final int MAGIC=0x4b343101;
    private static void block(DataOutputStream dest,byte[] bytes)throws IOException{
        CRC32 crc=new CRC32();
        crc.update(bytes);
        dest.writeInt(bytes.length);dest.write(bytes);dest.writeInt((int)crc.getValue());
    }
    private static DataInputStream block(DataInputStream src)throws IOException{
        int size=src.readInt();
        if(size<0||size>210000||src.available()<size+4)throw new IOException("Incomplete block");
        byte[] bytes=new byte[size];src.readFully(bytes);
        CRC32 crc=new CRC32();crc.update(bytes);
        if(src.readInt()!=(int)crc.getValue())throw new IOException("Checksum failed");
        return new DataInputStream(new ByteArrayInputStream(bytes));
    }
    static byte[] encode(Session s){
        try{
            ByteArrayOutputStream record=new ByteArrayOutputStream(),body=new ByteArrayOutputStream(),bytes=new ByteArrayOutputStream();
            DataOutputStream out=new DataOutputStream(bytes),scores=new DataOutputStream(record),session=new DataOutputStream(body);
            out.writeInt(MAGIC);
            scores.writeInt(s.room.floor);
            for(int i=0;i<2;i++)for(int j=1;j<=12;j++){
                scores.writeInt(s.fewest[i][j]);scores.writeInt(s.fastest[i][j]);
            }
            block(out,record.toByteArray());
            session.writeInt(s.world.tick);session.writeBoolean(s.started);session.writeBoolean(s.assisted);
            session.writeByte(s.count);
            s.tapes[0].write(session);
            for(int i=0;i<s.count;i++){
                int slot=s.age[i];
                session.writeByte(slot);session.writeBoolean(s.muted[slot]);s.tapes[slot].write(session);
            }
            block(out,body.toByteArray());
            return bytes.toByteArray();
        }catch(IOException impossible){throw new AssertionError(impossible);}
    }
    private static boolean flag(DataInputStream in)throws IOException{
        int v=in.readUnsignedByte();
        if(v>1)throw new IOException("Invalid flag");
        return v==1;
    }
    static Session decode(byte[] data){
        if(data==null)return null;
        DataInputStream in=new DataInputStream(new ByteArrayInputStream(data));
        Session s;
        try{
            if(in.readInt()!=MAGIC)return null;
            DataInputStream scores=block(in);
            int floor=scores.readInt();
            if(floor<1||floor>12)return null;
            s=new Session(floor);
            for(int i=0;i<2;i++)for(int j=1;j<=12;j++){
                int n=scores.readInt(),tick=scores.readInt();
                if(n< -1||n>3||tick< -1||tick==0||tick>Loop.END||(n<0)!=(tick<0))return null;
                s.fewest[i][j]=n;s.fastest[i][j]=tick;
            }
            if(scores.available()!=0)return null;
        }catch(IOException|IllegalArgumentException e){return null;}
        try{
            DataInputStream body=block(in);
            int tick=body.readInt();
            s.started=flag(body);s.assisted=flag(body);s.count=body.readUnsignedByte();
            if(s.count>3||tick<0||tick>Loop.END||tick>0&&!s.started)throw new IOException("Invalid progress");
            Tape live=s.tapes[0]=Tape.read(s.room,0,body);
            if(live.cut!=tick||!s.started&&live.size>0)throw new IOException("Invalid live tape");
            for(int i=0;i<s.count;i++){
                int slot=body.readUnsignedByte();
                if(slot<1||slot>3||s.tapes[slot]!=null)throw new IOException("Duplicate echo");
                s.age[i]=slot;s.muted[slot]=flag(body);
                if(s.muted[slot]&&!s.assisted)throw new IOException("Muted echo in ranked run");
                s.tapes[slot]=Tape.read(s.room,slot,body);
                if(s.tapes[slot].size==0)throw new IOException("Empty echo");
            }
            if(body.available()!=0||in.available()!=0)throw new IOException("Extra bytes");
            s.rebuild(tick);
            if(s.world.tick!=tick)throw new IOException("Past win");
            return s;
        }catch(IOException e){
            return s.select(s.room.floor);
        }
    }
}
