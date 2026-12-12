package com.ksu.phonegames.game42;

import static java.lang.Math.*;

/** Horizontal velocities stay in world coordinates through slides and collisions.
 * Frame origin is at nominal road level under the mass center. See tests/DYNAMICS.md. */
final class Car {
    static final double DT=1.0/60, G=9.81;
    private static final double DROOP=.18, BUMP=.115;
    private static final double[] SURFACE={1,.55,.73,.89};
    final int model;
    final double width,length,height,wheelbase,track,radius;
    final double mass,invMass,invI,reach;
    private final double motor,redline,backSpeed,lock,rack,frontGrip,rearGrip;
    private final double bias,decel,com,sag,damping;
    double x,y,z,yaw,vx,vy,vz,yawRate,pitch,roll,pitchRate,rollRate;
    double steering,gas,brake,hand;
    boolean reverse;
    double steer,spin,slip,impact,longitudinal,lateral,airtime;
    int deck,material,candidates,contacts,exhaustions;
    final double[] wx=new double[4],wy=new double[4],wz=new double[4],compression=new double[4];
    final boolean[] supported=new boolean[4];
    final World.Hit[] hits={new World.Hit(),new World.Hit(),new World.Hit(),new World.Hit()};
    final double[] contactX=new double[32],contactY=new double[32],contactZ=new double[32];
    final double[] normalX=new double[32],normalY=new double[32],normalZ=new double[32];
    final int[] contactId=new int[32];

    final World.Solid[] nearby=new World.Solid[256];
    final Contact patch=new Contact();
    double fx,fz;
    private final double[] loads=new double[4];
    private int wheels;

    Car(int model){
        this.model=model;
        if(model==0){
            width=1.76;length=4.02;height=1.48;wheelbase=2.49;track=1.49;radius=.31;
            mass=1160;motor=4.65;redline=41;backSpeed=7;lock=.57;rack=2.65;
            frontGrip=1.02;rearGrip=1.13;bias=.63;decel=7.95;com=.48;sag=.136;damping=.80;
        }else if(model==1){
            width=1.81;length=3.96;height=1.29;wheelbase=2.33;track=1.53;radius=.32;
            mass=1050;motor=5.8;redline=48;backSpeed=8;lock=.61;rack=3.2;
            frontGrip=1.08;rearGrip=1.20;bias=0;decel=9.7;com=.42;sag=.106;damping=.84;
        }else{
            width=2.00;length=5.18;height=2.21;wheelbase=3.21;track=1.7;radius=.36;
            mass=2120;motor=3.73;redline=37;backSpeed=6;lock=.548;rack=1.94;
            frontGrip=.94;rearGrip=1.04;bias=.46;decel=7.35;com=.68;sag=.158;damping=.74;
        }
        invMass=1/mass;
        invI=12*invMass/(length*length+width*width);
        reach=.5*hypot(width,length);
        place(0,0,0,0);
    }
    double speed(){return vx*sin(yaw)-vz*cos(yaw);}
    double lateralSpeed(){return vx*cos(yaw)+vz*sin(yaw);}
    static double clamp(double a,double cap){return max(-cap,min(cap,a));}
    void place(double x,double y,double z,double yaw){
        this.x=x;this.y=y;this.z=z;this.yaw=yaw;
        vx=vy=vz=yawRate=pitch=roll=pitchRate=rollRate=0;
        steering=gas=brake=hand=steer=spin=slip=impact=longitudinal=lateral=airtime=0;
        reverse=false;
        contacts=candidates=exhaustions=deck=material=wheels=0;
        axis();
        for(int i=0;i<4;i++){
            locate(i);wy[i]=y+radius;
            supported[i]=false;compression[i]=0;
        }
    }
    void axis(){fx=sin(yaw);fz=-cos(yaw);}
    private double along(int i){return (i<2?.5:-.5)*wheelbase;}
    private double across(int i){return ((i&1)==0?-.5:.5)*track;}
    private void locate(int i){
        wx[i]=x+along(i)*fx-across(i)*fz;
        wz[i]=z+along(i)*fz+across(i)*fx;
    }

