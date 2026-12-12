package com.ksu.phonegames.paint_puddle;

import java.util.Arrays;
import java.io.*;
import java.util.zip.CRC32;

/** Pigment recipes are unordered. Every saved mark owns its exact pigment,
 * tool and stamp, independent of later changes to the palette. */
final class Puddle {
    static final int THIN=0, WIDE=1, STAMP=2, RUBBER=3;
    static final int[] PAINT={
        0xfff54859,0xffffd545,0xff3277df,0xffffffff,0xff272650,
        0xffff8939,0xff40b673,0xff965bd3,0xffff94b5,0xff83c8fa,0xffffc69b,
        0xffcde967,0xff2faaaa,0xffffb764,0xffeb608f,0xff9e98bb,0xff79503c
    };
    static final String[] RECIPE={"01","12","02","03","23","013","112","122","011","003","34","012"};
    static final String[] NAMES={"Orange","Leaf","Violet","Rose","Sky","Peach","Lime","Lagoon","Honey","Watermelon","Lilac","Cocoa"};
    final Sheet page=new Sheet();
    int solved,level,paint=0,custom=5,tool=WIDE,sticker;
    int attempts;
    String drops="";
    boolean complete(){return drops.length()==RECIPE[level].length();}
    boolean won(){return complete() && result()==level;}
    int result(){
        char[] a=drops.toCharArray();
        Arrays.sort(a);
        String key=new String(a);
        for(int i=0;i<RECIPE.length;i++)if(RECIPE[i].equals(key))return i;
        return -1;
    }
    int color(){
        if(drops.isEmpty())return 0xffe2f3fc;
        int match=result();
        if(match>=0)return PAINT[match+5];
        int r=0,g=0,b=0;
        for(char d:drops.toCharArray()){
            int c=PAINT[d-'0'];
            r+=(c>>16)&255;g+=(c>>8)&255;b+=c&255;
        }
        int n=drops.length();
        return 0xff000000|(r/n<<16)|(g/n<<8)|b/n;
    }
    boolean pour(int pigment){
        if(pigment<0 || pigment>4 || complete())return false;
        drops+=(char)('0'+pigment);
        if(won()){
            solved|=1<<level;
            paint=custom=level+5;
            sticker=level+1;
        }else if(complete())attempts++;
        return true;
    }
    String missing(){
        String rest=RECIPE[level];
        for(char d:drops.toCharArray()){
            int i=rest.indexOf(d);
            if(i>=0)rest=rest.substring(0,i)+rest.substring(i+1);
        }
        return rest;
    }
    void choose(int i){
        if(i<0 || i>=RECIPE.length)return;
        level=i;attempts=0;drops="";
    }
    void cycleStamp(){
        if(tool==STAMP)do{sticker=(sticker+1)%13;}while(sticker>0 && (solved&(1<<(sticker-1)))==0);
        tool=STAMP;
    }
    void recover(int level,int solved,int tool,int paint,int custom,int sticker,String drops,int attempts){
        this.solved=solved&4095;
        choose(level>=0 && level<RECIPE.length?level:0);
        if(tool>=0 && tool<4)this.tool=tool;
        if(paint>=0 && paint<PAINT.length)this.paint=paint;
        if(custom>=5 && custom<PAINT.length)this.custom=custom;
        if(sticker>=0 && sticker<=12 && (sticker==0 || (this.solved&(1<<(sticker-1)))!=0))this.sticker=sticker;
        if(drops!=null && drops.length()<=RECIPE[this.level].length() && drops.matches("[0-4]*"))this.drops=drops;
        this.attempts=Math.max(0,attempts);
        if(won())this.solved|=1<<this.level;
    }

    static final class Sheet {
        static final int MAX=32768, FIRST=1<<29, MAGIC=0x50445001;
        int[] ink=new int[128];
        int size,strokes;
        static int x(int p){return p&511;}
        static int y(int p){return p>>9&511;}
        static int pigment(int p){return p>>18&31;}
        static int tool(int p){return p>>23&3;}
        static int sticker(int p){return p>>25&15;}
        static boolean start(int p){return (p&FIRST)!=0;}
        boolean mark(int x,int y,int pigment,int tool,int sticker,boolean first){
            if(x<0 || x>330 || y<0 || y>324 || pigment<0 || pigment>=PAINT.length ||
                    tool<0 || tool>3 || sticker<0 || sticker>12 || size>=MAX)return false;
            if(!first){
                if(size==0)return false;
                int dx=x-x(ink[size-1]),dy=y-y(ink[size-1]);
                if(dx*dx+dy*dy<(tool==STAMP?38*38:4))return false;
            }
            if(size==ink.length)ink=Arrays.copyOf(ink,Math.min(MAX,size*2));
            ink[size++]=x|(y<<9)|(pigment<<18)|(tool<<23)|(sticker<<25)|(first?FIRST:0);
            if(first)strokes++;
            return true;
        }
        boolean undo(){
            if(size==0)return false;
            while(!start(ink[--size])){}
            strokes--;
            return true;
        }
        void clear(){size=strokes=0;}
        byte[] pack(){
            try {
                ByteArrayOutputStream bytes=new ByteArrayOutputStream(size*4+12);
                DataOutputStream out=new DataOutputStream(bytes);
                out.writeInt(MAGIC);out.writeInt(size);
                for(int i=0;i<size;i++)out.writeInt(ink[i]);
                CRC32 crc=new CRC32();
                crc.update(bytes.toByteArray());
                out.writeInt((int)crc.getValue());
                return bytes.toByteArray();
            } catch(IOException impossible){throw new AssertionError(impossible);}
        }
        boolean load(byte[] bytes){
            if(bytes==null || bytes.length<12 || bytes.length>MAX*4+12)return false;
            try {
                DataInputStream in=new DataInputStream(new ByteArrayInputStream(bytes));
                if(in.readInt()!=MAGIC)return false;
                int n=in.readInt();
                if(n<0 || n>MAX || bytes.length!=12+4*n)return false;
                int[] temp=new int[Math.max(128,n)];
                int count=0;
                for(int i=0;i<n;i++){
                    int p=temp[i]=in.readInt();
                    if(p>>>30!=0 || x(p)>330 || y(p)>324 || pigment(p)>=PAINT.length || sticker(p)>12)return false;
                    if(start(p))count++;
                    else if(i==0 || (p&0x1ffc0000)!=(temp[i-1]&0x1ffc0000))return false;
                }
                CRC32 crc=new CRC32();
                crc.update(bytes,0,bytes.length-4);
                if(in.readInt()!=(int)crc.getValue())return false;
                ink=temp;size=n;strokes=count;
                return true;
            }catch(IOException bad){return false;}
        }
    }
}
