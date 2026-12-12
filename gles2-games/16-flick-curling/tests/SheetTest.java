package com.ksu.phonegames.flick_curling;

import java.util.Random;
public class SheetTest{
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static void settle(Sheet s,double frame){
        check(s.deliver() && !s.deliver());
        for(int i=0;i<1000 && s.state==Sheet.MOVING;i++)s.step(frame);
        check(s.state!=Sheet.MOVING);
        for(Sheet.Stone a:s.stones)if(a.active){
            check(a.y+Sheet.R<=Sheet.HOG && a.x-Sheet.R>Sheet.LEFT && a.x+Sheet.R<Sheet.RIGHT && a.y-Sheet.R>Sheet.TOP);
            for(Sheet.Stone b:s.stones)if(a!=b && b.active)check(Math.hypot(a.x-b.x,a.y-b.y)>2*Sheet.R-.02);
        }
    }
    public static void main(String[]args){
        int[][] shots={{0,0,103},{1,0,103},{0,0,135},{0,0,94},{-1,36,103},{0,0,136}};
        for(int i=0;i<6;i++){
            int[] r=shots[i];
            int count=0;
            for(int dx=-8;dx<=8;dx++)for(int dy=-8;dy<=8;dy++){
                Sheet s=new Sheet(i);
                s.curve=r[0];s.aim(r[1]+dx,r[2]+dy);
                settle(s,.05);
                if(dx==0 && dy==0)check(s.passed);
                if(s.passed)count++;
            }
            System.out.println("Lesson "+(i+1)+": "+count+" / 289");
        }
        for(int curve=-1;curve<2;curve++)for(int dx=-50;dx<=50;dx+=5){
            Sheet s=new Sheet(-1);
            s.curve=curve;
            s.aim(dx,103);
            double x=s.pointX(1),y=s.pointY(1);
            settle(s,.017);
            check(Math.hypot(s.stones[0].x-x,s.stones[0].y-y)<.00001);
        }
        Sheet match=new Sheet(-1);
        match.aim(0,-100);
        check(!match.deliver());
        for(int j=0;j<6;j++){
            match.aim(0,19);settle(match,.033);
        }
        check(match.winner==-1 && match.state==Sheet.RESULT);
        match.nextEnd();
        check(match.actor==1);
        match.stones[0].place(0,140,189);match.stones[1].place(1,220,189);
        match.scoreEnd();check(match.winner==-1);
        match.stones[1].place(1,210,189);
        match.scoreEnd();check(match.winner==1);
        Random rng=new Random(16);
        for(int i=0;i<300;i++){
            Sheet s=new Sheet(-1);
            for(int end=0;end<3;end++){
                for(int shot=0;shot<6;shot++){
                    s.curve=rng.nextInt(3)-1;
                    s.aim(rng.nextInt(100)-50,55+rng.nextInt(106));
                    settle(s,.01+rng.nextDouble()*.065);
                }
                check(s.state==Sheet.RESULT && s.throwsUsed==6 && s.end==end);
                s.nextEnd();
            }
        }
        System.out.println("300 matches and 5400 stones passed");
    }
}
