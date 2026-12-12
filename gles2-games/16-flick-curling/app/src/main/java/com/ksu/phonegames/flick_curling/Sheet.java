package com.ksu.phonegames.flick_curling;

import java.io.Serializable;
import java.util.Arrays;

/** Portrait coordinates are shared by aim, ice, stone artwork, and scoring. */
final class Sheet implements Serializable {
    private static final long serialVersionUID=1;
    static final int START=456, X=180, Y=189, R=14, HOUSE=86, HOG=404;
    static final int LEFT=16, RIGHT=344, TOP=80, BOTTOM=488;
    static final int AIM=0,MOVING=1,RESULT=2;
    static final String[] TITLES={"Draw weight","Round the guard","Takeout","Promotion","Wing draw","Chain reaction"};
    static final String[] TASKS={
        "Stop within 42 of center.",
        "Slide past Blue. Finish within 36.",
        "Remove Blue from the rings. Stay in.",
        "Bump the red guard within 35 of center.",
        "Reach the gold spot. Avoid both blues.",
        "Push Red into Blue. Clear Blue, keep Red in."
    };
    static final String[] TIPS={
        "Pull down until the dotted line ends at center.",
        "Try either bend. Aim back at the center.",
        "Pull beyond center for a stronger hit.",
        "Aim straight. Add a little extra weight.",
        "Bend right to get past the guards.",
        "Try a long pull straight down."
    };
    static final double DT=1.0/240, DRAG=202, CURVE=.64;
    static final class Stone implements Serializable {
        private static final long serialVersionUID=1;
        boolean active;
        double x,y,vx,vy,turn;
        int team;
        void place(int team,double x,double y){
            active=true;this.team=team;this.x=x;this.y=y;vx=vy=turn=0;
        }
        double distance(){return active?Math.hypot(x-X,y-Y):Double.POSITIVE_INFINITY;}
    }
    final Stone[] stones=new Stone[6];
    final int[] score=new int[2];
    final double[] nearest=new double[2];
    final int lesson;
    int end,actor,throwsUsed,state,curve,contactCount;
    boolean soundHit,passed,off,shortShot;
    int winner=-1;
    double sx,sy,length,sweep,ux,uy,travel,precision,acc;
    boolean valid;

