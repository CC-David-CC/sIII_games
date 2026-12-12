package com.ksu.phonegames.game42;

import static java.lang.Math.*;

/** Reusable OBB contact calculation. The normal always points toward A. */
final class Contact {
    private double nx,nz,x,z,y;
    double depth;
    private double face;
    private static final double SKIN=.00015;
    private static final int PASSES=12;

    boolean hit(Car a,World.Solid b,double margin){
        if(a.y+a.height+margin<=b.bottom || a.y+.13-margin>=b.top)return false;
        if(b.kind==World.DECK && a.y>=b.top-.26 && a.vy<=1.5)return false;
        return sat(a,b.x,b.z,sin(b.yaw),-cos(b.yaw),b.width,b.length,margin);
    }
    boolean hit(Car a,Car b,double margin){
        double r=a.reach+b.reach+margin,dx=a.x-b.x,dz=a.z-b.z;
        if(dx*dx+dz*dz>=r*r || a.y+a.height+margin<=b.y+.13 || b.y+b.height+margin<=a.y+.13)return false;
        return sat(a,b.x,b.z,b.fx,b.fz,b.width,b.length,margin);
    }
    private boolean axis(double ax,double az,double dx,double dz,double ra,double rb){
        double sep=dx*ax+dz*az;
        double overlap=ra+rb-abs(sep);
        if(overlap<=0)return false;
        if(overlap<depth){
            depth=overlap;
            nx=sep>=0?ax:-ax;nz=sep>=0?az:-az;
            face=-ra+overlap*.5;
        }
        return true;
    }
    private boolean sat(Car a,double bx,double bz,double fx,double fz,double w,double l,double margin){
        double ca=abs(a.fx*fx+a.fz*fz),sa=abs(a.fx*fz-a.fz*fx);
        double dx=a.x-bx,dz=a.z-bz;
        depth=Double.MAX_VALUE;
        if(!axis(fx,fz,dx,dz,.5*(ca*a.length+sa*a.width)+margin,l*.5) ||
           !axis(-fz,fx,dx,dz,.5*(ca*a.width+sa*a.length)+margin,w*.5) ||
           !axis(a.fx,a.fz,dx,dz,a.length*.5+margin,.5*(ca*l+sa*w)) ||
           !axis(-a.fz,a.fx,dx,dz,a.width*.5+margin,.5*(ca*w+sa*l)))return false;
        if(margin>0)return true;
        // Clip the incident edge against the reference face's side planes.
        // Use the midpoint for a flush contact so a head-on collision has no yaw.
        double tA=point(a.fx,a.fz,a.width,a.length,-1);
        double lenA=half;
        double tB=point(fx,fz,w,l,1)+dx*nz-dz*nx;
        double lenB=half;
        double t;
        if(lenA==0)t=tB+Car.clamp(tA-tB,lenB);
        else if(lenB==0)t=tA+Car.clamp(tB-tA,lenA);
        else t=.5*(max(tA-lenA,tB-lenB)+min(tA+lenA,tB+lenB));
        x=a.x+nx*face-nz*t;z=a.z+nz*face+nx*t;
        y=a.y+.55;
        return true;
    }
    private double half;
    private double point(double fx,double fz,double w,double l,int sign){
        double along=nx*fx+nz*fz,across=-nx*fz+nz*fx;
        half=0;
        if(abs(along)<1e-5){half=l*.5;return 0;}
        if(abs(across)<1e-5){half=w*.5;return 0;}
        return .5*sign*(-copySign(l,along)*across+copySign(w,across)*along);
    }
    private void mark(Car a,int id,double dx,double dy,double dz){
        for(int k=0;k<a.contacts;k++)if(a.contactId[k]==id)return;
        if(a.contacts==a.contactId.length)return;
        int i=a.contacts++;
        a.contactId[i]=id;
        a.contactX[i]=x;a.contactY[i]=y;a.contactZ[i]=z;
        a.normalX[i]=dx;a.normalY[i]=dy;a.normalZ[i]=dz;
    }
    private void impulse(Car a,Car b){
        double ax=x-a.x,az=z-a.z,bx=b==null?0:x-b.x,bz=b==null?0:z-b.z;
        double m=a.invMass+(b==null?0:b.invMass);
        double ia=a.invI,ib=b==null?0:b.invI;
        double an=ax*nz-az*nx,bn=bx*nz-bz*nx;
        double vn=(a.vx-(b==null?0:b.vx))*nx+(a.vz-(b==null?0:b.vz))*nz
                  +an*a.yawRate-(b==null?0:bn*b.yawRate);
        if(vn<0){
            double j=-(vn<-2?1.075:1)*vn/(m+ia*an*an+ib*bn*bn);
            a.vx+=nx*j*a.invMass;a.vz+=nz*j*a.invMass;a.yawRate+=ia*an*j;
            a.impact=max(a.impact,j*a.invMass);
            if(b!=null){
                b.vx-=nx*j*b.invMass;b.vz-=nz*j*b.invMass;b.yawRate-=ib*bn*j;
                b.impact=max(b.impact,j*b.invMass);
            }
            double at=ax*nx+az*nz,bt=bx*nx+bz*nz;
            double vt=(a.vz-(b==null?0:b.vz))*nx-(a.vx-(b==null?0:b.vx))*nz
                      +at*a.yawRate-(b==null?0:bt*b.yawRate);
            double f=Car.clamp(-vt/(m+ia*at*at+ib*bt*bt),j*.21);
            a.vx-=nz*f*a.invMass;a.vz+=nx*f*a.invMass;a.yawRate+=ia*at*f;
            if(b!=null){
                b.vx+=nz*f*b.invMass;b.vz-=nx*f*b.invMass;b.yawRate-=ib*bt*f;
            }
        }
        // Split projection changes positions only. Never add bounce for overlap.
        double correction=max(0,depth-SKIN)/m;
        a.x+=nx*correction*a.invMass;a.z+=nz*correction*a.invMass;
        if(b!=null){b.x-=nx*correction*b.invMass;b.z-=nz*correction*b.invMass;}
    }
    static void solve(Car[] cars,int count){
        for(int pass=0;pass<PASSES;pass++){
            double worst=0;
            for(int i=0;i<count;i++){
                Car a=cars[i];
                Contact c=a.patch;
                for(int k=0;k<a.candidates;k++){
                    World.Solid b=a.nearby[k];
                    if(!c.hit(a,b,0))continue;
                    double roof=a.y+a.height-b.bottom;
                    if(b.bottom>a.y && roof<=c.depth && roof<.22){
                        c.y=b.bottom;
                        c.mark(a,b.id,0,-1,0);
                        a.y-=roof;
                        a.impact=max(a.impact,a.vy);
                        a.vy=min(a.vy,0);
                        continue;
                    }
                    c.mark(a,b.id,c.nx,0,c.nz);
                    c.impulse(a,null);
                    worst=max(worst,c.depth);
                }
                for(int k=i+1;k<count;k++){
                    Car b=cars[k];
                    if(!c.hit(a,b,0))continue;
                    c.mark(a,-1-k,c.nx,0,c.nz);
                    c.mark(b,-1-i,-c.nx,0,-c.nz);
                    c.impulse(a,b);
                    worst=max(worst,c.depth);
                }
            }
            if(worst<SKIN+.0006)return;
            if(pass==PASSES-1 && worst>.008){
                for(int i=0;i<count;i++)cars[i].exhaustions++;
            }
        }
    }
}
