package com.ksu.phonegames.tap_to_dodge;

import java.io.Serializable;
import java.util.Random;

/** Time in seconds. Geometry in the same 360 x 640 coordinates as the artwork. */
final class Run implements Serializable {
    private static final long serialVersionUID=1L;
    static final int Y=485, NOSE=30, REAR=22, TOP=102;
    static final String[] TITLES={"First light","Freight line","Cross traffic","Night shift"};
    // L/R short cargo, l/r long trains, X/Y drones crossing to left/right.
    private static final String[] ROUTES={"LRLRRLLR","LLrLRRlRRlLR","LYRrXLRXYlRLXrYL"};
    static final class Obstacle implements Serializable {
        final int lane, half;
        final boolean drone;
        final double start,speed;
        Obstacle(char id,double start,double speed) {
            lane="LlX".indexOf(id)>=0?0:1;
            half=Character.isLowerCase(id)?58:26;
            drone=id=='X'||id=='Y';
            this.start=start;
            this.speed=speed;
        }
        double center(double time) { return TOP-half+speed*(time-start); }
        double entry() { return start+(Y-NOSE-TOP)/speed; }
        double exit() { return start+(Y+REAR+half*2-TOP)/speed; }
        float x(double time) {
            double phase=drone?Math.max(0,Math.min(1,(center(time)-138)/76)):1;
            double finalX=lane==0?103:257;
            return (float)(finalX+(360-2*finalX)*(1-phase));
        }
    }

    final int route;
    final boolean practice;
    final Random random;
    final int target;
    final Obstacle[] queue=new Obstacle[5];
    int lane,score,switches;
    boolean crashed,won;
    double time,flash;
    Run(int route,boolean practice,long seed) {
        this.route=route;
        this.practice=practice;
        this.random=new Random(seed);
        target=route==3?Integer.MAX_VALUE:ROUTES[route].length();
        for(int i=0;i<queue.length;i++) queue[i]=make(i,i==0?null:queue[i-1]);
    }
    private Obstacle make(int i,Obstacle prev) {
        if(i>=target) return null;
        char id=route==3?"LRLlRrXY".charAt(random.nextInt(8)):ROUTES[route].charAt(i);
        double pace=practice?.7:1;
        double speed=pace*(route==0?204:route==1?272:route==2?323:Math.min(418,275+i*3));
        double start=.7/pace;
        if(prev!=null) {
            double gap=(route==0?.92:route==1?.72:route==2?.59:Math.max(.49,.76-i*.006))/pace;
            if ((i%4)==3) gap+=.18/pace;
            int lane="LlX".indexOf(id)>=0?0:1;
            if(lane==prev.lane && route>0) gap=.32/pace;
            // Keep a free interval between complete collision windows even
            // when consecutive obstacles have different lengths or speeds.
            start=prev.exit()+gap-(Y-NOSE-TOP)/speed;
        }
        return new Obstacle(id,start,speed);
    }
    boolean done(){return crashed||won;}
    void tap(){
        if(done())return;
        lane=1-lane;
        switches++;
        flash=.16;
        step(0);
    }
    void step(double dt) {
        if(done())return;
        flash=Math.max(0,flash-dt);
        double until=time+dt;
        while(!done()){
            Obstacle b=queue[0];
            if(b.lane==lane && time<b.exit() && until>=b.entry()){
                time=Math.max(time,b.entry());
                crashed=true;
                return;
            }
            if(until<b.exit()){
                time=until;
                return;
            }
            time=b.exit();
            if(++score==target){
                won=true;
                return;
            }
            System.arraycopy(queue,1,queue,0,queue.length-1);
            queue[queue.length-1]=make(score+queue.length-1,queue[queue.length-2]);
        }
    }
}
