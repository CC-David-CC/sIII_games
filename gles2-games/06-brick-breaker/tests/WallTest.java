package com.ksu.phonegames.brick_breaker;
import java.util.Random;
public class WallTest {
    static void check(boolean v){if(!v)throw new AssertionError();}
    static Wall launch(){
        Wall b=new Wall(0,false);
        b.launch();
        return b;
    }
    public static void main(String[] args){
        Wall w=launch();
        w.x=181;w.vx=0;w.vy=-5000;
        w.step(.064);
        check(w.left==23 && !w.alive[20] && w.vy>0 && w.alive[19]);
        w.drag(340);w.step(.1);
        check(w.lives==2 && w.state==0 && !w.alive[20]);
        w.drag(201);w.launch();w.step(.89);
        check(!w.alive[12] && w.left==22);
        w=launch();w.y=505;w.vy=300;w.vx=0;w.step(.2);
        check(w.lives==2);
        // Isolate a side test with the initial gap beside a pillar.
        w=new Wall(3,false);w.launch();w.x=82;w.y=193;w.vx=-500;w.vy=12;
        w.step(.06);check(w.vx>0 && !w.alive[16]);
        w=launch();w.x=100;w.y=116-20;w.vx=100;w.vy=100;
        w.step(.22);check(w.left==23 && w.vy<0);
        Random r=new Random(6);
        for(int stage=0;stage<5;stage++){
            double max=0;
            for(int seed=0;seed<300;seed++){
                w=new Wall(stage,seed%2==1);
                w.drag(r.nextDouble()*360);w.launch();
                double time=0;
                boolean moved=false;
                while(w.state==1 && time<300){
                    double target=w.landing();
                    if(!moved && target>=0 && w.y>290){
                        w.drag(target+r.nextDouble()*44-22);moved=true;
                    }
                    if(w.vy<0)moved=false;
                    double dt=.005+r.nextDouble()*.071;
                    time+=dt;
                    w.step(dt);
                    check(w.x>=11.999 && w.x<=348.001 && w.y>=81.999);
                    check(Math.abs(Math.hypot(w.vx,w.vy)-w.speed)<.001);
                }
                check(w.state==2 && w.left==0);
                int score=w.score;
                w.step(90);
                check(w.state==2 && w.score==score);
                max=Math.max(max,time);
            }
            System.out.println("Wall "+(stage+1)+" longest "+Math.round(max)+" s");
        }
    }
}
