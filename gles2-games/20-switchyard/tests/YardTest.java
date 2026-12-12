package com.ksu.phonegames.switchyard;
import java.util.Random;
public class YardTest{
    static final int[][] TIMES={
        {1100,6000,9700,16100},
        {2700,5000,9900,12400},
        {2600,4200,7800,9900,14200},
        {900,2900,6500,8300,14600,16500,18400},
        {850,5700,7100,9300,12900,14200,18900,20300,21900}
    };
    static final String[] KEYS={"1122","2112","21122","1331213","131221312"};
    static final Random rng=new Random(20);
    static void require(boolean b){if(!b)throw new AssertionError();}
    static void run(int i,boolean slow,double jitter){
        Yard y=new Yard(i,slow);
        y.start();
        double prev=0;
        for(int j=0;j<TIMES[i].length;j++){
            double t=TIMES[i][j]/1000.0+jitter*(rng.nextDouble()*2-1);
            y.advance((t-prev)/(slow?.6:1));
            prev=t;
            if(!y.flip(KEYS[i].charAt(j)-'0'))throw new AssertionError(i+" tap "+j+" at "+t);
        }
        y.advance(30);
        require(y.state==Yard.CLEAR && y.delivered==y.cars.length && y.flips==y.par());
    }
    public static void main(String[] args){
        for(int i=0;i<5;i++){
            run(i,false,0);
            for(int j=0;j<1000;j++)run(i,false,.5);
            for(int j=0;j<100;j++)run(i,true,.5);
            System.out.println("Shift "+(i+1)+" passed 1101 routes");
        }
        Yard y=new Yard(0,false);
        y.start();
        y.advance(2.25);
        require(y.flip(1));
        y.advance(.03);
        require(!y.flip(1) && y.branch[1]);
        y.advance(.85);
        require(y.cars[0].to==4 && !y.flip(1));
        y.advance(.5);
        require(y.flip(1));
        y.advance(7);
        require(y.delivered==1);
        y=new Yard(0,false);
        y.start();y.advance(16);
        require(y.state==Yard.WRONG && y.failedTrack==6);
        y=new Yard(2,false);
        y.flip(1);y.start();y.advance(8);
        require(y.state==Yard.CRASH && y.failedTrack==4);
        y=new Yard(1,false,"11",.2);
        y.start();y.advance(1);
        require(y.state==Yard.CRASH && y.failedTrack==1);
        System.out.println("Turnout lock, wrong depot, branch and entry conflicts passed");
    }
}