    /** Settle an initial or recovered pose on the already selected deck. */
    boolean align(World w){
        axis();
        double avg=0,slope=0,bank=0;
        for(int i=0;i<4;i++){
            locate(i);
            if(!w.sample(wx[i],wz[i],y+.5,hits[i]) || abs(hits[i].y-y)>.5)return false;
            double h=hits[i].y;
            avg+=.25*h;
            slope+=along(i)*h/(wheelbase*wheelbase);
            bank-=across(i)*h/(track*track);
        }
        y=avg;pitch=atan(slope);roll=atan(bank);
        probe(w);
        return wheels==4;
    }

    /** Vertical ray limited by suspension reach, regardless of the decks overhead. */
    private void probe(World w){
        double rise=tan(pitch),cant=tan(roll);
        wheels=0;
        for(int i=0;i<4;i++){
            locate(i);
            double rest=y+along(i)*rise-across(i)*cant;
            World.Hit hit=hits[i];
            boolean ground=w.sample(wx[i],wz[i],rest+.29+max(0,-vy*DT),hit) && hit.y>=rest-DROOP;
            supported[i]=ground;
            compression[i]=ground?hit.y-rest:-DROOP;
            wy[i]=rest+compression[i]+radius;
            if(ground){
                if(wheels==0){deck=hit.deck;material=hit.material;}
                wheels++;
            }
        }
    }

    /** Tire impact against the bump stop. Use normal velocity at the wheel,
     * with pitch and roll inertia, so an axle or one wheel can land first.
     * Only penetrating wheels contribute. The position pass adds no energy. */
    private void land(World w){
        probe(w);
        double over=0;
        for(int i=0;i<4;i++)over=max(over,compression[i]-BUMP);
        if(over<=0)return;
        double ip=10/(length*length),ir=6/(width*width);
        double nose=0,bank=0,lift=0;
        for(int j=0;j<8;j++){
            boolean changed=false;
            for(int i=0;i<4;i++){
                if(!supported[i] || compression[i]<BUMP)continue;
                double a=along(i),b=across(i);
                World.Hit h=hits[i];
                double vn=vx*h.nx+(vy+pitchRate*a-rollRate*b)*h.ny+vz*h.nz;
                double m=a*a*ip+b*b*ir;
                if(vn<-.001){
                    double jn=-vn/(1+h.ny*h.ny*m);
                    vy+=h.ny*jn;vx+=h.nx*jn;vz+=h.nz*jn;
                    pitchRate+=a*jn*h.ny*ip;
                    rollRate-=b*jn*h.ny*ir;
                    impact=max(impact,jn);
                    changed=true;
                }
                double delta=compression[i]-BUMP-lift-a*nose+b*bank;
                if(delta>.0001){
                    double hgt=delta/(1+m);
                    lift+=hgt;nose+=a*hgt*ip;bank-=b*hgt*ir;
                    changed=true;
                }
            }
            if(!changed)break;
        }
        y+=lift;
        pitch=clamp(atan(tan(pitch)+nose),.38);
        roll=clamp(atan(tan(roll)+bank),.28);
        probe(w);
    }

