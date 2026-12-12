package com.ksu.phonegames.otter_rapids;

import java.io.Serializable;

/** River time stops beside a waiting friend in gentle mode. */
final class River implements Serializable {
    private static final long serialVersionUID=1L;
    static final int READY=0,PLAY=1,HOME=2,RETRY=3;
    static final int FRIEND=0,STAR=1,GAP=2;
    static final int LEFT=59,RIGHT=301,BOAT=411;
    static final double STEP=1./120;
    static final String[] NAMES={"Tangerine pool","Apple brook","Melon meadow","Firefly bend","Berry falls","Moonbeam rapids"};
    // First digit is a friend, star or opening. Subsequent digits are foam.
    static final String[] MAPS={
        "d2 s1 d0 s2 d4 s3 d2",
        "d1 s0 d13 g2 s40 d31 s2 d0",
        "d3 s4 g20 d02 s14 d31 g2 s02 d2",
        "d1 s24 d40 g21 d03 s24 g302 d41 s24 d0",
        "d3 s10 d20 g413 d24 s03 g214 d43 s20 d14",
        "d2 s03 g214 d41 d20 s31 g024 d23 g413 s24 d03 d21"
    };
    static final int[] PERIOD={1800,1660,1510,1390,1280,1180};
    static final int[] SPEED={104,115,125,138,150,164};
    static int lane(int n){return 68+56*n;}
    static double clamp(double x){return Math.max(LEFT,Math.min(RIGHT,x));}
    // Android's accelerometer reads negative X when the right edge is lowered.
    static double lean(double ax,double neutral){
        double d=neutral-ax;
        return clamp(180+Math.copySign(Math.max(0,Math.abs(d)-.19)*46,d));
    }
    static final class Row implements Serializable {
        final int type,lane;
        final int[] foam;
        final double time;
        boolean taken,bumped;
        Row(String data,double time){
            this.time=time;
            type=data.charAt(0)=='d'?FRIEND:data.charAt(0)=='s'?STAR:GAP;
            lane=data.charAt(1)-'0';
            foam=new int[data.length()-2];
            for(int i=2;i<data.length();i++)foam[i-2]=River.lane(data.charAt(i)-'0');
        }
    }
    final int level;
    final boolean gentle;
    final Row[] rows;
    final double speed,period;
    final int total,needed;
    int state,ducks,stars,hearts=3,splashes;
    double x=180,target=180,time,acc,wet,spark;
    boolean waiting;
    River(int level,boolean gentle){
        this.level=level;
        this.gentle=gentle;
        String[] route=MAPS[level].split(" ");
        period=gentle?2.12:PERIOD[level]/1000.;
        speed=gentle?88:SPEED[level];
        rows=new Row[route.length];
        int n=0;
        for(int i=0;i<rows.length;i++){
            Row row=new Row(route[i],(gentle?3.6:2.6)+period*i);
            rows[i]=row;
            if(row.type==FRIEND)n++;
        }
        total=n;needed=gentle?n:n-1;
    }
    double y(Row row){return BOAT+(time-row.time)*speed;}
    double position(Row row){
        double wiggle=gentle || level<2?0:(level==2?7:13)*Math.sin(time*1.72+row.time);
        return lane(row.lane)+wiggle;
    }
    double familyY(){return y(rows[rows.length-1])-speed*1.55;}
    void steer(double dest){
        target=clamp(dest);
        if(state==READY)state=PLAY;
    }
    void advance(double dt){
        if(state!=PLAY)return;
        acc+=dt;
        while(acc>=STEP && state==PLAY){tick();acc-=STEP;}
    }
    private void tick(){
        double move=(gentle?235:315)*STEP;
        double current=level>=3 && !gentle?9*Math.sin(2.5*time):0;
        double dx=clamp(target+current)-x;
        x+=Math.min(move,Math.max(-move,dx));
        spark=Math.max(0,spark-STEP);
        wet=Math.max(0,wet-STEP);
        if(!waiting)time+=STEP;
        waiting=false;
        for(Row row:rows){
            double dy=(time-row.time)*speed;
            if(Math.abs(dy)>50)continue;
            if(!row.bumped && wet<=0){
                for(int fx:row.foam){
                    double delta=x-fx;
                    if(delta*delta+dy*dy<31*31){
                        row.bumped=true;wet=.75;splashes++;
                        if(!gentle && --hearts==0){state=RETRY;return;}
                        break;
                    }
                }
            }
            if(!row.taken && row.type!=GAP){
                double delta=position(row)-x;
                double reach=row.type==FRIEND?42:35;
                if(delta*delta+dy*dy<reach*reach){
                    row.taken=true;
                    spark=.55;
                    if(row.type==FRIEND)ducks++;else stars++;
                }else if(gentle && row.type==FRIEND && dy>=0)waiting=true;
            }
        }
        if(familyY()>=BOAT-25)state=ducks>=needed?HOME:RETRY;
    }
}
