package com.ksu.phonegames.mini_golf_3d;

import java.io.Serializable;

final class Green implements Serializable {
    private static final long serialVersionUID=1;
    static final int AIM=0,ROLL=1,HOLED=2,OVER=3,LIMIT=8;
    static final double R=.23,CUP=.48,DRAG=3.6,DT=1./180;
    static final double S=.884,C=Math.sqrt(1-S*S),SCALE=27.8;
    static final String[] NAMES={"Lagoon","Juniper","Copper Cove"};
    static final String[] TITLES={"First light","Long bank","Breakwater","Right rise","Backspin","Needle gate","Dogleg","Crosswind","The keyhole"};
    static final String[] TIPS={
        "Aim through the cup. Let the ball slow down.",
        "Putt along the wall, then turn left.",
        "Try a rebound off the left rail.",
        "The right slope feeds the ball to the left.",
        "The lower green falls toward the tee.",
        "Set up a second putt through the opening.",
        "Clear the corner before turning to the flag.",
        "Use the sloping rail to bend the ball right.",
        "Putt between the offset gates."
    };
    static final class Hole{
        final double teeX,teeZ,cupX,cupZ;
        final int par,bank;
        final double[] walls; // rectangles: left, bottom, right, top
        Hole(double x,double z,double u,double v,int par,int bank,double... walls){
            teeX=x;teeZ=z;cupX=u;cupZ=v;this.par=par;this.bank=bank;this.walls=walls;
        }
        double height(double x,double z){
            switch(bank){
                case 1:return Math.max(0,1.5-z)*.08;
                case 2:return Math.max(0,x-2)*.15;
                case 3:return Math.min(0,z-1.5)*.08;
                case 4:return Math.max(0,-1.5-x)*.14;
                default:return 0;
            }
        }
    }
    static final Hole[] HOLES={
        new Hole(-3.5,-3.5,3,3,2,0),
        new Hole(3.5,-3.5,-3,3,3,1,2.3,-3.7,2.7,.7),
        new Hole(-3.5,3.5,0,-3,2,0,-1.6,1.3,1.6,1.7),
        new Hole(-3.5,-3.5,3,3,2,2,1.3,-3.7,1.7,.7),
        new Hole(3.5,-3.5,-3,3,3,3,-2.7,-3.7,-2.3,.7),
        new Hole(-3.5,3.5,0,-3,3,0,-3.2,-.2,-1.2,.2,1.2,-.2,3.2,.2),
        new Hole(-3.7,-3.5,3.5,3.6,3,0,-5,-.6,1.7,-.1,.4,1.8,1.7,2.2),
        new Hole(2.7,-3.5,2.6,3.6,3,4,-.8,-.3,5,.2),
        new Hole(-3.6,-3.7,3.7,3.6,4,0,-5,-1.7,-2,-1.25,.4,-1.7,5,-1.25,-5,1,1,1.45,3.4,1,5,1.45)
    };
    static double scale(double y,double z){return SCALE/(1+(C*z-S*y)/32);}
    static double px(double x,double y,double z){return 180+x*scale(y,z);}
    static double py(double y,double z){return 281-(z*S+y*C)*scale(y,z);}
    static void unproject(double px,double py,Hole hole,double[] pos){
        double h=0;
        // Intersect the perspective ray with the plane under the finger.
        // The shallow banks converge within a fraction of one screen pixel.
        for(int i=0;i<6;i++){
            double v=(281-py)/SCALE;
            double z=(v*(1-S*h/32)-C*h)/(S-C*v/32);
            double x=(px-180)/scale(h,z);
            pos[0]=x;pos[1]=z;
            h=hole.height(x,z);
        }
    }
    static final class Ball implements Serializable{
        double x,z,vx,vz;
        int rebounds;
        boolean fast,cupped,rolling;
        void launch(double x,double z,double vx,double vz){
            this.x=x;this.z=z;this.vx=vx;this.vz=vz;
            fast=cupped=false;rebounds=0;rolling=true;
        }
        private void bounce(double nx,double nz){
            double v=vx*nx+vz*nz;
            if(v<0){
                vx-=1.78*v*nx;vz-=1.78*v*nz;
                if(v<-.2)rebounds++;
            }
        }
        void tick(Hole h){
            if(!rolling)return;
            double speed=Math.hypot(vx,vz);
            if(speed<DRAG*DT){rolling=false;vx=vz=0;return;}
            // Gravity on the authored grade is weaker than rolling resistance.
            double damp=1-DRAG*DT/speed;
            vx*=damp;vz*=damp;
            if(h.bank==1 && z<1.5)vz+=1.2*DT;
            if(h.bank==2 && x>2)vx-=2.25*DT;
            if(h.bank==3 && z<1.5)vz-=1.2*DT;
            if(h.bank==4 && x< -1.5)vx+=2.1*DT;
            x+=vx*DT;z+=vz*DT;
            if(x< -5+R){x=-5+R;bounce(1,0);}
            if(x>5-R){x=5-R;bounce(-1,0);}
            if(z< -5+R){z=-5+R;bounce(0,1);}
            if(z>5-R){z=5-R;bounce(0,-1);}
            double[] walls=h.walls;
            for(int i=0;i<walls.length;i+=4){
                double dx=x-Math.max(walls[i],Math.min(walls[i+2],x));
                double dz=z-Math.max(walls[i+1],Math.min(walls[i+3],z));
                if(dx*dx+dz*dz>=R*R)continue;
                // Even a maximum stroke advances less than one third of a radius.
                double d=Math.hypot(dx,dz);
                x+=dx*(R/d-1);z+=dz*(R/d-1);
                bounce(dx/d,dz/d);
            }
            if(Math.hypot(x-h.cupX,z-h.cupZ)<=CUP){
                if(vx*vx+vz*vz<=3.2*3.2){
                    cupped=true;rolling=false;
                    x=h.cupX;z=h.cupZ;vx=vz=0;
                }else fast=true;
            }
        }
    }