    /** Independent spring and damping forces in acceleration units. Tire load
     * cannot be negative. Relative velocity includes the slope below the tire. */
    private void dynamics(World w){
        axis();
        probe(w);
        double u=speed(),v=lateralSpeed(),absU=abs(u);
        double speedFactor=u*u/155;
        double desired=steering*lock/(1+speedFactor);
        steer+=clamp(desired-steer,rack*DT);
        double sn=sin(steer),cs=cos(steer);
        double az=-G,gx=0,gz=0,pm=0,rm=0;
        double k=G/sag,d=2*damping*sqrt(k);
        for(int i=0;i<4;i++){
            loads[i]=0;
            if(!supported[i])continue;
            World.Hit h=hits[i];
            double a=along(i),b=across(i);
            double normal=max(.5,h.ny);
            double terrain=-((vx-yawRate*(wz[i]-z))*h.nx+(vz+yawRate*(wx[i]-x))*h.nz)/normal;
            double speed=terrain-vy-pitchRate*a+rollRate*b;
            double load=.25*max(0,min(5*G,G+k*compression[i]+d*speed
                         +max(0,compression[i]-BUMP)*240));
            loads[i]=load;
            az+=load;
            pm+=a*load;rm-=b*load;
            gx+=load*h.nx/normal;gz+=load*h.nz/normal;
        }
        double forward=gx*fx+gz*fz,right=-gx*fz+gz*fx;
        // Aero drag, applied even during a jump, dissipates kinetic energy.
        double air=.00087*hypot(u,v);
        double fa=-air*u,ra=-air*v;
        double ya=0;
        double rpm=max(0,reverse?-u/backSpeed:u/redline);
        double drive=gas*(reverse?-1:1)*(reverse?motor*.75:motor)*clamp(1-rpm*rpm,1);
        // Coupe differential limits wheelspin once the back axle is sliding.
        if(model==1)drive/=1+.21*max(0,abs(v-wheelbase*.5*yawRate)-1.75);
        double service=brake*decel;
        double maxSlip=0;
        for(int i=0;i<4;i++){
            if(loads[i]<=0)continue;
            boolean front=i<2;
            double a=along(i),b=across(i);
            double c=front?cs:1,s=front?sn:0;
            double along=u-b*yawRate,side=v+a*yawRate;
            double wheel=along*c+side*s,drift=side*c-along*s;
            double limit=loads[i]*SURFACE[hits[i].material]*(front?frontGrip:rearGrip);
            double torque=drive*(front?bias:1-bias)*.5;
            // Bias forward under braking. Include static road slope in the
            // request to hold speed at zero even on a ramp.
            double slow=(.19+.007*absU)*.25+service*(front?.331:.169)+(front?0:hand*5);
            double f=torque-clamp(.25*(wheel/DT+forward)+torque,slow);
            f=clamp(f,limit);
            double lateralLimit=sqrt(max(0,limit*limit-f*f))*(front?1:1-.83*hand);
            // Cornering stiffness blends into a low-speed rolling constraint.
            double gain=min(38,(front?79:91)/sqrt(1+wheel*wheel));
            double l=clamp(-.25*(drift*gain+right),lateralLimit);
            maxSlip=max(maxSlip,min(1,max(abs(drift)-abs(wheel)*.048,0)*.31));
            double F=c*f-s*l,R=c*l+s*f;
            fa+=F;ra+=R;
            ya+=a*R-b*F;
        }
        airtime=wheels==0?airtime+DT:0;
        slip=maxSlip;
        longitudinal=fa+forward;lateral=ra+right;
        vx+=(fa*fx-ra*fz+gx)*DT;
        vz+=(fa*fz+ra*fx+gz)*DT;
        vy+=az*DT;
        yawRate+=ya*mass*invI*DT;
        // Driving raises the nose. A right turn loads the left tires.
        pitchRate+=(pm+com*(fa+forward))*(10/(length*length))*DT;
        rollRate+=(rm-com*(ra+right))*(6/(width*width))*DT;
        pitchRate=clamp(pitchRate,1.5);rollRate=clamp(rollRate,1.6);
        if(wheels==0){pitchRate*=.98;rollRate*=.98;}
        pitch=clamp(pitch+pitchRate*DT,.38);
        roll=clamp(roll+rollRate*DT,.28);
        spin=(spin+u*DT/radius)%(PI*2);
    }

    boolean clear(World w,Car[] cars,int count){
        axis();
        candidates=w.query(x,z,reach+.1,nearby);
        for(int i=0;i<candidates;i++)if(patch.hit(this,nearby[i],.035))return false;
        for(int i=0;i<count;i++)if(cars[i]!=this && patch.hit(this,cars[i],.25))return false;
        return true;
    }
    static void step(World w,Car[] cars,int count){
        double bound=0;
        for(int i=0;i<count;i++){
            Car a=cars[i];
            a.contacts=0;a.impact=0;
            a.dynamics(w);
            double sweep=(hypot(a.vx,a.vz)+a.reach*abs(a.yawRate)+abs(a.vy))*DT;
            bound=max(bound,sweep);
            a.candidates=w.query(a.x,a.z,a.reach+sweep+.5,a.nearby);
        }
        // A moving corner travels at most 8 cm before testing a 10 cm wall.
        int steps=max(1,(int)ceil(bound/.08));
        if(steps>32){
            steps=32;
            for(int i=0;i<count;i++)cars[i].exhaustions++;
        }
        double dt=DT/steps;
        for(int j=0;j<steps;j++){
            for(int i=0;i<count;i++){
                Car a=cars[i];
                a.x+=dt*a.vx;a.z+=dt*a.vz;a.y+=dt*a.vy;a.yaw+=dt*a.yawRate;
                a.axis();
            }
            Contact.solve(cars,count);
        }
        for(int i=0;i<count;i++)cars[i].land(w);
    }
}
