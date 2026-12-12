package com.ksu.phonegames.game42;

import java.util.Arrays;

/** The only policy input. No world reference, entity ID, absolute position or simulation clock. */
public final class Observation {
    public static final int WALKER=0, DRIVER=1, VEHICLE=2, OFFICER=3, DISPATCHER=4, PASSENGER=5;
    public static final int GAP=0, SPEED=1, TURN=2, YAW_RATE=3, TARGET=4, LENGTH=5,
        WHEELBASE=6, DISTANCE=7, STRESS=8, HAZARD=9, DUTY=10, LATE=11, AGE=12, BUSY=13,
        CORRECTION=14, PASSENGERS=15, GRIP=16, REQUEST=17, TASK=18;
    public static final int PROCEED=0, YIELD=1, STOP=2, FOLLOW=3, WAIT=4, RUN=5, REPORT=6,
        HELP=7, ACK=8, ASSIGN=9, CORRECT=10, ENTER=11, LEAVE=12, FINISH=13, CLARIFY=14;
    static final String[] ROLES={"Walker","Driver","Vehicle","Officer","Desk","Passenger"};
    static final String[] ACTIONS={"Proceed","Yield","Stop","Follow","Wait","Run","Report",
        "Help","Acknowledge","Assign","Correct","Enter","Leave","Finish","Clarify"};
    static final float[] SCALE={10,24,3.142f,4,24,8,4,20,1,1,1,120,120,1,1,1,2,1,1};
    static final int WIDTH=2*SCALE.length+ROLES.length+3;
    final float[] x=new float[WIDTH];
    public int role;
    public static String role(int i){return i>=0 && i<ROLES.length ? ROLES[i] : "Unknown";}
    public static String action(int i){return i>=0 && i<ACTIONS.length ? ACTIONS[i] : "None";}
    void reset(int r){
        role=r;
        Arrays.fill(x,0);
        x[2*SCALE.length+r]=1;
    }
    public Observation set(int key,double value){
        if(Double.isNaN(value)||Double.isInfinite(value))throw new IllegalArgumentException("bad measurement");
        x[key]=(float)Math.max(-1,Math.min(1,value/SCALE[key]));
        x[SCALE.length+key]=1;
        return this;
    }
    public boolean known(int key){return x[SCALE.length+key]!=0;}
    public float value(int key){return x[key]*SCALE[key];}
    public float[] copy(){return x.clone();}
    // Express local curvature in rack coordinates, and requested speed relative to our own.
    void finish(){
        if(role!=VEHICLE)return;
        double v=value(SPEED), angle=value(TURN);
        double rack=Math.atan2(2*value(WHEELBASE)*Math.sin(angle),Math.max(.05,value(DISTANCE)))*(1+v*v/155);
        x[WIDTH-3]=(float)(Math.cos(angle)<0?Math.copySign(1,angle):Math.max(-1,Math.min(1,rack)));
        x[WIDTH-2]=(float)Math.max(-1,Math.min(1,(value(TARGET)-v)/4));
        x[WIDTH-1]=value(TARGET)<.22?1:0;
    }
}
