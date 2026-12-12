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
        b.taper(.245,belt-.1,w*.92,l-.028,0,w,l,0,rgb);
        b.taper(belt-.098,belt,w,l-.001,0,w*.94,l*.946,0,rgb);
        b.taper(belt+.002,glassTop,w*.932,l*(van?.834:.642),l*(van?-.078:-.061),
                roofWidth,roofLength,l*rear,0x32546a);
        b.box(0,h-.04,l*rear,roofWidth+.037,.08,roofLength+.039,rgb);
        if(van)b.box(0,(belt+h)*.5,-.222*l,w*.968,h-belt-.012,l*.548,rgb);
        if(near){
            b.taper(.195,.345,w*.88,.205,back+.094,w*.977,.232,back+.088,0x263242);
            b.panel(0,.298,back-.034,w*.86,.045,0x789295);
            b.panel(0,.455,back-.025,w*.48,.197,0x252d3a);
            b.panel(-w*.318,.242,back-.03,.175,.077,0xa4aaaa);
            b.panel(-w*.318,.242,back-.04,.138,.051,0x0a1723);
            b.panel(0,belt-.059,back-.01,w*.926,.044,0xffaa6e);
            b.panel(0,belt-.234,back-.008,w*.933,.037,0x692c2a);
            b.panel(0,.47,back-.031,.47,.145,0xffecc3);
            b.panel(0,.47,back-.033,.325,.056,0x204458);
            b.panel(0,belt-.146,back-.012,.125,.067,0xf8dec1);
            // Recessed grille, two chrome bars, bumper and fog lamps. Mount
            // all panels in the body frame before switching to the wheels.
            b.panel(0,.311,-back+.018,w*.91,.147,0x233644);
            b.panel(0,belt-.17,-back+.021,w*.365,.21,0x132330);
            b.panel(0,belt-.147,-back+.027,w*.336,.024,0x86a3a9);
            b.panel(0,belt-.205,-back+.027,w*.336,.021,0x86a3a9);
            b.panel(0,belt-.178,-back+.032,.086,.08,0xffda92);
            b.panel(0,.365,-back+.029,w*.88,.032,0xc8d4cc);
            for(int j=-1;j<=1;j+=2){
                b.panel(j*w*.321,belt-.16,-back+.012,w*.275,.179,0x243448);
                b.panel(j*w*.438,belt-.158,-back+.023,.055,.113,0xff982e);
                b.panel(j*w*.351,.299,-back+.023,.14,.051,0xfff4d3);
                b.panel(j*w*.406,belt-.135,back-.032,.053,.104,0xffac44);
                b.panel(j*w*.349,belt-.124,back-.031,w*.119,.023,0xff8b6e);
                // Glass catches a band of skylight along the upper windshield.
                if(!van){
                    double lf=.26;
                    double edge=rear+roofLength/(2*l);
                    double q=roofWidth*.47;
                    b.corner(0,j*.018,glassTop-.026,l*edge+.025);
                    b.corner(1,j*q,glassTop-.026,l*edge+.025);
                    b.corner(2,j*(q+.036),glassTop-.134,l*mix(edge,lf,.27)+.026);
                    b.corner(3,j*.018,glassTop-.134,l*mix(edge,lf,.27)+.026);
                    b.quad(0,1,2,3,0x658798);
                }
            }
            if(c.model==0){
                // Offset racing stripes. They stop at the windshield and stay
                // above the actual roof even when the suspension is loaded.
                for(int j=0;j<2;j++){
                    double x=j==0?-.33:-.175, width=j==0?.214:.043;
                    int paint=j==0?0xffe9ac:0x192e40;
                    b.corner(0,x-width/2,h+.008,l*rear-roofLength/2);
                    b.corner(1,x+width/2,h+.008,l*rear-roofLength/2);
                    b.corner(2,x+width/2,h+.008,l*rear+roofLength/2);
                    b.corner(3,x-width/2,h+.008,l*rear+roofLength/2);
                    b.quad(0,1,2,3,paint);
                    b.corner(0,x-width/2,belt+.011,l*.26);
                    b.corner(1,x+width/2,belt+.011,l*.26);
                    b.corner(2,x+width/2,belt+.011,l*.47);
                    b.corner(3,x-width/2,belt+.011,l*.47);
                    b.quad(0,1,2,3,paint);
                }
            }
            if(van){
                b.panel(0,h*.69,back-.013,.024,h*.49,0x363e4b);
                b.panel(0,h*.895,back-.016,.42,.082,c.brake>.05?0xff7360:0x792531);
                for(int j=-1;j<=1;j+=2){
                    b.panel(j*w*.09,h*.59,back-.016,.157,.058,0x253746);
                    b.box(j*w*.487,h*.59,l*-.214,.024,.103,l*.53,0xffe2ab);
                }
                for(int j=-1;j<=1;j+=2)b.panel(j*w*.215,h*.73,back-.005,w*.393,h*.273,0x203747);
            }else{
                for(int j=-1;j<=1;j+=2){
                    b.box(j*w*.464,belt+.084,l*.182,.169,.118,.179,rgb);
                    b.box(j*roofWidth*.491,h-.078,l*rear,.064,.117,roofLength,0xffc078);
                }
                // Defroster, wiper and roof seam follow the sloping rear glass.
                double lo=-l*.382,hi=l*rear-roofLength*.5;
                for(int j=1;j<6;j++){
                    double t0=j/6.;
                    b.panel(0,mix(belt,glassTop,t0),mix(lo,hi,t0)-.014,w*.68,.012,0x517281);
                }
                b.panel(0,glassTop-.037,hi-.085,.4,.045,c.brake>.05?0xff4934:0x932337);
                b.box(0,belt+.077,lo+.027,w*.45,.027,.142,0x192f3d);
                b.box(0,h+.023,l*rear-roofLength*.35,.115,.061,.21,0x24394c);
                b.box(0,h+.105,l*rear-roofLength*.35,.023,.166,.025,0x273a4d);
                if(coupe)b.box(0,belt+.05,-l*.458,w,.083,.16,0x232a33);
            }
        }
        for(int i=-1;i<=1;i+=2){
            b.panel(i*w*.33,belt-.16,back-.017,w*.26,.19,0x471732);
            b.panel(i*w*.34,belt-.147,back-.025,w*.204,.116,c.brake>.05||c.hand>.2?0xff5135:0xcb2432);
            b.panel(i*w*.194,belt-.147,back-.025,w*.075,.123,c.reverse?0xffffff:0x51616b);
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
                double dx=(u-b.x0)*.17-.27,dz=(v-b.z0)*.17+.41;
                if(i>1){dx-=.79*sin(angle);dz+=.79*cos(angle);}
                b.vertex(u+dx,a.y+.027-(a.nx*(u+dx-c.wx[i])+a.nz*(v+dz-c.wz[i]))/a.ny,v+dz,0x3c4d60);
            }
            b.endQuad();
            for(int j=0;j<4;j++){
                int i=j==2?3:j==3?2:j;
                World.Hit a=c.hits[i];
                double u=mix(wx[i],c.wx[i],t),v=mix(wz[i],c.wz[i],t);
                double dx=(u-b.x0)*.16,dz=(v-b.z0)*.16;
                b.vertex(u+dx,a.y+.036-(a.nx*(u+dx-c.wx[i])+a.nz*(v+dz-c.wz[i]))/a.ny,v+dz,0x172235);
            }
            b.endQuad();
        }
        for(int i=0;i<4;i++){
            b.frame(mix(wx[i],c.wx[i],t),mix(wy[i],c.wy[i],t),mix(wz[i],c.wz[i],t),angle+(i<2?mix(steer,c.steer,t):0),0,0);
            b.wheel(c.radius,spin+Chase.wrap(c.spin-spin)*t,8);
        }
    }
}
