package com.ksu.phonegames.one_button_platformer;

import java.util.Random;
import java.io.*;

public class RunTest {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}

    static Run play(Run r,int ahead,Random rng,boolean extra){
        int intended=ahead;
        int settled=-1;
        int lastJump=-1000;
        int start=r.x;
        for(int tick=0;tick<3500 && r.state==Run.RUNNING;tick++){
            if(r.platform!=settled){
                settled=r.platform;
                intended=rng==null?ahead:rng.nextInt(56)-17;
            }
            if(r.current().kind==Run.JUMP && r.remaining()==intended && r.ready()){
                r.tap();
                lastJump=r.x;
            }
            if(extra && r.x-lastJump==24){
                double speed=r.vy;
                r.tap();
                check(r.vy==speed,"Extra lift");
            }
            r.step();
            if(r.grounded)check(r.feet==r.current().top && r.x+Run.HALF>=r.current().left
                && r.x-Run.HALF<=r.current().right,"Unlinked support");
        }
        check(r.state==Run.SAFE && r.platform==r.course().islands.length-1,
            "Missed level "+r.level+" x="+r.x+" ahead="+intended+" start="+start+" y="+r.feet);
        return r;
    }
    public static void main(String[]args)throws Exception{
        Random rng=new Random(137);
        for(int i=0;i<Run.COURSES.length;i++){
            for(int ahead=-18;ahead<=Run.CUE;ahead++)play(new Run(i,false),ahead,null,true);
            for(int random=0;random<800;random++)play(new Run(i,false),0,rng,false);
            Run r=play(new Run(i,false),Run.GUIDE,null,false);
            check(r.suns==r.course().available,"Suns "+i+" got "+r.suns);
            check(r.jumps+r.bounces==r.suns,"Launch count");
            System.out.println(r.course().name+" / "+r.jumps+" jumps / "+r.bounces+" flowers / "+r.suns+" suns");
            r.tap();r.step();
            check(r.state==Run.SAFE,"Results must freeze");
        }
        Run preview=new Run(0,true);
        while(preview.remaining()>Run.GUIDE)preview.step();
        int top=preview.current().top;
        preview.tap();
        for(int t=1;t<=120;t++){
            preview.step();
            check(Math.abs(preview.feet-top-Run.jumpHeight(t))<1e-6,"Practice guide drift at "+t);
        }
        Run r=new Run(0,false);
        while(r.remaining()>17)r.step();
        r.tap();
        for(int i=0;i<110;i++)r.step();
        r.tap();
        check(r.jumps==1 && r.buffer>0,"Buffer");
        for(int i=0;i<11;i++)r.step();
        check(r.jumps==2 && r.vy<0 && r.buffer==0,"Buffer replays after landing");
        r=new Run(0,false);
        while(r.grace==0)r.step();
        for(int i=0;i<Run.GRACE;i++)r.step();
        r.tap();
        check(r.jumps==0,"Expired edge grace");
        while(r.state==0)r.step();
        check(r.state==Run.MISSED,"Fall");
        r.retry();
        check(r.grounded && r.x==0 && r.buffer==0 && r.grace==0,"Retry clears");
        r=new Run(1,true);
        while(r.remaining()>17)r.step();
        r.tap();
        while(r.state==0)r.step();
        check(r.lastSafe==1 && r.suns==1,"Practice checkpoint");
        r.retry();
        check(r.x==r.current().left && r.mask==1,"Practice reload");
        for(int i=0;i<33;i++)r.step();
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        new ObjectOutputStream(bytes).writeObject(r);
        Run saved=(Run)new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray())).readObject();
        check(play(saved,17,null,false).suns==3,"Continue restored practice");
        System.out.println("5,142 normal timing runs, medals, landing buffer, edge grace, falls, retry, practice and restoration passed");
    }
}