    final int course;
    final boolean practice;
    final int[] scores=new int[3];
    final Ball ball=new Ball();
    int number,state,strokes;
    double clock,shotX,shotZ,power;
    boolean valid;
    private final double[] from=new double[2],to=new double[2];
    Green(int index,boolean practice){
        course=index/3;
        this.practice=practice;
        number=index;
        reset();
    }
    void reset(){
        state=AIM;strokes=0;clock=power=0;valid=false;
        ball.launch(hole().teeX,hole().teeZ,0,0);
        ball.rolling=false;
    }
    Hole hole(){return HOLES[number];}
    int total(){return scores[0]+scores[1]+scores[2];}
    int par(){return HOLES[course*3].par+HOLES[course*3+1].par+HOLES[course*3+2].par;}
    boolean card(){return state==HOLED && !practice && number%3==2;}
    void next(){
        if(state!=HOLED || card())return;
        number=course*3+(number+1)%3;
        reset();
    }
    boolean canPull(double x,double y){
        double h=hole().height(ball.x,ball.z)+R;
        return state==AIM && (Math.hypot(x-px(ball.x,h,ball.z),y-py(h,ball.z))<=32 ||
            (Math.abs(x-180)<=67 && Math.abs(y-494)<=31));
    }
    void aim(double x,double y,double u,double v){
        valid=canPull(x,y) && Math.hypot(x-u,y-v)>=7;
        if(!valid){power=0;return;}
        unproject(x,y,hole(),from);
        unproject(u,v,hole(),to);
        double dx=from[0]-to[0],dz=from[1]-to[1],d=Math.hypot(dx,dz);
        power=Math.min(16,2.65*d);
        double k=Math.sqrt(2*DRAG*power)/d;
        shotX=dx*k;shotZ=dz*k;
    }
    boolean putt(){
        if(!valid || state!=AIM)return false;
        valid=false;
        ball.launch(ball.x,ball.z,shotX,shotZ);
        state=ROLL;strokes++;clock=0;
        return true;
    }
    void advance(double dt){
        if(state!=ROLL)return;
        clock+=dt;
        while(state==ROLL && clock>=DT){
            clock-=DT;
            ball.tick(hole());
            if(!ball.rolling){
                if(ball.cupped){
                    scores[number%3]=strokes;
                    state=HOLED;
                }else state=strokes>=LIMIT && !practice?OVER:AIM;
            }
        }
    }
}
