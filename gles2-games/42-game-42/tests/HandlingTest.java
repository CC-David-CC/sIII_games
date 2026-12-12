package com.ksu.phonegames.game42;

import static java.lang.Math.*;
import java.util.Locale;

/** All probes run the same integrator, geometry and input range as Android. */
public final class HandlingTest {
    static final double SIXTY=60/3.6;
    static World field(int material){
        World w=new World(true);
        w.flat("surface",0,material,-3000,-3000,3000,3000,0);
        return w;
    }
    private final World city=new World(),dry=field(0),loose=field(1),damp=field(2);
    private final Car c;
    private final Car[] cars;
    private final Controls u=new Controls();
    private HandlingTest(int model){
        c=new Car(model);cars=new Car[]{c};
    }
    private void step(World w){
        u.apply(c);
        Car.step(w,cars,1);
        assert c.exhaustions==0 && c.contacts==0 && c.airtime==0:
            "unexpected contact or lift "+c.model+" at "+c.x+", "+c.z;
    }
    private void apron(){
        c.place(-170,0,45,PI*.5);
        assert c.align(city)&&c.clear(city,cars,1);
        u.clear();
    }
    private double circle(double dir){
        c.place(0,0,49,PI*.5);
        u.clear();u.steer=dir;
        for(int i=0;i<90;i++)step(city);
        assert c.yaw==PI*.5 && c.speed()==0:"steering rotated parked car";
        double minX=1e6,maxX=-1e6;
        // Get up to walking pace. Sample an entire later circle at steady speed.
        double start=0;
        int t=0;
        while(t++<3000){
            u.gas=min(1,max(0,.1+1.25*(1.5-c.speed())));
            step(city);
            if(t<=300){start=c.yaw;continue;}
            int outside=dir==1?0:1;
            minX=min(minX,c.wx[outside]);maxX=max(maxX,c.wx[outside]);
            if((c.yaw-start)*dir>=PI*2)break;
        }
        assert t<3000 && abs(c.speed()-1.5)<.12;
        return maxX-minX+.22;  // add tread width
    }
    private double coast(boolean coast){
        apron();
        c.vx=SIXTY;
        u.brake=coast?0:1;
        int n=0;
        while(c.speed()>(coast?40/3.6:.01) && n++<1200)step(city);
        assert n<1200;
        if(!coast){
            for(int i=0;i<60;i++)step(city);
            assert abs(c.speed())<.001;
        }
        return c.x+170;
    }
    private double brakeOn(World w){
        apron();
        c.vx=SIXTY;
        u.brake=1;
        int n=0;
        while(hypot(c.vx,c.vz)>.01 && n++<800)step(w);
        assert n<800;
        return c.x+170;
    }
    private double slide(double correction,boolean lock){
        apron();
        c.vx=16;
        u.steer=.6;u.gas=.1;
        for(int t=0;t<108;t++){
            if(t==18 && lock)u.hand=1;
            if(t==36){u.hand=0;u.steer=correction;u.gas=.15;}
            if(t==54)u.steer=0;
            step(dry);
        }
        return c.lateralSpeed();
    }
    private double slalom(){
        c.place(-170,0,27,PI/2);
        u.clear();
        int marker=0;
        double worst=0;
        for(int t=0;t<2000 && marker<6;t++){
            if(t%6==0){
                double targetX=c.x+7;
                double targetZ=27-4*cos((targetX+150)*PI/25);
                double delta=atan2(targetZ-c.z,7)+PI/2-c.yaw;
                u.steer=Car.clamp(delta*1.72-c.yawRate*.16,1);
                u.gas=min(1,max(0,.14+(7.5-c.speed())*.4));
            }
            step(city);
            if(c.x>=-150+25*marker){
                double targetZ=(marker%2==0?23:31);
                worst=max(worst,abs(c.z-targetZ));
                marker++;
            }
        }
        assert marker==6 && worst<2.9:"slalom "+c.model+" count "+marker+" worst "+worst;
        return worst;
    }

