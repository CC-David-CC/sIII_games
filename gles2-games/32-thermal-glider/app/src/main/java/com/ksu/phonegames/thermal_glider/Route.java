package com.ksu.phonegames.thermal_glider;

import static java.lang.Math.*;

final class Route {
    static final double OPENING = 4.4;
    static final double HALF_WIDTH = 6;
    static final double RUNWAY = 36;
    static final double LIFT_RADIUS = 12;
    final String title, brief;
    final double height, liftX, liftZ, stripX, stripZ;
    final Gate[] gates;
    final boolean climb, bank, landing;
    final int index;
    final double par;

    static final class Gate {
        final double x,y,z,nx,nz;
        Gate(double x,double y,double z,double angle) {
            this.x=x;
            this.y=y;
            this.z=z;
            nx=sin(angle);
            nz=-cos(angle);
        }
        double along(double px,double pz) { return (px-x)*nx+(pz-z)*nz; }
        double side(double px,double pz) { return (pz-z)*nx-(px-x)*nz; }
    }

    Route(int id,String title,String brief,double par,double height,double lx,double lz,double... xyz) {
        this.index=id;
        this.title=title;
        this.brief=brief;
        this.par=par;
        this.height=height;
        liftX=lx;
        liftZ=-lz;
        climb=id==1;
        bank=id==0;
        landing=!climb && !bank;
        gates=new Gate[xyz.length/3];
        for (int i=0;i<gates.length;i++) {
            int k=i*3;
            double dx=xyz[k]-(k==0?0:xyz[k-3]);
            double distance=xyz[k+2]-(k==0?0:xyz[k-1]);
            double approach=atan2(dx,distance);
            double exit=k+3==xyz.length?0:atan2(xyz[k+3]-xyz[k],xyz[k+5]-xyz[k+2]);
            gates[i]=new Gate(xyz[k],xyz[k+1],-xyz[k+2],(approach+exit)/2);
        }
        stripX=gates.length==0?0:gates[gates.length-1].x;
        stripZ=gates.length==0?-18:gates[gates.length-1].z-18;
    }

    static final Route[] ALL = {
        new Route(0,"First bank","Pass both amber hoops. Turn left after the first.",14,16,38,38,
            0,13,24, -11,9,60),
        new Route(1,"Rising air","Circle in the turquoise lift until you reach 16 m.",11,8,8,24),
        new Route(2,"Final approach","Descend over the stripes. Touch down wings level.",10,8,32,32,
            0,5.5,21),
        new Route(3,"Coral coast","Follow the gentle S through five hoops and land.",26,21,33,63,
            0,18,22, -11,14.5,46, -15,11,70, -3,8.5,94, -3,5.5,118),
        new Route(4,"Sunset ridge","Cut through lift after hoop two to reach the ridge.",28,14,-10,57,
            0,11,20, -8,8.5,42, -12,15,74, 4,10.5,98, 4,5.5,121),
        new Route(5,"Twin capes","Bank across the bay. Dive gently after the updraft.",30,18,9,85,
            5,15,23, 22,11,45, 15,8,68, 3,13.5,102, -9,5.5,130)
    };
}
