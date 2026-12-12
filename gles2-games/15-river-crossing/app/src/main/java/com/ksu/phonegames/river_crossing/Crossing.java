package com.ksu.phonegames.river_crossing;

import java.io.Serializable;

/** Board coordinates in cells. Lane centers are integral rows, x is measured
 * continuously from the left edge. The frog lands at tile centers. */
final class Crossing implements Serializable {
    private static final long serialVersionUID=1;
    static final int UP=0,RIGHT=1,DOWN=2,LEFT=3;
    static final int PLAY=0,WON=1,LOST=2;
    static final int NONE=0,CAR=1,WATER=2,DRIFT=3;
    static final double STEP=1.0/120,HOP=.175,RADIUS=.33;
    static final int[] FIREFLY_ROW={3,3,3,6,3};
    static final int[] FIREFLY_COL={5,2,7,1,7};
    static final int[] FLAG={4,3,6,2,7};
    static final class Lane {
        final boolean river;
        final double speed,spacing,half,initial;
        Lane(boolean water,double speed,double spacing,double half,double initial){
            this.river=water;this.speed=speed;this.spacing=spacing;
            this.half=half;this.initial=initial;
        }
        double first(double t){
            double v=initial+t*speed;
            return v-Math.ceil(v/spacing)*spacing;
        }
        double distance(double pos,double t){
            return Math.abs(Math.IEEEremainder(pos-initial-speed*t,spacing));
        }
        boolean supports(double pos,double t){
            double d=distance(pos,t);
            return river ? d<=half-.16 : d>=half+RADIUS;
        }
    }
    static Lane road(double speed,double x){
        return new Lane(false,speed,5.1,.57,x);
    }
    static Lane river(double speed,double x){
        return new Lane(true,speed,5.2,1.60,x);
    }
    // Rows 0 and 8 are banks. Intermediate banks are safe checkpoints.
    static final Lane[][] MAP={
        {null,null,river(.45,4.06),null,road(-1.12,5.5),null,river(-.50,1.4),null,null},
        {null,road(1.25,1.6),river(-1.38,5.85),null,road(-1.35,4.8),null,river(1.38,2.94),null,null},
        {null,road(-1.40,2.2),river(1.4,3.14),null,river(-1.35,4.0),river(1.40,4.98),road(-1.35,3.5),null,null},
        {null,road(1.48,1.8),null,river(-1.45,1.9),river(1.5,4.85),river(-1.42,4.1),null,road(-1.50,3.4),null},
        {null,river(1.42,4.25),road(-1.50,4.45),null,road(1.55,3.0),river(-1.45,4.31),null,river(1.58,1.31),null}
    };
    final int course;
    final boolean practice;
    final double scale;
    int row,bank,bankCol=4,lives=3,hops,state,cause,losses;
    double x=4.5,t,recover;
    private double elapsed,fromX,bankTime;
    private int fromRow,targetRow,targetCol;
    private double air;
    boolean started,collected;
    Crossing(int course,boolean practice){
        this.course=course;this.practice=practice;
        scale=practice?.62:1;
    }
    Lane lane(int r){return MAP[course][r];}
    int col(){return Math.max(0,Math.min(8,(int)Math.floor(x)));}
    boolean riding(){return state==PLAY && recover==0 && !isAirborne() && lane(row)!=null && lane(row).river;}
    boolean isAirborne(){return air>0;}
    double y(){return air==0?row:targetRow+(fromRow-targetRow)*air/HOP;}
    double arc(){return air==0?0:Math.sin(Math.PI*air/HOP);}
    // Reserve time to press and then decide on the next move. The small
    // interval between samples is covered by the additional clearance.
    boolean open(int direction){
        if(state!=PLAY || recover>0 || air>0)return false;
        int r=row+(direction==UP?1:direction==DOWN?-1:0);
        int c=col()+(direction==RIGHT?1:direction==LEFT?-1:0);
        if(r<0 || r>8 || c<0 || c>8)return false;
        Lane lane=lane(r);
        if(lane==null)return true;
        double arrival=t+HOP*scale;
        for(int i=0;i<=(lane.river?6:19);i++){
            double dt=i*.05*scale;
            double distance=lane.distance(c+.5,arrival+dt);
            if(lane.river?distance>lane.half-.23:distance<lane.half+RADIUS+.06)return false;
        }
        return true;
    }
    boolean hop(int direction){
        if(direction<0 || direction>3 || air>0 || recover>0 || state!=PLAY)return false;
        int r=row+(direction==UP?1:direction==DOWN?-1:0);
        int c=col()+(direction==RIGHT?1:direction==LEFT?-1:0);
        if(r<0 || r>8 || c<0 || c>8)return false;
        started=true;
        targetRow=r;targetCol=c;
        fromX=x;fromRow=row;
        air=HOP;
        cause=NONE;
        hops++;
        return true;
    }
    private void fail(int why){
        cause=why;losses++;
        if(!practice)lives--;
        air=0;
        if(lives==0)state=LOST;
        else recover=1.35;
    }
    private void land(){
        row=targetRow;x=targetCol+.5;
        Lane lane=lane(row);
        if(lane==null){
            if(row==FIREFLY_ROW[course] && targetCol==FIREFLY_COL[course])collected=true;
            if(row>=bank){
                bank=row;bankCol=targetCol;bankTime=t;
            }
            if(row==8 && targetCol==FLAG[course])state=WON;
        }else if(!lane.supports(x,t))fail(lane.river?WATER:CAR);
    }
    private void step(){
        if(state!=PLAY)return;
        if(recover>0){
            recover=Math.max(0,recover-STEP);
            if(recover<=1e-8){
                recover=0;row=bank;x=bankCol+.5;
                t=bankTime;started=true;
            }
            return;
        }
        if(!started)return;
        t+=STEP*scale;
        if(air>0){
            air=Math.max(0,air-STEP);
            x=targetCol+.5+(fromX-targetCol-.5)*air/HOP;
            if(air<=1e-8){air=0;land();}
            return;
        }
        Lane lane=lane(row);
        if(lane==null)return;
        if(lane.river){
            x+=lane.speed*STEP*scale;
            if(x<0 || x>=9)fail(DRIFT);
        }else if(!lane.supports(x,t))fail(CAR);
    }
    void advance(double dt){
        elapsed+=dt;
        while(elapsed+1e-9>=STEP){elapsed-=STEP;step();}
    }
}
