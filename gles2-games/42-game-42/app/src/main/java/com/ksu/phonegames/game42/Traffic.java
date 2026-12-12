package com.ksu.phonegames.game42;

import static java.lang.Math.*;

/** Eight independent drivers. No transform edits after they join the level. */
final class Traffic {
    private static double[][] quay(boolean reverse){
        double[][] loop=Routes.shift(Routes.CITY,2.55,reverse);
        // Leave the garage entrance clear for a car parked nose-out.
        for(double[] p:loop)if(abs(p[2])<4 && abs(p[0])<38){
            p[2]+=copySign(2.05*min(1,(38-abs(p[0]))/20),p[2]);
        }
        return loop;
    }
    static final double[][][] ROUTES={quay(false),quay(true),Routes.FIGURE8,Routes.shift(Routes.FIGURE8_CENTER,2.2,true)};
    final double[][] path;
    final double cruise;
    int index,stalled,backOff;
    boolean waiting;
    Traffic(int id,long seed,Drive d){
        java.util.Random random=new java.util.Random(seed*67+id*991L);
        int kind=(id<=6?(id-1)%2:id-5);
        path=ROUTES[kind];
        cruise=7.7+random.nextDouble()*2.1;
        int n=path.length-1;
        index=(int)(n*((id-1)/2*.333+.085+.055*random.nextDouble()))%n;
        Car a=d.cars[id]=new Car(id%3==1?2:id%3==2?1:0);
        for(int j=0;j<n;j++,index=(index+1)%n){
            double[] p=path[index],q=path[index+1];
            a.place(p[0],p[1],p[2],atan2(q[0]-p[0],p[2]-q[2]));
            if(a.align(d.world)&&a.clear(d.world,d.cars,id)&&hypot(p[0]-d.player.x,p[2]-d.player.z)>15)break;
            if(j==n-1)throw new IllegalStateException("No open lane for car "+id);
        }
        d.last[id].capture(a);
    }
    void tick(Car[] cars,int count,int id){
        Car a=cars[id];
        int n=path.length-1,best=index;
        double distance=Double.MAX_VALUE;
        for(int j=-2;j<9;j++){
            int k=(index+n+j)%n;
            double[] p=path[k];
            double dx=p[0]-a.x,dz=p[2]-a.z,dy=p[1]-a.y;
            double r=dx*dx+dz*dz+4*dy*dy;
            if(r<distance){best=k;distance=r;}
        }
        index=best;
        double v=a.speed(), s=sin(a.yaw),c=cos(a.yaw);
        double wanted=cruise;
        double rx=0,fz=0;
        for(int j=0;j<12;j++){
            double[] p=path[(index+j)%n];
            double dx=p[0]-a.x,dz=p[2]-a.z;
            rx=dx*c+dz*s;fz=dx*s-dz*c;
            if(fz>1 && dx*dx+dz*dz>max(20,(v*.84)*(v*.84)))break;
        }
        double steer=atan2(2*a.wheelbase*rx,rx*rx+fz*fz)*1.87*(1+v*v/155);
        if(fz<0)steer=copySign(1,rx);
        wanted=min(wanted,10-5*min(1,abs(steer)));
        // Drivers turning left off the bridge or onto the return road
        // yield at the two crossings of the westbound stream. Keep a clear
        // lane while waiting and enough room to finish a turn once committed.
        boolean bridge=path==ROUTES[3] && abs(a.x)<4 && a.z>=-84 && a.z< -59;
        boolean depot=path==ROUTES[3] && a.x>40 && a.x<65 && abs(a.z+48)<3;
        boolean behind=false;
        for(int j=0;j<count;j++){
            if(j==id)continue;
            Car b=cars[j];
            if(abs(a.y-b.y)>2.2)continue;
            if(bridge && b.x>=-5 && b.x<41 && abs(b.z+52)<4 && b.vx<.2)
                wanted=min(wanted,sqrt(9*max(0,-61-a.z)));
            if(depot && b.x>=61 && b.x<84 && b.z>=-55 && b.z< -13 &&
                    (b.vz<-.5 || b.vx<-.5))
                wanted=min(wanted,sqrt(9*max(0,62-a.x)));
            double dx=b.x-a.x,dz=b.z-a.z;
            double f=dx*s-dz*c,r=dx*c+dz*s;
            if(f<0){if(f> -10&&abs(r)<2.6)behind=true;continue;}
            if(f>26)continue;
            double side=b.vx*c+b.vz*s, advance=b.vx*s-b.vz*c;
            double free=f-(a.length+b.length)*.5-1.8;
            if(abs(r)<2.2 || abs(r+side*max(0,min(1.4,f/max(4,v))))<2.4 &&
                abs(side)>1 && (id>j||f<8)){
                double limit=free<=0?0:sqrt(8*free+pow(max(0,advance),2));
                if(free<3)limit=min(limit,max(0,free));
                wanted=min(wanted,limit);
            }
        }
        waiting=wanted<2;
        stalled=abs(v)<.45?stalled+1:0;
        if(stalled>240+id*15 && !behind&&backOff<=0){backOff=130;stalled=0;}
        if(backOff>0){
            backOff--;if(behind)backOff=0;
            a.steering=-Chase.clip(steer,1);
            a.reverse=true;a.gas=backOff>45&&v> -2.2?.53:0;a.brake=backOff<=45?.85:0;
        }else{
            a.steering=Chase.clip(steer,1);a.reverse=false;
            double error=wanted-v;
            a.gas=max(0,min(1,.12+error*.48));a.brake=max(0,min(1,-error*.44));
            if(wanted<.22){a.gas=0;a.brake=.94;}
        }
    }
}
