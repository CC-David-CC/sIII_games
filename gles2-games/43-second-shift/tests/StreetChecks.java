package com.ksu.phonegames.game42;

import static java.lang.Math.*;
import java.io.*;

public class StreetChecks {
    static byte[] bytes;
    static City fresh(){
        City c=new City(PolicyBank.read(bytes));
        for(Person p:c.people) p.rest=10000;
        return c;
    }
    static void check(City c){
        for(Person p:c.people)if(p.car<0){
            for(Person q:c.people)if(q.id>p.id&&q.car<0&&abs(p.y-q.y)<1.7){
                double dx=p.x-q.x,dz=p.z-q.z;
                if(!(dx*dx+dz*dz>=.49-1e-10))throw new AssertionError(c.tick+" people "+p.id+" "+q.id);
            }
            for(int v=0;v<24;v++){
                Car a=c.cars[v];
                if(p.y+1.75<a.y||p.y>a.y+a.height)continue;
                double dx=p.x-a.x,dz=p.z-a.z;
                double side=max(0,abs(a.fz*dx-a.fx*dz)-a.width/2);
                double end=max(0,abs(a.fx*dx+a.fz*dz)-a.length/2);
                if(!(side*side+end*end>=.1225-1e-10))throw new AssertionError(
                    c.tick+" car "+v+" overlaps "+p.id+" at "+p.x+","+p.z);
            }
        }
    }
    static void run(City c,int count){
        for(int i=0;i<count;i++){c.step();check(c);}
    }
    static void walking(){
        City c=fresh();Person kit=c.people[0],mina=c.people[3];
        mina.x=0;mina.z=4;c.walkZ=-1;
        run(c,120);
        if(!(kit.z>=4.7&&kit.z<4.8))throw new AssertionError("Contact boundary");
        c.walkX=1;run(c,40);c.walkX=0;run(c,12);
        if(!(kit.x>1&&kit.z<4))throw new AssertionError("Contact boundary");
        c=fresh();c.walkZ=-1;run(c,80);
        if(!(c.people[0].z>=2.36&&c.people[0].z<2.46))throw new AssertionError("Contact boundary");
    }
    static void drive(boolean reverse,double yaw){
        City c=fresh();c.board(0,0,0);
        Car a=c.cars[0];Person m=c.people[3];
        a.place(0,0,-50,yaw);a.align(c.world);
        double dir=reverse?-1:1;
        m.x=a.fx*6*dir;m.z=-50+a.fz*6*dir;
        a.reverse=reverse;a.vx=a.fx*38*dir;a.vz=a.fz*38*dir;
        c.controls.set(0,1,0,0,reverse,false);
        run(c,110);
        if(!((a.x-m.x)*a.fx*dir+(a.z-m.z)*a.fz*dir<0))throw new AssertionError("Contact boundary");
        if(!(hypot(a.x-m.x,a.z-m.z)>=a.length*.5+.35))throw new AssertionError("Contact boundary");
        if(!(abs(a.speed())<.1))throw new AssertionError(reverse+" yaw "+yaw+" speed "+a.speed()+" gap "+hypot(a.x-m.x,a.z-m.z));
        double gap=hypot(a.x-m.x,a.z-m.z);
        c.controls.reverse=!reverse;run(c,110);
        if(!(hypot(a.x-m.x,a.z-m.z)>gap+.1))throw new AssertionError("Contact boundary");
    }
    static void stacked(){
        City c=fresh();c.board(0,0,0);
        Car a=c.cars[0];Person m=c.people[3];
        a.place(0,7,-142,0);a.align(c.world);m.x=0;m.z=-150;
        c.controls.gas=1;run(c,150);
        if(!(a.z< -151&&a.y>6))throw new AssertionError("Contact boundary");
    }
    public static void main(String[] args)throws Exception{
        if(bytes==null){
            File f=new File("app/src/main/assets/city.nn");
            bytes=new byte[(int)f.length()];
            try(DataInputStream input=new DataInputStream(new FileInputStream(f))){input.readFully(bytes);}
        }
        walking();stacked();
        for(double yaw:new double[]{0,.63,-1.4,2.8}){drive(true,yaw);drive(false,yaw);}
        City c=new City(PolicyBank.read(bytes));
        check(c);run(c,5400);
        System.out.println("Solid walkers, car noses and tails, angled high-speed approaches, separate decks and 5,400 busy ticks passed");
    }
}
