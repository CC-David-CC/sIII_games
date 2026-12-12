package com.ksu.phonegames.garden_defense;

import java.io.*;
import java.util.Random;
public class GardenTest {
    static void check(boolean v){if(!v)throw new AssertionError();}
    static Garden restore(Garden g) throws Exception {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        new ObjectOutputStream(bytes).writeObject(g);
        return (Garden)new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray())).readObject();
    }
    static void testPlots(Garden g){
        for(int i=0;i<g.plots.length;i++){
            Garden.Plot p=g.plots[i];
            for(int dx=-16;dx<=16;dx++)for(int dy=-16;dy<=16;dy++)check(g.spot(p.x+dx,p.y+dy)==i);
            for(Garden.Path path:g.trails){
                Garden.Bug b=new Garden.Bug();
                for(b.d=0;b.d<=path.total;b.d++){
                    path.position(b);
                    check(Math.hypot(b.x-p.x,b.y-p.y)>=46);
                }
            }
        }
        check(g.buy(0,2) && !g.buy(1,2) && !g.buy(0,1));
        check(g.buy(0,2) && g.water==0 && !g.buy(0,2));
        check(g.refund(0) && !g.refund(0) && g.water==25);
    }
    static void testTarget(int type){
        Garden g=new Garden(0);
        Garden.Plot p=g.plots[0];
        check(g.buy(0,type));
        Garden.Bug a=g.bugs[0],b=g.bugs[1];
        a.hp=b.hp=10;a.d=1;b.d=2;
        a.x=p.x;b.x=p.x+p.range();
        a.y=b.y=p.y;
        check(g.target(p)==b);
        b.x+=.01;
        check(g.target(p)==a);
        g.start();
        int previous=-1000,hits=0;
        while(g.state==Garden.RUN){
            g.advance(1./60);
            if(p.flash==8){
                check(g.elapsed-previous>=Garden.COOL[type]);
                check(Math.hypot(p.x-p.tx,p.y-p.ty)<=p.range());
                previous=g.elapsed;
                hits++;
            }
        }
        check(hits>1);
    }
    public static void main(String[]args)throws Exception{
        testTarget(1);testTarget(2);
        String[][] plans={
            {"0F6F 7L 0F 3F","1L6F 3F 5F 2F"},
            {"6L3F 4F 4F 1F","7F3F 0F 2F 1F"},
            {"3F1L 0F 3F 1L","1L2F 1L 6F 5F"}
        };
        for(int level=0;level<3;level++)for(String plan:plans[level]){
            Garden g=new Garden(level);
            testPlots(g);
            g.start();
            int vault=3;
            while(g.state==Garden.RUN){
                g.advance(1./60);
                check(vault-g.vault>=0 && vault-g.vault<=1);
                vault=g.vault;
            }
            check(g.state==Garden.LOST && g.vault==0);
            g.retry();
            check(g.vault==3 && g.water==25 && g.wave==0);
            for(String round:plan.split(" ")){
                for(int j=0;j<round.length();j+=2)
                    check(g.buy(round.charAt(j)-'0',round.charAt(j+1)=='F'?1:2));
                g.start();
                check(!g.refund(0));
                g.advance(1.125);
                Garden copy=restore(g);
                while(g.state==Garden.RUN)g.advance(.017);
                while(copy.state==Garden.RUN)copy.advance(.145);
                check(g.vault==3 && g.vault==copy.vault && g.state==copy.state && g.elapsed==copy.elapsed);
            }
            check(g.state==Garden.WON);
            System.out.println(Garden.NAMES[level]+" perfect with "+plan);
        }
        Random r=new Random(21);
        for(int j=0;j<300;j++){
            Garden g=new Garden(j%3);
            for(int w=0;w<4;w++){
                for(int i=0;i<40;i++)g.buy(r.nextInt(g.plots.length),1+r.nextInt(2));
                g.start();
                for(int f=0;f<1000 && g.state==Garden.RUN;f++){
                    if(f==45)check(g.rain() && !g.rain());
                    g.advance(.05);
                }
                check(g.state!=Garden.RUN && g.water>=0 && g.vault>=0);
                if(g.state==Garden.LOST)break;
                check(g.state==(w==3?Garden.WON:Garden.BUILD));
            }
        }
        System.out.println("300 randomized defenses finished");
    }
}
