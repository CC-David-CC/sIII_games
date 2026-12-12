package com.ksu.phonegames.paddle_duel;

import java.io.Serializable;
import static java.lang.Math.*;

final class Match implements Serializable {
    private static final long serialVersionUID=1L;
    static final String[] NAMES={"Rio","Nico","Cleo"};
    static final String[] TIPS={"Late to turn. Try an edge shot.",
        "Guards the middle. Aim wide.","Reads direct shots. Bank off a wall."};
    static final double LEFT=20,RIGHT=340,R=9,HALF=43,END=7;
    static final double HOME=515,AWAY=113,NET=314,STEP=1./180;
    static final int NONE=0,WALL=1,PLAYER=2,CPU=3,WIN=4,LOSS=5,SERVE=6;
    final int style;
    final boolean practice;
    final java.util.Random rng;
    double player=180,cpu=180,x,y,vx,vy,delay,target,react,elapsed;
    int points,against,rally,longest,lastPoint,hitCount,banks;
    boolean past;
    Match(int style,boolean practice,long seed) {
        this.style=style;
        this.practice=practice;
        rng=new java.util.Random(seed);
        reset();
    }
    boolean over(){return points==5 || against==5;}
    boolean won(){return points==5;}
    double pace(){return (practice?.8:1)*(246+style*30);}
    double halfCPU(){return style==0?36:40;}
    static double clamp(double x,double low,double high){return max(low,min(high,x));}
    void drag(double px){player=clamp(px,LEFT+HALF,RIGHT-HALF);}
    private void reset(){
        delay=1.25;
        x=180;
        y=NET;
        vy=pace();
        vx=(rng.nextBoolean()?1:-1)*(.32+rng.nextDouble()*.41)*vy;
        rally=0;
        banks=0;
        past=false;
        react=0;
        target=180;
    }
    private static double reflect(double px){
        double span=RIGHT-LEFT-2*R;
        double d=(px-LEFT-R)%(span*2);
        if(d<0)d+=2*span;
        return LEFT+R+min(d,2*span-d);
    }
    double project(double line){return reflect(x+vx*(line-y)/vy);}
    double landing(){return project(HOME-END-R);}
    // Face contact. Same horizontal velocity ratio and wall reflection as tick().
    static final double DEFLECTION=.86;
    double returnTarget(){
        double hit=landing();
        double distance=HOME-AWAY-2*(END+R);
        return reflect(hit+distance*DEFLECTION*clamp((hit-player)/HALF,-1,1));
    }
    private void opponent(){
        react-=STEP;
        if(react<=0){
            react=style==0?.26:style==1?.16:.12;
            if(vy>0)target=style==0?x:180;
            else if(style==0)target=x;
            else {
                double goal=project(AWAY+R+END);
                if(style==1)target=180+(goal-180)*.46;
                else target=goal+(rng.nextDouble()-.5)*52+(banks>0?copySign(49,vx):0);
            }
        }
        double maxMove=(style==2?184:158)*STEP;
        cpu=clamp(cpu+clamp(target-cpu,-maxMove,maxMove),LEFT+halfCPU(),RIGHT-halfCPU());
    }
    int tick(){
        if(over())return NONE;
        elapsed+=STEP;
        if(delay>0){
            delay-=STEP;
            if(delay<=0){delay=0;return SERVE;}
            return NONE;
        }
        opponent();
        x+=vx*STEP;
        y+=vy*STEP;
        int event=NONE;
        if(x<LEFT+R || x>RIGHT-R){
            x=2*clamp(x,LEFT+R,RIGHT-R)-x;
            vx=-vx;
            banks++;
            event=WALL;
        }
        boolean home=vy>0;
        double depth=home?HOME-y:y-AWAY;
        // Only the approaching half of a rounded paddle can return the ball.
        // At most 2.3 units of travel per axis versus a 16-unit contact radius.
        if(depth<0)past=true;
        if(!past && depth<=R+END){
            double paddle=home?player:cpu;
            double half=home?HALF:halfCPU();
            double dx=x-paddle;
            double endDistance=max(0,abs(dx)-(half-END));
            if(endDistance*endDistance+depth*depth<=(R+END)*(R+END)){
                double separation=sqrt((R+END)*(R+END)-endDistance*endDistance);
                y=home?HOME-separation:AWAY+separation;
                double angle=clamp(dx/half,-1,1);
                rally++;
                longest=max(longest,rally);
                if(home){
                    hitCount++;
                }else{
                    // Opponents attack different sides instead of repeating a
                    // straight, stationary exchange indefinitely.
                    double side=style==1?(player<180?1:-1):(rng.nextBoolean()?1:-1);
                    // Nico starts to attack wider after three exchanges.
                    // A fixed attack can repeat the same two lanes forever.
                    double attack=.32+.08*style;
                    if(style==1 && rally>=6)attack+=rng.nextDouble()*.42;
                    angle=clamp(.5*angle+side*attack,-1,1);
                }
                double speed=min(396,pace()+rally*10);
                vx=angle*speed*DEFLECTION;
                vy=home?-speed:speed;
                if(home){
                    target=cpu;
                    react=style==0?.26:style==1?.22:.31;
                    if(style==2 && abs(vx)>speed*.55)react+=.42;
                }
                banks=0;
                return home?PLAYER:CPU;
            }
        }
        if(y<AWAY-25 || y>HOME+25){
            if(home)against++;else points++;
            lastPoint=home?LOSS:WIN;
            if(!over())reset();
            return lastPoint;
        }
        return event;
    }
}
