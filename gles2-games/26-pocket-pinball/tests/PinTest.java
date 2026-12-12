package com.ksu.phonegames.pocket_pinball;
import java.io.*;
import java.util.Random;

public class PinTest {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    static int[] side={0,1,0,0,1};
    static void bounds(Pin g){
        check(g.x>=29.99&&g.x<=330.01&&g.y>=89.99&&g.y<=545.01,"outside "+g.x+" "+g.y);
        check(g.vx*g.vx+g.vy*g.vy<=830*830+.001,"overspeed");
    }
    static void catchBall(Pin g,int wait){
        for(int n=0;n<9000 && g.state==Pin.LIVE;n++){
            if(n>=wait)g.held[side[g.stage]]=true;
            g.step();
            bounds(g);
        }
    }
    static void play(int stage,int delay,boolean ring)throws Exception{
        Pin g=new Pin(stage,false);
        check(g.launch(),"launch");
        catchBall(g,delay);
        check(g.state==Pin.LOCK,"first catch "+stage);
        if(ring){
            check(g.shoot(g.table().x[3],g.table().y[3]),"aim");
            catchBall(g,delay);
            check(g.gold,"gold "+stage);
            return;
        }
        for(int n=0;n<5 && g.state==Pin.LOCK;n++){
            check(!g.shoot(g.x,g.y+10),"backward launch");
            int i=Integer.numberOfTrailingZeros(~g.lit);
            check(g.shoot(g.table().x[i],g.table().y[i]),"magnet");
            catchBall(g,delay);
        }
        check(g.state==Pin.WON&&g.shots>=2&&g.balls==3,"board "+stage+" delay "+delay);
        int score=g.score;
        for(int n=0;n<120;n++)g.step();
        check(g.score==score&&!g.launch(),"frozen end");
    }
    public static void main(String[] args)throws Exception{
        Random rng=new Random(26);
        for(int stage=0;stage<5;stage++){
            for(int delay=32;delay<=88;delay++)play(stage,delay,false);
            play(stage,65,true);
            Pin g=new Pin(stage,false);
            for(int k=0;k<3;k++){
                check(g.launch(),"feed");
                catchBall(g,10000);
                check(g.balls==2-k&&g.state==(k==2?Pin.LOST:Pin.READY),"drain "+stage);
            }
            for(int k=0;k<160;k++){
                g=new Pin(stage,false);
                g.launch();
                for(int n=0;n<9000&&g.state==Pin.LIVE;n++){
                    if(n%28==0)g.held[rng.nextInt(2)]=rng.nextBoolean();
                    g.step();
                    bounds(g);
                }
                check(g.state!=Pin.LIVE,"stranded");
            }
            System.out.println("Table "+(stage+1)+" cleared over 57 hold delays, gold and drains verified");
        }
        Pin g=new Pin(0,true);
        for(int k=0;k<5;k++){
            g.launch();
            catchBall(g,10000);
            check(g.balls==3&&g.state==Pin.READY,"practice");
        }
        g.launch();
        g.held[0]=g.held[1]=true;
        for(int n=0;n<30;n++)g.step();
        g.held[0]=false;
        for(int n=0;n<35;n++)g.step();
        check(g.tilt[0]==0&&g.tilt[1]==1,"independent bats");
        g.clear();
        catchBall(g,40);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        new ObjectOutputStream(out).writeObject(g);
        Pin saved=(Pin)new ObjectInputStream(new ByteArrayInputStream(out.toByteArray())).readObject();
        check(saved.x==g.x&&saved.state==Pin.LOCK&&saved.score==g.score,"restore");
        g=new Pin(0,false);
        g.launch();
        g.x=120;g.y=300;g.vx=-830;g.vy=0;
        for(int i=0;i<35;i++){g.step();bounds(g);}
        check(g.vx>0,"fast wall");
        g.x=139;g.y=198.7;g.vx=0;g.vy=-260;
        g.step();
        check(g.score==100&&g.vy>0,"first hit");
        g.y=198.7;g.vy=-260;
        g.step();
        check(g.score==100&&g.vy>0,"solid during cooldown");
        System.out.println("Independent flippers, restore, practice, 800 random runs, rail and cooldown passed");
    }
}
