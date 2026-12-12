package com.ksu.phonegames.game42;

import static java.lang.Math.*;

/** Street occupants remain solid until their seat transfer actually commits.
 * Handles the two directions separately: walkers move first, then the cars.
 * All scratch is derived each step and deliberately excluded from saves. */
final class StreetSpace {
    static final double[] COS={.8660254,.8660254,.5,.5,0,0};
    static final double[] SIN={.5,-.5,.8660254,-.8660254,1,-1};
    static final double R=.35, WIDTH=2*R;
    private final double[] x=new double[24],y=new double[24],z=new double[24],yaw=new double[24];

    boolean room(Person[] people,Person p,double px,double py,double pz){
        for(Person other:people){
            if(other==p||other.car>=0)continue;
            double dx=other.x-px;
            if(abs(dx)>=WIDTH)continue;
            double dz=other.z-pz;
            if(abs(dz)>=WIDTH||abs(other.y-py)>1.78)continue;
            double rr=dx*dx+dz*dz;
            if(rr>=WIDTH*WIDTH)continue;
            // Legacy saves can begin with overlapping walkers. Always allow
            // an outward step from an existing overlap, never a new overlap.
            if(p.car<0){
                double a=other.x-p.x,b=other.z-p.z;
                if(a*a+b*b<rr)continue;
            }
            return false;
        }
        return true;
    }
    static boolean touches(Car a,double dx,double dz,double fx,double fz,double r){
        double forward=max(0,abs(dx*fx+dz*fz)-a.length*.5);
        double side=max(0,abs(dz*fx-dx*fz)-a.width*.5);
        return forward*forward+side*side<r*r;
    }
    void begin(Car[] cars,int n){
        for(int i=0;i<n;i++){
            Car a=cars[i];
            x[i]=a.x;y[i]=a.y;z[i]=a.z;yaw[i]=a.yaw;
        }
    }
    private boolean crossed(Car a,int i,Person p,double travel){
        double dx=p.x-a.x,dz=p.z-a.z;
        if(abs(dx)>a.reach+travel+R||abs(dz)>a.reach+travel+R)return false;
        if(p.y>max(a.y,y[i])+a.height+.1||p.y+1.8<min(a.y,y[i]))return false;
        if(touches(a,dx,dz,a.fx,a.fz,R))return true;
        if(travel<.07)return false;
        // Include rotation at the outer corner, including reverse and sliding.
        int steps=(int)ceil(travel/.07);
        for(int k=1;k<steps;k++){
            double t=k/(double)steps,rot=a.yaw+t*(yaw[i]-a.yaw);
            if(touches(a,dx+t*(a.x-x[i]),dz+t*(a.z-z[i]),sin(rot),-cos(rot),R))return true;
        }
        return false;
    }
    void commit(City city,int n){
        for(int i=0;i<n;i++){
            Car a=city.active[i];
            double travel=abs(a.x-x[i])+abs(a.z-z[i])+abs(a.yaw-yaw[i])*a.reach;
            if(travel<1e-10)continue;
            for(Person p:city.people){
                if(p.car>=0||!crossed(a,i,p,travel))continue;
                a.x=x[i];a.y=y[i];a.z=z[i];a.yaw=yaw[i];
                a.vx=a.vz=a.vy=a.yawRate=0;
                a.gas=0;a.brake=1;a.axis();a.align(city.world);
                for(int v=0;v<city.cars.length;v++)if(city.cars[v]==a){
                    int id=city.driver[v];
                    if(id>=0)city.people[id].reason="Yielding to "+p.name;
                    if(id==city.player&&id>=0)city.notice="Crossing • "+p.name;
                    break;
                }
                break;
            }
        }
    }
}
