package com.ksu.phonegames.hill_climb;

import java.io.Serializable;

/** Meters, seconds, positive pitch raises the nose. Animation and tests use
 * the same integrator and the same tessellated terrain. */
final class Trial implements Serializable {
    private static final long serialVersionUID=1;
    static final String[] ROUTES={"Rolling practice","Crest school","Sprint landing","Double step","High pass","Sunset ridge"};
    static final String[] TIPS={
        "Hold Drive. Release to coast over the bumps.",
        "Release before the drop to keep the nose level.",
        "Coast off the ramp. Touch Brake to tip forward.",
        "Save speed for the second ramp.",
        "Climb under power, then coast down the pass.",
        "Balance two jumps and a late drop."
    };
    static final int[] GOLD={9,10,10,12,14,16};
    // The marked sections advise coasting and do not modify vehicle forces.
    static final int[][] MARKS={{},{55,81},{61,87},{28,52,74,101},{46,78,106,132},{28,55,84,108,140,168}};
    static final int[][] TRACK={
        {0,0,8,0,16,1,26,0,36,2,46,0,56,2,66,0,76,2,86,0,96,1,106,0,116,0},
        {0,0,10,0,30,4,50,7,62,10,64,10,78,1,91,0,104,2,112,1,116,1},
        {0,0,20,0,36,1,58,1,68,5,70,5,82,0,96,0,105,1,112,0,116,0},
        {0,0,14,0,26,2,35,5,42,2,53,1,62,0,71,1,81,5,95,0,102,0,113,3,126,0,139,0},
        {0,0,11,0,28,8,39,9,53,15,55,15,78,1,89,1,103,7,111,8,119,7,133,0,145,1,157,0,166,0},
        {0,0,10,0,26,2,35,6,48,0,57,1,68,0,80,5,91,8,105,1,122,0,138,6,146,10,150,10,167,1,180,0,193,0}
    };
    static final int READY=0,RUN=1,CRASH=2,WIN=3;
    static final double DX=.5,DT=1./180,HALF=1.08,R=.50,INVERSE_I=.78;
    final int level,finish;
    final boolean practice;
    final double[] h;
    int state,ticks,jumps,landings,contact=3,flightTicks;
    double x=2,y=R,vx,vy,angle,spin,clock,airtime,biggest,impact;
    boolean landed,roof;

    Trial(int level,boolean practice){
        this.level=level;this.practice=practice;
        int[] route=TRACK[level];
        finish=route[route.length-2];
        h=new double[(finish+40)*2+1];
        int j=0;
        for(int i=0;i<h.length;i++){
            double d=Math.min(i*DX,finish);
            while(route[j+2]<d)j+=2;
            h[i]=route[j+1]+(route[j+3]-route[j+1])*(d-route[j])/(route[j+2]-route[j]);
        }
        // Round the break points while retaining straight grades.
        for(int k=0;k<10;k++){
            double[] a=h.clone();
            for(int i=1;i<h.length-1;i++)h[i]=(a[i-1]+2*a[i]+a[i+1])*.25;
        }
    }
    double ground(double at){
        if(at<0)return 0;
        int i=(int)(at/DX);
        return i+1>=h.length?h[h.length-1]:h[i]+(h[i+1]-h[i])*(at/DX-i);
    }
    double seconds(){return ticks*DT;}
    double wheelX(int side){return x+side*HALF*Math.cos(angle);}
    double wheelY(int side){return y+side*HALF*Math.sin(angle);}
    int guide(){
        if(state==READY)return 0;
        if(contact!=0 && vx<7)return 1;
        int[] marks=MARKS[level];
        for(int i=0;i<marks.length;i+=2){
            if(x>=marks[i] && x<=marks[i+1])return 2;
            if(x<marks[i] && x>=marks[i]-13)return 3;
        }
        return 1;
    }
    void advance(double dt,boolean drive,boolean brake){
        if(state==READY && drive && !brake)state=RUN;
        if(state!=RUN)return;
        clock+=dt*(practice?.7:1);
        while(clock>=DT && state==RUN){
            clock-=DT;step(drive && !brake,brake);
        }
    }
    // Closest point on the actual line mesh. The circle may contact an
    // endpoint or the middle of a segment. Only neighboring segments matter.
    private double nx,ny;
    double separation(double px,double py,double radius){
        int at=(int)(px/DX);
        double dist=100;
        for(int i=at-2;i<=at+2;i++){
            double x0=i*DX,y0=ground(x0),dy=ground(x0+DX)-y0;
            double f=Math.max(0,Math.min(1,((px-x0)*DX+(py-y0)*dy)/(DX*DX+dy*dy)));
            double dx=px-x0-DX*f;
            double up=py-y0-dy*f;
            double d2=dx*dx+up*up;
            if(d2<dist){
                dist=d2;nx=dx;ny=up;
            }
        }
        double d=Math.sqrt(dist);
        if(d>1e-9){nx/=d;ny/=d;}else{nx=0;ny=1;}
        return d-radius;
    }
    private boolean solve(int side){
        double rx=side*HALF*Math.cos(angle),ry=side*HALF*Math.sin(angle);
        double gap=separation(x+rx,y+ry,R);
        if(gap>1e-5)return false;
        double arm=rx*ny-ry*nx;
        double inv=1+arm*arm*INVERSE_I;
        double into=(vx*nx+vy*ny+spin*arm);
        if(into<0){
            impact=Math.max(impact,-into);
            double impulse=-into/inv;
            vx+=nx*impulse;vy+=ny*impulse;spin+=arm*impulse*INVERSE_I;
        }
        if(gap<0){
            double lift=-gap/inv;
            x+=nx*lift;y+=ny*lift;angle+=arm*lift*INVERSE_I;
        }
        return true;
    }
    private boolean cabHits(){
        double c=Math.cos(angle),s=Math.sin(angle);
        for(int i=-1;i<=1;i++){
            if(separation(x+i*.46*c-1.08*s,y+i*.46*s+1.08*c,.14)<=0)return true;
        }
        return false;
    }
    private void step(boolean drive,boolean brake){
        ticks++;
        if(contact!=0){
            double push=drive?12.8:brake?-18:-1.15;
            vx=Math.max(0,vx+(push-.22*vx)*DT);
            spin*=.966;
        }else{
            double torque=drive?6.3:brake?-6.5:0;
            spin=(spin+torque*DT)*.993;
        }
        vx=Math.min(15.5,vx);
        vy-=17*DT;
        x+=vx*DT;y+=vy*DT;angle+=spin*DT;
        impact=0;
        int touching=0;
        for(int pass=0;pass<5;pass++){
            boolean rear=solve(-1),front=solve(1);
            if(rear)touching|=1;
            if(front)touching|=2;
            if(!rear && !front)break;
        }
        if(touching!=0 && (vx<0 || (brake && vx<.11)))vx=0;
        if(touching==0){
            flightTicks++;
            if(flightTicks==18)jumps++;
            airtime+=DT;
            biggest=Math.max(biggest,flightTicks*DT);
        }else{
            if(flightTicks>=18){landings++;landed=true;}
            flightTicks=0;
        }
        contact=touching;
        if(Math.abs(angle)>.9 && cabHits()){
            roof=true;state=CRASH;
        }else if(contact!=0 && Math.abs(angle)>1.13){
            state=CRASH;
        }else if(x>=finish && contact==3 && Math.abs(angle)<.25){
            state=WIN;
        }
    }
}
