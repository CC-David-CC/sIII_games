package com.ksu.phonegames.game42;
import java.io.*;
import static java.lang.Math.*;

/** Host controller for the actual campaign. Only use orders available to the UI.
 * No position fixtures, traffic overrides, special physics or timeline edits. */
public class Trip {
    City c;
    byte[] bytes;
    Person p(){return c.people[c.player];}
    void run(int n){while(n-->0){c.step();StreetChecks.check(c);}}
    void state(String what){
        Person p=p();
        System.out.printf("%6d  S%02d %s (%5.1f %5.1f %6.1f) %s car %d case %d %s%n",
            c.tick,c.shift+1,p.name,p.x,p.y,p.z,what,p.car,c.stage,c.notice);
    }
    void collect(){
        for(Ledger.Change e:c.ledger.drain()){
            if(records!=null)records.println(e.tick+"\t"+e.shift+"\t"+e.kind+"\t"+e.incident+
                "\t"+e.actor+"\t"+e.subject+"\t"+e.detail);
        }
    }
    java.io.PrintStream records;
    void next(){
        state("finish");
        if(!c.completed)throw new AssertionError(c.task());
        c.nextShift();collect();
        // Same checkpoint and policy load used after process death.
        c=City.restore(PolicyBank.read(bytes),c.save());
    }
    void walk(double x,double z,int n){
        c.walkX=x;c.walkZ=z;run(n);c.walkX=c.walkZ=0;run(2);
    }
    void go(double x,double z,double stop){
        for(int i=0;i<360;i++){
            double dx=x-p().x,dz=z-p().z,r=hypot(dx,dz);
            if(r<stop)break;
            c.walkX=dx/r;c.walkZ=dz/r;run(4);
        }
        walk(0,0,1);state("walk");
    }
    void board(){
        c.interact();run(25);state("door");
    }
    void drive(boolean reverse,double limit,double... points){
        Person p=p();
        if(p.car<0||p.seat!=0)throw new AssertionError("Driver required");
        Car a=c.cars[p.car];
        for(int j=0;j<points.length;j+=2){
            double x=points[j],z=points[j+1];
            boolean stop=j+2==points.length;
            int end=c.tick+2400;
            while(true){
                double dx=x-p.x,dz=z-p.z,r=hypot(dx,dz);
                if(r<(stop?.85:6.2))break;
                if(c.tick>end){state("stuck");throw new AssertionError(x+" "+z+" error "+r);}
                double angle=Chase.wrap(atan2(dx,-dz)-a.yaw-(reverse?PI:0));
                double dir=reverse?-1:1;
                double target=min(limit,stop?sqrt(8*r):limit);
                if(abs(angle)>.4)target=min(5,target);
                double error=target-dir*a.speed();
                c.controls.set(dir*angle*1.55-a.yawRate*.16*dir,error*.45,-error*.27,0,reverse,false);
                run(5);
            }
        }
        c.controls.set(0,0,1,0,reverse,false);
        run(75);state("park");
    }
    void play()throws Exception{
        if(bytes==null){
            File file=new File("app/src/main/assets/city.nn");
            bytes=new byte[(int)file.length()];
            try(DataInputStream in=new DataInputStream(new FileInputStream(file))){in.readFully(bytes);}
        }
        c=new City(PolicyBank.read(bytes));
        walk(0,-1,43);board();
        drive(false,11,0,-42);c.act();next();
        drive(true,7,-4,-1);state("pickup");

        c.act();run(25);
        if(c.passenger[0]!=25)throw new AssertionError(c.notice);
        drive(false,8,14,0,42,0);
        c.act();run(25);next();
        drive(false,9,71,0,78,-9,78,-43,70,-50,33,-50,28,-58,28,-134,19,-149,10,-150);
        c.act();next();
        for(int j=0;j<12&&!c.completed;j++){c.act();run(30);}
        next();
        state("back");
        drive(true,7,19,-150,28,-139,28,-63,36,-50,78,-50);
        c.act();next();
        board();c.act();run(140);
        state("hail");
        go(82,-42,.5);go(c.goalX,c.goalZ,2.6);
        board();run(153);board();if(p().car>=0){run(160);board();}

        go(25,-59,.5);go(79,-59,.5);go(c.goalX,c.goalZ,2.6);board();
        drive(false,9,78,-8,68,-4,-42,-4);c.act();next();
        state("officer");
        c.act();run(35);state("assigned");
        for(int i=0;i<12&&!c.completed;i++){c.act();run(35);}
        next();state("follow");
        board();go(6,-145,.4);go(-32,-145,.4);go(-32,-247,.5);
        go(-2,-248,.5);
        for(int j=0;j<900&&hypot(p().x-c.goalX,p().z-c.goalZ)>16;j++)run(5);state("high");
        c.act();if(c.follow!=5)throw new AssertionError(c.notice);
        go(c.goalX,c.goalZ,6);
        if(!c.completed)c.act();
        next();
        for(int j=0;j<6&&!c.completed;j++){c.act();run(25);}
        next();state("service");

        // Kit can be across town after working independently during patrol.
        // Follow the east road back to the garage instead of cutting a block.
        if(p().x>58&&p().z< -20)drive(false,6,78,-37,78,-9,68,-2,-9,-1);
        else drive(false,5,-9,-1);
        c.act();run(3610);state("service complete");

        go(-12,0,.3);go(c.goalX,c.goalZ,4.9);
        c.act();state("talk");
        go(c.cars[0].x,c.cars[0].z,2.1);board();next();
        drive(true,5,5,0);
        drive(false,10,0,-10,0,-40,0,-250);
        c.act();next();
        c.role(26);state("return");
        go(0,9,2);c.act();state("final");
        collect();if(c.completedMask!=4095)throw new AssertionError(c.task());
        System.out.println("All twelve complete • score "+c.score+" • late mask "+c.lateMask);
    }
    public static void main(String[] args)throws Exception{
        Trip trip=new Trip();
        if(args.length==0){trip.play();return;}
        try(java.io.PrintStream out=new java.io.PrintStream(args[0],"UTF-8")){
            trip.records=out;trip.play();
        }
    }
}
