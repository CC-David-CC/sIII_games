package com.ksu.phonegames.game42;

import java.io.*;
import java.util.zip.CRC32;

/** Display-only history, kept entirely outside the set of cars in Drive.
 * Six quantized coordinates per pose at 10 Hz. Very long runs progressively
 * halve their sample rate to bound the private save and memory use. */
final class Ghost {
    private static final int MAGIC=0x47344731, LIMIT=4096, STRIDE=6;
    private short[] current,previous;
    private int step,count,previousStep,length,duration;
    private Car shape;
    boolean visible=true;

    void clear(){
        count=length=0;
        step=6;
        shape=null;
    }
    void start(Car car){
        clear();
        if(current==null)current=new short[LIMIT*STRIDE];
        sample(car,0);
    }
    void sample(Car a,long tick){
        if(current==null||tick%step!=0)return;
        if(count==LIMIT){
            for(int i=1;i<LIMIT/2;i++)System.arraycopy(current,i*2*STRIDE,current,i*STRIDE,STRIDE);
            count/=2;
            step*=2;
        }
        int k=STRIDE*count++;
        current[k++]=(short)Math.round(a.x*80);
        current[k++]=(short)Math.round(a.y*100);
        current[k++]=(short)Math.round(a.z*80);
        current[k++]=(short)Math.round(Chase.wrap(a.yaw)*10000);
        current[k++]=(short)Math.round(Chase.wrap(a.pitch)*10000);
        current[k]=(short)Math.round(Chase.wrap(a.roll)*10000);
    }
    byte[] save(int event,int model,int total)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        DataOutputStream out=new DataOutputStream(bytes);
        out.writeInt(MAGIC);out.writeInt(Tape.WORLD);out.writeInt(Tape.TUNE);
        out.writeInt(event);out.writeInt(model);out.writeInt(total);
        out.writeInt(step);out.writeInt(count);
        for(int i=0;i<count*STRIDE;i++)out.writeShort(current[i]);
        CRC32 crc=new CRC32();crc.update(bytes.toByteArray());
        out.writeInt((int)crc.getValue());
        return bytes.toByteArray();
    }
    boolean load(byte[] data,int event,int model,int best){
        length=0;
        if(data==null||data.length<36||data.length>36+LIMIT*STRIDE*2)return false;
        try{
            DataInputStream in=new DataInputStream(new ByteArrayInputStream(data));
            if(in.readInt()!=MAGIC||in.readInt()!=Tape.WORLD||in.readInt()!=Tape.TUNE||
                in.readInt()!=event||in.readInt()!=model||in.readInt()!=best)return false;
            previousStep=in.readInt();int n=in.readInt();
            if(previousStep<6||n<2||n>LIMIT||data.length!=36+n*STRIDE*2)return false;
            if(previous==null)previous=new short[LIMIT*STRIDE];
            for(int i=0;i<n*STRIDE;i++)previous[i]=in.readShort();
            CRC32 crc=new CRC32();crc.update(data,0,data.length-4);
            if((int)crc.getValue()!=in.readInt())return false;
            length=n;duration=best;shape=new Car(model);
            return true;
        }catch(IOException invalid){return false;}
    }
    boolean ready(){return length>0;}
    private double mix(int k,double t){
        int a=previous[k],b=previous[k+STRIDE];
        return a+(b-a)*t;
    }
    void draw(Batch b,long tick){
        if(!visible||length==0||tick>duration)return;
        int j=(int)Math.min(tick/previousStep,length-2);
        int k=j*STRIDE;
        double t=Math.min(1,tick/(double)previousStep-j);
        double yaw=previous[k+3]*.0001;
        yaw+=t*Chase.wrap(previous[k+3+STRIDE]*.0001-yaw);
        b.frame(mix(k,t)/80,mix(k+1,t)/100,mix(k+2,t)/80,yaw,
            mix(k+4,t)*.0001,mix(k+5,t)*.0001);
        double w=shape.width,h=shape.height,l=shape.length;
        b.box(0,h*.38,0,w,h*.48,l,0x63f5f6);
        b.box(0,h*.788,-l*.065,w*.85,h*.32,l*.53,0xc1faff);
        for(int i=0;i<4;i++)b.box(((i&1)==0?-.5:.5)*shape.track,shape.radius,(i<2?.5:-.5)*shape.wheelbase,
            .22,2*shape.radius,2*shape.radius,0x2791be);
    }
}
