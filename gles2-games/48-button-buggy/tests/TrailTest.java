package com.ksu.phonegames.button_buggy;

import java.io.*;

public class TrailTest {
    static void check(boolean v,String why){if(!v)throw new AssertionError(why);}
    static Trail restore(Trail t)throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        new ObjectOutputStream(out).writeObject(t);
        return (Trail)new ObjectInputStream(new ByteArrayInputStream(out.toByteArray())).readObject();
    }
    static void section(Trail t,boolean jump)throws Exception{
        int current=t.stage;
        if(jump)check(t.jump(),"arm");
        int i=0;
        while(t.state==Trail.DRIVE&&t.stage==current){
            t.advance(1./60);
            check(++i<800 && t.hop>=0 && Double.isFinite(t.pitch()),"bounded section");
            if(i==72){
                Trail clone=restore(t);clone.advance(.11);t.advance(.11);
                check(clone.x==t.x&&clone.hop==t.hop&&clone.trial()==t.trial(),"restore");
            }
        }
        if(jump)check((t.medals&(1<<current))!=0,"bonus "+t.trial());
    }
    public static void main(String[] args)throws Exception{
        for(int route=0;route<6;route++){
            int clean=0;
            for(int design=0;design<27;design++){
                Trail t=new Trail();t.build(route);
                t.fit(0,design%3);t.fit(1,(design/3)%3);t.fit(2,design/9);
                t.start();
                for(int j=0;j<3;j++){
                    int needed=Trail.ROUTES[route][j]%3;
                    check(!t.fit(j,needed),"locked mid-run");
                    boolean repair=t.parts[j]!=needed;
                    section(t,true);
                    check((t.state==Trail.PIT)==repair,"route="+route+" stage="+j+" build="+design+" gauge="+t.gauge());
                    if(repair){
                        check(!t.fit((j+1)%3,0),"wrong shelf");
                        check(t.fit(j,needed),"repair");
                        section(t,false);
                    }
                }
                check(t.state==Trail.HOME&&t.medals==7,"finish");
                if(t.repairs==0)clean++;
                t.build(route);
                t.start();
                for(int j=0;j<3;j++)section(t,false);
                check(t.state==Trail.HOME && t.repairs==0 && t.medals==0,"gentle drive");
            }
            check(clean==1,"unique clean build");
        }
        System.out.println("6 routes x 27 builds, field repairs, jumps, gentle drives, interrupted saves passed");
    }
}