    Sheet(int lesson){
        this.lesson=lesson;
        for(int i=0;i<stones.length;i++)stones[i]=new Stone();
        resetEnd();
    }
    boolean solo(){return lesson>=0;}
    private void resetEnd(){
        for(Stone stone:stones)stone.active=false;
        actor=end%2;state=AIM;curve=throwsUsed=contactCount=0;
        valid=passed=off=shortShot=soundHit=false;
        winner=-1;acc=0;
        Arrays.fill(nearest,Double.POSITIVE_INFINITY);
        switch(lesson){
            case 1:stones[4].place(1,180,324);break;
            case 2:stones[4].place(1,180,Y);break;
            case 3:stones[4].place(0,180,289);break;
            case 4:stones[4].place(1,144,330);stones[5].place(1,120,271);break;
            case 5:stones[4].place(0,180,289);stones[5].place(1,180,Y);break;
        }
    }
    void nextEnd(){
        if(state==RESULT && !solo() && end<2){end++;resetEnd();}
    }
    // The pull defines the chord. Curving either way preserves the intended
    // destination, while increasing launch speed for the longer arc.
    void aim(double dx,double dy){
        valid=state==AIM && dy>=16;
        if(!valid)return;
        sx=Math.max(-150,Math.min(150,-dx*1.55));
        sy=-Math.min(386,dy*2.6);
        length=Math.hypot(sx,sy);
        ux=sx/length;uy=sy/length;
        sweep=curve*CURVE;
        travel=sweep==0?length:length*CURVE/Math.sin(CURVE);
    }
    // Normalized fraction along the exact unimpeded trajectory.
    double pointX(double f){return X+along(f)*ux+across(f)*uy;}
    double pointY(double f){return START+along(f)*uy-across(f)*ux;}
    private double along(double f){
        return sweep==0?f*length:length*(.5+.5*Math.sin((2*f-1)*CURVE)/Math.sin(CURVE));
    }
    private double across(double f){
        return sweep==0?0:length*.5*(Math.cos((2*f-1)*CURVE)-Math.cos(CURVE))/Math.sin(sweep);
    }
    boolean deliver(){
        if(!valid || state!=AIM)return false;
        Stone s=stones[throwsUsed];
        s.place(actor,X,START);
        double speed=Math.sqrt(2*DRAG*travel);
        s.vx=speed*(ux*Math.cos(sweep)+uy*Math.sin(sweep));
        s.vy=speed*(uy*Math.cos(sweep)-ux*Math.sin(sweep));
        s.turn=2*sweep/travel;
        valid=off=shortShot=false;
        state=MOVING;
        acc=0;
        return true;
    }
    void step(double dt){
        if(state!=MOVING)return;
        acc+=dt;
        while(acc>=DT && state==MOVING){
            acc-=DT;
            for(Stone s:stones)if(s.active)glide(s);
            // Multiple sweeps resolve simultaneous chains and reduce residual penetration.
            for(int pass=0;pass<5;pass++){
                boolean overlap=false;
                for(int i=0;i<6;i++)if(stones[i].active)for(int j=i+1;j<6;j++)
                    if(stones[j].active && collide(stones[i],stones[j]))overlap=true;
                if(!overlap)break;
            }
            boolean any=false;
            for(Stone s:stones)if(s.active){
                if(s.x-R<=LEFT || s.x+R>=RIGHT || s.y-R<=TOP || s.y+R>=BOTTOM){
                    s.active=false;
                    if(s==stones[throwsUsed])off=true;
                }else if(s.vx!=0 || s.vy!=0)any=true;
            }
            if(!any)settle();
        }
    }
    private void glide(Stone s){
        if(s.vx==0 && s.vy==0)return;
        double speed=Math.hypot(s.vx,s.vy);
        double remaining=Math.max(0,speed-DRAG*DT);
        double dist=(speed+remaining)*.5*Math.min(DT,speed/DRAG);
        double angle=s.turn*dist,dx=s.vx/speed,dy=s.vy/speed;
        double along=angle==0?dist:Math.sin(angle)/s.turn;
        double across=angle==0?0:(1-Math.cos(angle))/s.turn;
        s.x+=dx*along-dy*across;
        s.y+=dy*along+dx*across;
        s.vx=(dx*Math.cos(angle)-dy*Math.sin(angle))*remaining;
        s.vy=(dy*Math.cos(angle)+dx*Math.sin(angle))*remaining;
    }
    private boolean collide(Stone a,Stone b){
        double dx=b.x-a.x,dy=b.y-a.y;
        if(dx*dx+dy*dy>=4*R*R)return false;
        double d=Math.hypot(dx,dy);
        double nx=d==0?0:dx/d,ny=d==0?-1:dy/d;
        double gap=R-d*.5;
        a.x-=nx*gap;a.y-=ny*gap;b.x+=nx*gap;b.y+=ny*gap;
        double vn=(b.vx-a.vx)*nx+(b.vy-a.vy)*ny;
        if(vn<0){
            double impulse=-.96*vn;
            a.vx-=nx*impulse;a.vy-=ny*impulse;
            b.vx+=nx*impulse;b.vy+=ny*impulse;
            a.turn=b.turn=0;
            if(impulse>1){soundHit=true;contactCount++;}
        }
        return true;
    }
    private void settle(){
        for(Stone s:stones)if(s.active && s.y+R>HOG){
            s.active=false;
            if(s==stones[throwsUsed])shortShot=true;
        }
        throwsUsed++;
        if(solo()){
            gradeLesson();
            state=RESULT;
        }else if(throwsUsed==6){
            scoreEnd();
            state=RESULT;
        }else{
            actor=1-actor;
            curve=0;
            state=AIM;
        }
    }
    void scoreEnd(){
        Arrays.fill(nearest,Double.POSITIVE_INFINITY);
        for(Stone s:stones)if(s.active)nearest[s.team]=Math.min(nearest[s.team],s.distance());
        double red=nearest[0],blue=nearest[1];
        winner=Math.min(red,blue)>HOUSE || Math.abs(red-blue)<1e-6?-1:red<blue?0:1;
        if(winner>=0)score[winner]++;
    }
    private void gradeLesson(){
        Stone s=stones[0],guard=stones[4];
        precision=s.distance();
        switch(lesson){
            case 0:passed=precision<=42;break;
            case 1:passed=precision<=36 && contactCount==0;break;
            case 2:passed=precision<=HOUSE && guard.distance()>HOUSE;break;
            case 3:
                precision=guard.distance();
                passed=precision<=35;
                break;
            case 4:
                precision=s.active?Math.hypot(s.x-124,s.y-Y):Double.POSITIVE_INFINITY;
                passed=precision<=29 && contactCount==0;
                break;
            case 5:
                precision=guard.distance();
                passed=precision<=HOUSE && stones[5].distance()>HOUSE;
                break;
        }
    }
}
