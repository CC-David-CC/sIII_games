package com.ksu.phonegames.game42;

import static java.lang.Math.*;

/** Swept sphere encloses the .18 m near rectangle, even on a diagonal obstruction. */
final class Chase {
    double x,y,z,tx,ty,tz,heading,arm,desired,probeX,probeY,probeZ,orbit,tilt;
    double px,py,pz,ptx,pty,ptz,slope,back;
    int blocked=-1;
    static final double R=.37;
    final World.Solid[] local=new World.Solid[256];
    final World.Hit ground=new World.Hit();
    static double wrap(double a){return a-2*PI*floor((a+PI)/(2*PI));}
    static double clip(double x,double m){return max(-m,min(m,x));}
    void save(){px=x;py=y;pz=z;ptx=tx;pty=ty;ptz=tz;}
    void reset(World w,Car c){
        heading=c.yaw;arm=8;orbit=tilt=back=0;slope=c.pitch;
        update(w,c,false,true);save();
    }
    void update(World world,Car c,boolean look,boolean instant){
        save();
        double v=c.speed(), speed=hypot(c.vx,c.vz);
        // Use the engaged gear. Rolling downhill around zero must not flip the view.
        boolean rear=look || c.reverse;
        back+=( (rear?PI:0)-back)*.17;
        if(abs(back-(rear?PI:0))<.002)back=rear?PI:0;
        double slide=atan2(c.lateralSpeed(),max(5,abs(v)));
        double aim=c.yaw+clip(slide*.42,.42)*(v<0?-1:1)+clip(c.yawRate*.14,.23);
        heading+=wrap(aim-heading)*(instant?1:.14);
        double angle=heading+back+orbit, dx=sin(angle), dz=-cos(angle);
        slope+=(clip(c.pitch,.22)-slope)*.08;
        desired=7.65+(c.length-4)*.65+min(speed*.082,2.3);
        double lift=2.55+min(speed*.029,1.15)-cos(back+orbit)*slope*desired+tilt;
        double ax=c.x,ay=c.y+c.height*.78,az=c.z;
        probeX=ax-dx*desired;probeY=ay+lift;probeZ=az-dz*desired;
        double t=1;
        blocked=-1;
        int n=world.query(ax,az,desired+R+1,local);
        for(int i=0;i<n;i++){
            World.Solid s=local[i];
            double f=cast(s,ax,ay,az,probeX-ax,lift,probeZ-az);
            if(f<t){t=max(0,f-.018);blocked=s.id;}
        }
        // Probe terrain along the whole arm. Limit the reachable height to reject overhead roads.
        for(int i=1;i<=18;i++){
            double q=i/18.;
            if(q>=t)break;
            double h=ay+q*lift;
            if(world.sample(ax-dx*desired*q,az-dz*desired*q,h+.5,ground)&&ground.y>h-R){
                t=(i-1)/18.;blocked=-2;break;
            }
        }
        double limit=desired*t;
        arm=instant?limit:min(limit,arm+.085*(desired-arm));
        x=ax-dx*arm;z=az-dz*arm;y=ay+lift*arm/desired;
        // A look-back can swing several meters in one tick. Even if both
        // arm casts are clear, interpolating the eye across that chord can
        // cut through a thin post. Keep angle interpolation on a blocked chord.
        if(!instant){
            double mx=(x+px)*.5,mz=(z+pz)*.5;
            double ex=R+abs(x-px)*.5,ez=R+abs(z-pz)*.5;
            for(int i=0;i<n;i++){
                World.Solid s=local[i];
                double reach=(s.width+s.length)*.5;
                if(abs(s.x-mx)>reach+ex || abs(s.z-mz)>reach+ez)continue;
                if(cast(s,px,py,pz,x-px,y-py,z-pz)<1){
                    ptx+=x-px;pty+=y-py;ptz+=z-pz;
                    px=x;py=y;pz=z;
                    break;
                }
            }
        }
        // Fixed horizon with a little anticipation of slope. Tight spaces become a hood view.
        tx=x+dx*10;tz=z+dz*10;
        ty=y-3.94+cos(back+orbit)*slope*8-tilt*.86;
    }
    static double cast(World.Solid s,double x,double y,double z,double dx,double dy,double dz){
        double u=cos(s.yaw),v=sin(s.yaw);
        x-=s.x;z-=s.z;
        double lo=0,hi=1;
        for(int k=0;k<3;k++){
            double a=k==0?x*u+z*v:k==1?y-(s.top+s.bottom)*.5:x*v-z*u;
            double d=k==0?dx*u+dz*v:k==1?dy:dx*v-dz*u;
            double extent=R+.5*(k==0?s.width:k==1?s.top-s.bottom:s.length);
            if(abs(d)<1e-9){if(abs(a)>extent)return 1;continue;}
            double t0=(-extent-a)/d,t1=(extent-a)/d;
            lo=max(lo,min(t0,t1));hi=min(hi,max(t0,t1));
            if(hi<lo)return 1;
        }
        return lo;
    }
}
