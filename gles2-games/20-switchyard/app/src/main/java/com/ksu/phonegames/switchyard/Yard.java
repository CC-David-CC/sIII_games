package com.ksu.phonegames.switchyard;

import java.io.Serializable;

/** Branching railway. Each destination node has exactly one incoming block. */
final class Yard implements Serializable {
    private static final long serialVersionUID=1;
    static final int READY=0,RUN=1,CLEAR=2,WRONG=3,CRASH=4;
    static final int[] X={130,130,130,226,313,38,130,226};
    static final int[] Y={483,383,260,383,383,260,145,196};
    static final String[] SHIFTS={"012","102","1021","30213","0312301"};
    static final int[] SPEED={34,39,42,43,47};
    static final double[] GAP={6.6,5.0,3.6,4.0,3.3};
    static final double LOCK=23,STEP=1./120;
    static final class Train implements Serializable {
        private static final long serialVersionUID=1;
        final int shape;
        final double spawn;
        int from,to=-1;
        double distance;
        Train(int shape,double spawn){this.shape=shape;this.spawn=spawn;}
        boolean active(){return to>0;}
        double x(){return X[from]+Math.signum(X[to]-X[from])*distance;}
        double y(){return Y[from]+Math.signum(Y[to]-Y[from])*distance;}
        int length(){return Math.abs(X[to]-X[from])+Math.abs(Y[to]-Y[from]);}
    }
    final int index,switches,speed;
    final boolean practice;
    final Train[] cars;
    final boolean[] branch=new boolean[4];
    int state,flips,blocked,delivered,failedTrain,failedTrack;
    double t;
    private double remainder;

    Yard(int i,boolean practice){
        this(i,practice,SHIFTS[i],GAP[i]);
    }
    Yard(int i,boolean practice,String schedule,double gap){
        this.index=i;this.practice=practice;
        speed=SPEED[i];
        switches=i>=3?3:2;
        cars=new Train[schedule.length()];
        for(int n=0;n<cars.length;n++)cars[n]=new Train(schedule.charAt(n)-'0',n*gap);
    }
    void start(){
        if(state!=READY)return;
        state=RUN;
        enter(0,1);
    }
    int target(int node,boolean turn){
        switch(node){
            case 1:return turn?(switches==3?3:4):2;
            case 2:return turn?5:6;
            case 3:return turn?7:4;
            default:throw new IllegalArgumentException();
        }
    }
    boolean locked(int node){
        for(Train a:cars)if(a.active()){
            if(a.to==node && a.length()-a.distance<=LOCK)return true;
            if(a.from==node && a.distance<=LOCK)return true;
        }
        return false;
    }
    boolean flip(int node){
        if(node<1 || node>switches || state>RUN)return false;
        if(locked(node)){blocked++;return false;}
        branch[node]=!branch[node];
        flips++;
        return true;
    }
    private void enter(int index,int next){
        Train a=cars[index];
        for(Train other:cars)if(a!=other && other.to==next){
            state=CRASH;failedTrain=index;failedTrack=next;
            if(a.active())a.distance=a.length();
            return;
        }
        a.from=Math.max(0,a.to);
        a.to=next;
    }
    private void tick(){
        t+=STEP;
        // Trains in departure order. If a block clears on this tick, a
        // following train may take it on the same tick, including at spawn.
        for(int i=0;i<cars.length && state==RUN;i++){
            Train a=cars[i];
            if(a.to<0){
                if(t+1e-8>=a.spawn)enter(i,1);
            }else if(a.active()){
                a.distance+=speed*STEP;
                if(a.distance+1e-8>=a.length()){
                    if(a.to<4)a.distance-=a.length();
                    else a.distance=a.length();
                    if(a.to<4)enter(i,target(a.to,branch[a.to]));
                    else if(a.to!=4+a.shape){
                        state=WRONG;failedTrain=i;failedTrack=a.to;
                    }else{
                        a.to=0;
                        if(++delivered==cars.length)state=CLEAR;
                    }
                }
            }
        }
    }
    void advance(double seconds){
        if(state!=RUN)return;
        remainder+=seconds*(practice?.6:1);
        while(remainder+1e-9>=STEP && state==RUN){
            tick();remainder-=STEP;
        }
    }
    int par(){
        // Each required change at each junction costs one flip.
        boolean[] turns=new boolean[4];
        int cost=0;
        for(Train car:cars){
            int n=1;
            while(n<=switches){
                boolean turn=n==1?car.shape==0 || car.shape==3:
                        n==2?car.shape==1:car.shape==3;
                if(turns[n]!=turn){turns[n]=turn;cost++;}
                n=target(n,turn);
            }
        }
        return cost;
    }
}
