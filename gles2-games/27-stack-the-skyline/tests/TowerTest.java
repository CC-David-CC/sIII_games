package com.ksu.phonegames.stack_skyline;
import java.util.Random;
public final class TowerTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        Random r=new Random(132);
        for(int l=0;l<5;l++){
            int wins=0;
            for(int trial=0;trial<1000;trial++){
                Tower t=new Tower(l,false);
                t.place();
                check(t.n==0);
                while(!t.won() && !t.lost){
                    double center=Math.PI*.5/(l==0?1.18:l==2 && t.n%2==1?1.68:1.42);
                    t.update(center+.24*(r.nextDouble()-.5));
                    t.place();
                    check(t.w[t.n]>0 && t.d[t.n]>0 && t.w[t.n]<=4 && t.d[t.n]<=4);
                }
                if(t.won())wins++;
            }
            System.out.println(l+" wins at ±120ms "+wins);
            check(wins>900);
        }
        Tower t=new Tower(0,false);
        t.update(.2);
        t.place();
        check(t.lost);
        t=new Tower(0,false);
        t.update(Math.acos(2/4.6)/1.18);
        t.place();
        check(Math.abs(t.w[1]-2)<1e-7 && t.d[1]==4);
        for(int i=0;i<3;i++){t.update(Math.PI*.5/1.18);t.place();}
        check(Math.abs(t.w[4]-2.65)<1e-7);
    }
}