    private double bend(double gas){
        apron();c.vx=16;
        u.gas=gas;u.steer=.74;
        double lateral=0;
        for(int i=0;i<180;i++){
            step(dry);
            lateral=max(lateral,abs(c.lateralSpeed()));
            assert c.speed()>7:"spin on sustained turn";
        }
        double curvature=c.yawRate/c.speed();
        if(gas>0)assert curvature<.8*tan(c.steer)/c.wheelbase:"expected understeer";
        if(c.model==1){
            if(gas==1)assert lateral>5 && lateral<7;
            else assert lateral<3.5:"medium throttle spin";
        }
        return curvature;
    }

    private double run(){
        apron();u.gas=1;
        int ticks=0;
        while(c.speed()<SIXTY && ticks++<600)step(city);
        assert ticks<600;
        if(c.model==0)assert ticks>=240 && ticks<=360;
        double zero=ticks/60.;
        double dist=coast(false),coast=coast(true);
        double dirt=brakeOn(loose),wet=brakeOn(damp);
        assert dirt>wet && wet>dist:dist+" damp "+wet+" loose "+dirt;
        if(c.model==0)assert dist>=15 && dist<=22;
        World mixed=field(World.ASPHALT);
        mixed.flat("shoulder",0,World.LOOSE,-200,45,40,60,0);
        double split=brakeOn(mixed);
        assert split>dist && split<dirt && abs(c.yaw-PI/2)>.01:"mixed "+split+" "+c.yaw;
        double diameter=circle(1);
        assert abs(diameter-circle(-1))<.005;
        if(c.model==0)assert diameter>=10 && diameter<=12;
        double error=slalom();
        double lift=bend(0),medium=bend(.64),power=bend(1);
        assert lift>1.7*medium && lift>1.7*power:"lift should tighten the turn";
        double free=slide(0,false),swing=slide(0,true),caught=slide(-1,true);
        assert abs(swing)>abs(free)+.1 && abs(caught)<abs(swing) && abs(caught)<.5;
        apron();u.gas=1;
        for(int i=0;i<3600;i++)step(dry);
        double top=c.speed()*3.6;
        assert abs(c.longitudinal)<.01:"terminal speed unreached";
        if(c.model==0)assert top>=115 && top<=135;
        apron();
        c.place(30,0,45,PI*.5);
        u.gas=1;u.reverse=true;
        for(int i=0;i<1200;i++)step(city);
        double reverse=-c.speed()*3.6;
        assert reverse>15 && reverse<30;
        u.steer=1;
        for(int i=0;i<45;i++)step(city);
        assert c.yawRate<-.25;
        double before=c.speed();
        assert !u.shift(c)&&u.reverse&&u.brake==0;
        u.reverse=false;
        step(city);
        assert before<-.5 && c.speed()<-.4 && c.reverse && c.brake>0;
        u.set(0,0,1,0,true,false);
        for(int i=0;i<240;i++)step(city);
        assert abs(c.speed())<.01&&c.reverse;
        assert u.shift(c)&&!u.reverse;
        step(city);
        assert !c.reverse;
        c.vx=.31;c.vz=0;
        assert !u.shift(c)&&!u.reverse;
        c.vx=.29;
        assert u.shift(c)&&u.reverse;
        System.out.printf(Locale.ROOT,
          "handling,%d,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.4f,%.4f,%.4f%n",
          c.model,zero,dist,diameter,top,reverse,coast,dirt,wet,split,error,free,swing,caught,lift,medium,power);
        return diameter;
    }

    public static void main(String[] args){
        System.out.println("test,model,to60s,stop_m,diam_m,max_kmh,reverse_kmh,coast60to40_m,loose_m,damp_m,mixed_m,slalom_error_m,side_no_hand,side_hand,side_caught,lift_curvature,medium_curvature,power_curvature");
        double compact=new HandlingTest(0).run(),coupe=new HandlingTest(1).run(),van=new HandlingTest(2).run();
        assert van>compact+2 && van>coupe+3;
    }
}
