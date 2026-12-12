package com.ksu.phonegames.otter_rapids;

import java.io.*;
import java.util.Random;

public class RiverTest{
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static River copy(River r)throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        new ObjectOutputStream(bytes).writeObject(r);
        return (River)new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray())).readObject();
    }
    public static void main(String[] args)throws Exception{
        check(River.lean(0,0)==180 && River.lean(-2,0)>180 && River.lean(2,0)<180);
        check(River.lean(2.1,2)==180 && River.lean(4,-1)==River.LEFT);
        River wait=new River(0,true);
        wait.steer(40);wait.advance(90);
        check(wait.waiting && wait.state==River.PLAY && wait.x==River.LEFT);
        River resume=copy(wait);
        resume.steer(180);resume.advance(.6);
        check(resume.ducks==1 && !resume.waiting);
        River loss=new River(0,false);
        loss.steer(68);loss.advance(30);
        check(loss.state==River.RETRY && loss.ducks<loss.needed);
        River wet=new River(5,false);
        for(River.Row row:wet.rows){
            if(wet.state==River.RETRY)break;
            wet.steer(row.foam.length>0?row.foam[0]:180);
            wet.advance(row.time+.2-wet.time);
        }
        check(wet.state==River.RETRY && wet.hearts==0 && wet.splashes==3);
        Random random=new Random(35);
        for(int n=0;n<6;n++){
            int wins=0,all=0;
            for(int i=0;i<=100;i++){
                River r=new River(n,i==0);
                int next=0;
                double when=0;
                while(r.state<2 && r.time<45){
                    if(next<r.rows.length && r.time>=when){
                        River.Row row=r.rows[next++];
                        int error=i<=1?0:random.nextInt(29)-14;
                        r.steer(River.lane(row.lane)+error);
                        when=row.time+r.period*.41+(i<=1?0:random.nextDouble()*.36-.18);
                    }
                    r.advance(.01+random.nextDouble()*.04);
                    check(r.x>=River.LEFT && r.x<=River.RIGHT);
                    if(r.waiting)throw new AssertionError("gentle route stalled");
                }
                if(i<=1)check(r.state==River.HOME && r.ducks==r.total && r.stars==3 && r.hearts==3);
                if(r.state==River.HOME)wins++;
                if(r.ducks==r.total && r.stars==3 && r.hearts==3)all++;
            }
            System.out.println(n+" home "+wins+"/101 perfect "+all);
            check(wins>95);
        }
    }
}
