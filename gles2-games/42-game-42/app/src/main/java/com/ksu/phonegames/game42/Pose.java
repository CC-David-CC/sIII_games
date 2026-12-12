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
    void draw(Batch b,Car c,double t,int rgb,boolean near){
        double angle=yaw+Chase.wrap(c.yaw-yaw)*t;
        b.frame(mix(x,c.x,t),mix(y,c.y,t),mix(z,c.z,t),angle,mix(pitch,c.pitch,t),mix(roll,c.roll,t));
        double w=c.width,l=c.length,h=c.height;
        boolean van=c.model==2, coupe=c.model==1;
        double belt=h*(van?.52:.595), back=-l*.5;
        double roofWidth=w*(van?.95:.78), roofLength=l*(van?.75:coupe?.31:.435);
        double rear=van?-.119:coupe?-.068:-.102;
        double glassTop=h-.085;
        b.taper(.185,belt,w*.975,l,0,w,l*.966,0,rgb);
        b.taper(belt+.002,glassTop,w*.932,l*(van?.834:.642),l*(van?-.078:-.061),
                roofWidth,roofLength,l*rear,0x32546a);
        b.box(0,h-.04,l*rear,roofWidth+.037,.08,roofLength+.039,rgb);
        if(van)b.box(0,(belt+h)*.5,-.222*l,w*.968,h-belt-.012,l*.548,rgb);
        if(near){
            b.box(0,.273,back+.052,w*.99,.151,.15,0x243342);
            b.box(0,belt-.027,0,w*1.008,.063,l*.98,0xffc078);
            b.panel(0,.47,back-.009,.47,.145,0xffecc3);
            b.panel(0,.47,back-.012,.325,.056,0x204458);
            b.panel(0,belt-.146,back-.012,.125,.067,0xf8dec1);
            b.panel(0,.347,-back+.01,w*.58,.154,0x132330);
            if(van){
                b.panel(0,h*.69,back,.024,h*.49,0x363e4b);
                for(int j=-1;j<=1;j+=2)b.panel(j*w*.215,h*.73,back-.005,w*.393,h*.273,0x203747);
            }else{
                for(int j=-1;j<=1;j+=2){
                    b.box(j*w*.464,belt+.084,l*.182,.169,.118,.179,rgb);
                    b.box(j*roofWidth*.491,h-.078,l*rear,.064,.117,roofLength,0xffc078);
                }
                if(coupe)b.box(0,belt+.05,-l*.458,w,.083,.16,0x232a33);
            }
        }
        for(int i=-1;i<=1;i+=2){
            b.panel(i*w*.33,belt-.16,back-.017,w*.26,.19,0x471732);
            b.panel(i*w*.34,belt-.147,back-.025,w*.204,.116,c.brake>.05||c.hand>.2?0xff5135:0xcb2432);
            b.panel(i*w*.202,belt-.147,back-.025,w*.047,.11,c.reverse?0xffffff:0x718794);
            b.panel(i*w*.321,belt-.15,-back+.016,w*.263,.123,0xffedb1);
        }
        if(!near)return;
        // Shadow follows each axle's actual support, including bank and grade.
        boolean ground=true;
        for(int i=0;i<4;i++)ground&=c.supported[i];
        if(ground){
            for(int j=0;j<4;j++){
                int i=j==2?3:j==3?2:j;
                World.Hit a=c.hits[i];
                double u=mix(wx[i],c.wx[i],t),v=mix(wz[i],c.wz[i],t);
                double dx=(u-b.x0)*.145,dz=(v-b.z0)*.145;
                b.vertex(u+dx,a.y+.027-(a.nx*(u+dx-c.wx[i])+a.nz*(v+dz-c.wz[i]))/a.ny,v+dz,0x27303b);
            }
            b.endQuad();
        }
        for(int i=0;i<4;i++){
            b.frame(mix(wx[i],c.wx[i],t),mix(wy[i],c.wy[i],t),mix(wz[i],c.wz[i],t),angle+(i<2?mix(steer,c.steer,t):0),0,0);
            b.wheel(c.radius,spin+Chase.wrap(c.spin-spin)*t,8);
        }
    }
}
