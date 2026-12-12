package com.ksu.phonegames.tinker_treehouse;

import java.util.Random;
import java.io.*;

public class WorkshopTest {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    static Workshop restore(Workshop g)throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        new ObjectOutputStream(out).writeObject(g);
        return (Workshop)new ObjectInputStream(new ByteArrayInputStream(out.toByteArray())).readObject();
    }
    static void finish(Workshop g){
        g.go();
        check(!g.tap(12)&&!g.undo(),"editing a live machine");
        while(g.state==Workshop.RUN){
            int active=g.front;
            g.advance();
            check((active&g.front)==0&&g.wave<=25,"stuck in a loop");
        }
    }
    static Workshop build(int stage,int... recipe){
        Workshop g=new Workshop(stage);
        for(int i=0;i<recipe.length;i+=2){
            int tile=recipe[i],part=recipe[i+1];
            check(g.select(part/4),"tool");
            for(int n=0;n<=(part&3);n++)check(g.tap(tile),"placement "+stage+" tile "+tile);
        }
        finish(g);
        check(g.state==Workshop.WON,"alternative");
        return g;
    }
    public static void main(String[] args)throws Exception{
        Random rng=new Random(39);
        for(int i=0;i<Workshop.PLANS.length;i++){
            Workshop g=new Workshop(i);
            check(!g.tap(-1)&&!g.tap(25)&&!g.tap(g.plan().start),"fixed");
            finish(g);
            check(g.state==Workshop.STOPPED&&g.stuck!=0,"failure");
            g.hint=true;
            for(int n=0;n<90;n++){
                int suggestion=g.suggestion();
                if(suggestion<0)break;
                check(g.select(suggestion%16/4)&&g.tap(suggestion/16),"hint "+i+" "+suggestion);
            }
            check(g.undo(),"undo");
            int s=g.suggestion();
            check(g.select(s%16/4)&&g.tap(s/16),"repair");
            g.go();g.advance();
            g=restore(g);
            finish(g);
            check(g.star(),"solution "+i+" lit "+g.lit);
            System.out.println(g.plan().name+" parts "+g.count()+" beats "+g.wave+" houses "+Integer.bitCount(g.lit));
            Workshop copy=new Workshop(i);
            check(copy.load(g.layout())&&!copy.load("oops"),"layout");
            finish(copy);
            check(copy.star(),"replay");
            for(int n=0;n<200;n++){
                g=new Workshop(i);
                for(int m=0;m<40;m++){
                    if(g.select(1+rng.nextInt(4)))g.tap(rng.nextInt(25));
                    for(int j=1;j<=3;j++)check(g.left(j)>=0,"stock");
                }
                finish(g);
                if(g.state==Workshop.WON)continue;
                g.hint=true;
                for(int m=0;m<100 && g.suggestion()>=0;m++){
                    int h=g.suggestion(),piece=h%16;
                    check(g.select(piece==0?4:piece/4)&&g.tap(h/16),"recovery "+i+" "+h);
                }
                finish(g);
                check(g.star(),"hints after random play "+i);
            }
        }
        Workshop loop=new Workshop(10);
        loop.select(1);loop.tap(11);loop.tap(11);loop.tap(11);finish(loop);
        check(loop.wave==2&&loop.stopReason()==Workshop.REPEATED,"loop ends");
        Workshop test=new Workshop(2);
        finish(test);
        check(test.stopReason()==Workshop.EMPTY,"missing part");
        test.select(Workshop.SPRING);test.tap(11);test.tap(11);test.tap(11);finish(test);
        check(test.stopReason()==Workshop.EDGE,"jump off board");
        test=new Workshop(1);
        test.tap(16);finish(test);
        check(test.stopReason()==Workshop.ROCK,"rock");
        test=new Workshop(4);
        test.select(Workshop.ROLL);
        test.tap(11);test.tap(12);test.tap(13);finish(test);
        check(test.stuck==0&&test.lit!=0&&test.stopReason()==Workshop.MORE_HOMES,"unlit house");
        check(!build(3,21,4,22,4,23,11).star(),"optional detour");
        build(4,11,4,12,4,13,12,18,6);
        build(10,11,4,12,12,13,15,8,7,3,4,17,5,22,4,23,4);
        System.out.println("Alternate machines, loop, restoration and 2200 randomized builds passed");
    }
}
