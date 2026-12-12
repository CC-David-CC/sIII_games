package com.ksu.phonegames.game42;

import static java.lang.Math.*;

/** Previous fixed tick used for drawing only. */
final class Pose {
    double x,y,z,yaw,pitch,roll,spin,steer;
    final double[] wx=new double[4],wy=new double[4],wz=new double[4];
    void capture(Car c){
        x=c.x;y=c.y;z=c.z;yaw=c.yaw;pitch=c.pitch;roll=c.roll;spin=c.spin;steer=c.steer;
        for(int i=0;i<4;i++){wx[i]=c.wx[i];wy[i]=c.wy[i];wz[i]=c.wz[i];}
    }
    static double mix(double a,double b,double t){return a+(b-a)*t;}
    void draw(Batch b,Car c,double t,int rgb){
        double angle=yaw+Chase.wrap(c.yaw-yaw)*t;
        b.frame(mix(x,c.x,t),mix(y,c.y,t),mix(z,c.z,t),angle,mix(pitch,c.pitch,t),mix(roll,c.roll,t));
        double w=c.width,l=c.length,h=c.height;
        b.box(0,h*.38,0,w,h*.48,l,rgb);
        b.box(0,h*.78,-l*.065,w*.84,h*.30,l*.53,0x213b50);
        b.box(0,h-.045,-l*.065,w*.86,.09,l*.54,rgb);
        for(int i=-1;i<=1;i+=2){
            b.box(i*w*.334,h*.48,-l*.5,w*.255,.16,.034,c.brake>.05||c.hand>.2?0xff3827:c.reverse?0xfaffee:0xab272f);
        }
        for(int i=0;i<4;i++){
            b.frame(mix(wx[i],c.wx[i],t),mix(wy[i],c.wy[i],t),mix(wz[i],c.wz[i],t),angle+(i<2?mix(steer,c.steer,t):0),0,0);
            b.wheel(c.radius,spin+Chase.wrap(c.spin-spin)*t,8);
        }
    }
}
