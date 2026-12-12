package com.ksu.phonegames.mini_golf_3d;

import java.io.*;
import java.util.Random;

class GreenTest{
    static final int[][] QUICK={
        {-91,92},{125,-109},{-46,-85},
        {-94,95},{95,110},{92,-130},
        {-84,25,-4,71},{60,43,-64,52},{-96,-154}
    };
    static final int[][] SAFE={
        {-36,37,-54,52},{0,52,86,8},{-12,-32,-37,-54},
        {-33,40,-67,53},{33,91,59,11},{-42,-26,2,-61},
        {-48,13,-33,9,-7,75},{35,13,31,36,-66,45},{-35,36,-32,15,-29,50}
    };
    static void check(boolean v){if(!v)throw new AssertionError();}
    static void launch(Green g,int dx,int dy){
        g.aim(180,494,180+dx,494+dy);
        check(g.putt() && !g.putt());
    }
    static void settle(Green g){
        for(int i=0;i<420 && g.state==Green.ROLL;i++){
            g.advance(.02);
            Green.Ball b=g.ball;
            check(Math.abs(b.x)<=5-Green.R+1e-7 && Math.abs(b.z)<=5-Green.R+1e-7);
            double[] walls=g.hole().walls;
            for(int j=0;j<walls.length;j+=4){
                double x=Math.max(walls[j],Math.min(walls[j+2],b.x));
                double z=Math.max(walls[j+1],Math.min(walls[j+3],b.z));
                check(Math.hypot(x-b.x,z-b.z)>=Green.R-1e-6);
            }
        }
        check(g.state!=Green.ROLL);
    }
    static boolean round(int n,int[] shots,int u,int v){
        Green g=new Green(n,false);
        for(int i=0;i<shots.length && g.state==Green.AIM;i+=2){
            launch(g,shots[i]+u,shots[i+1]+v);
            settle(g);
        }
        return g.state==Green.HOLED && g.total()==shots.length/2;
    }
    static Green copy(Green g)throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        new ObjectOutputStream(bytes).writeObject(g);
        return (Green)new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray())).readObject();
    }
    public static void main(String[]args)throws Exception{
        Random rng=new Random(29);
        for(int n=0;n<9;n++){
            Green g=new Green(n,false);
            g.aim(180,494,180,494);
            check(!g.putt());
            g.aim(18,100,100,100);
            check(!g.putt());
            for(int i=0;i<300;i++){
                double x=rng.nextDouble()*10-5,z=rng.nextDouble()*10-5;
                double h=g.hole().height(x,z);
                double[] v=new double[2];
                Green.unproject(Green.px(x,h,z),Green.py(h,z),g.hole(),v);
                check(Math.hypot(v[0]-x,v[1]-z)<1e-4);
            }
            for(int[] shots:new int[][]{QUICK[n],SAFE[n]}){
                int count=0;
                for(int u=-5;u<=5;u++)for(int v=-5;v<=5;v++)
                    if(round(n,shots,u,v))count++;
                check(round(n,shots,0,0) && QUICK[n].length<SAFE[n].length);
                System.out.println(n+" strokes "+shots.length/2+" margin "+count+"/121 center "+round(n,shots,0,0));
            }
            for(int i=0;i<200;i++){
                Green p=new Green(n,true);
                for(int k=0;k<4 && p.state==Green.AIM;k++){
                    int dx=rng.nextInt(300)-150,dy=rng.nextInt(265)-145;
                    launch(p,dx,Math.abs(dx)<8 && Math.abs(dy)<8?12:dy);
                    settle(p);
                }
            }
        }
        for(int i=0;i<3;i++){
            Green g=new Green(i*3,false);
            for(int n=0;n<3;n++){
                int[] shots=QUICK[i*3+n];
                for(int j=0;j<shots.length;j+=2){
                    launch(g,shots[j],shots[j+1]);
                    g.advance(.14);
                    g=copy(g);
                    settle(g);
                }
                check(g.state==Green.HOLED);
                g.next();
            }
            check(g.card() && g.total()<g.par());
        }
        Green g=new Green(0,false);
        check(g.canPull(77.5,369));
        g.aim(77.5,369,31.5,412);
        check(g.putt());settle(g);check(g.state==Green.AIM);
        g.reset();
        launch(g,-120,120);settle(g);check(g.ball.fast && g.state==Green.AIM);
        g.reset();
        for(int i=0;i<8;i++){launch(g,16,0);settle(g);}
        check(g.state==Green.OVER);
        g.reset();
        check(g.state==Green.AIM && g.strokes==0);
        System.out.println("Scorecards, failure, retry, projection, restoration and random shots passed");
    }
}
