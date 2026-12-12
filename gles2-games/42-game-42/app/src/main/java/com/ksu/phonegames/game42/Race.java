package com.ksu.phonegames.game42;

import static java.lang.Math.*;

/** Only a swept crossing of the next oriented threshold can change the split index. */
final class Race {
    static final String[] TITLE={"Free drive","Stop Line","Thread the Yard","High Road","Low Road","Cross Town","The 42 Run"};
    static final String[] BRANCH={"Choose a road","Bridge","Express","Bends","West coast","East coast"};
    static final class Gate {
        final double x,y,z,dx,dz,half;
        final int deck;
        final String name;
        Gate(String label,double x,double y,double z,int dx,int dz,double width,int deck){
            this.name=label;this.x=x;this.y=y;this.z=z;this.dx=dx;this.dz=dz;half=width*.5;this.deck=deck;
        }
        double dist(double u,double v){return (u-x)*dx+(v-z)*dz;}
        boolean crosses(Pose old,Car a){
            double p=dist(old.x,old.z),q=dist(a.x,a.z);
            if(p>=0||q<0||a.deck!=deck)return false;
            double t=p/(p-q);
            double u=Pose.mix(old.x,a.x,t)-x,v=Pose.mix(old.z,a.z,t)-z;
            return abs(u*dz-v*dx)<=half && abs(Pose.mix(old.y,a.y,t)-y)<1.8 && a.airtime<.25;
        }
    }
    final Gate[] gates=new Gate[10];
    final int[] splits=new int[10];
    int size,id,time,index,hold,loss,penalty,outbound,inbound,marks;
    boolean done,started,armed,practice,parking,backed;
    String why="";
    double bx,bz,hw,hl;
    Race(int type,boolean practice){
        this.practice=practice;id=type;
        if(type==1){
            gate("Brake zone",-125,0,45,1,0,12,0);
            bay(-72,45,11,5);
        }else if(type==2){
            for(int i=0;i<6;i++)gate("Flag "+(i+1),-150+i*25,0,i%2==0?23:31,1,0,6,0);
            gate("Turn back",3,0,27,-1,0,9,0);
            bay(-7,27,11,5);
        }else if(type>=3){
            if(type==3||type==6)gate("Sail Bridge",0,7,-150,0,-1,13,1);
            if(type!=4)gate("Tower west",-24,12,-282,0,-1,16,1);
            if(type==3||type==6){
                gate("High bend",-112,10.5,-222,1,0,13,1);
                gate("Middle bend",-129,6,-186,-1,0,13,1);
            }
            if(type==3)gate("Finish",-122,1,-150,1,0,13,1);
            if(type==4){
                gate("Under Sail",0,0,-150,-1,0,13,0);
                gate("Dock tunnel",-65,0,-150,-1,0,13,0);
                gate("Middle bend",-129,6,-186,1,0,13,1);
                gate("High bend",-112,10.5,-222,-1,0,13,1);
                gate("Heights",-76,12,-250,1,0,13,1);
            }
            if(type==6){
                gate("Under Sail",0,0,-150,1,0,13,0);
                gate("Cutler",78,0,-96,0,1,13,0);
            }
            if(type>=5)bay(0,0,6,11);
        }
    }
    void gate(String name,double x,double y,double z,int dx,int dz,double width,int deck){
        gates[size++]=new Gate(name,x,y,z,dx,dz,width,deck);
    }
    void bay(double x,double z,double w,double l){bx=x;bz=z;hw=w*.5;hl=l*.5;parking=true;}
    Gate next(){return index<size?gates[index]:null;}
    boolean inside(Car a){
        return inside(a.x,a.y,a.z,a.yaw,a);
    }
    boolean inside(double x,double y,double z,double yaw,Car a){
        double c=abs(cos(yaw)),s=abs(sin(yaw));
        return abs(x-bx)+(c*a.width+s*a.length)*.5<=hw &&
            abs(z-bz)+(s*a.width+c*a.length)*.5<=hl && abs(y)<.45 && a.deck==0;
    }
    void invalidate(String text){practice=true;why=text;hold=0;armed=backed=false;}
    static int branch(double x,double z){
        if(x>190)return 5;
        if(x< -195)return 4;
        if(x< -55)return 3;
        if(x< -12)return 2;
        return 1;
    }
    int total(){return time+penalty;}
    void step(Pose before,Car a){
        if(id==0||done)return;
        if(!started && (a.gas>.02||abs(a.speed())>.25))started=true;
        if(!started)return;
        time++;
        if(a.impact>1.3&&time>=loss){
            penalty+=a.impact>4?120:30;loss=time+45;marks++;
        }
        if(id==5){
            if(before.y<6&&a.y>=6&&index==0)outbound=branch(a.x,a.z);
            if(before.y>=6&&a.y<6&&index>0)inbound=branch(a.x,a.z);
        }
        Gate g=next();
        if(g!=null){
            if(g.dist(before.x,before.z)<-1)armed=true;
            if(armed&&g.crosses(before,a)&&(id!=5||outbound!=0)){
                splits[index++]=total();armed=false;
                if(index==size&&!parking)done=true;
            }
        }else if(parking){
            if(id==5&&(inbound==0||inbound==outbound)){hold=0;return;}
            if(id==2){
                if(!inside(a))backed=false;
                // Credit the entry itself. Selecting reverse after stopping
                // inside the box and rolling a few centimeters is insufficient.
                else if(!inside(before.x,before.y,before.z,before.yaw,a))
                    backed=a.reverse && a.speed()<-.015 && sin(a.yaw)<-.7;
                else if(a.speed()>.3)backed=false;
                if(!backed){hold=0;return;}
            }
            if(inside(a)&&hypot(a.vx,a.vz)<.18){if(++hold>=60)done=true;}
            else hold=0;
        }
    }
}
