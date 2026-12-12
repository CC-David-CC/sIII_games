package com.ksu.phonegames.moon_bounce;

import java.io.*;
import java.util.Random;

class CircusTest{
    static void check(boolean value){if(!value)throw new AssertionError();}
    static Circus restore(Circus c)throws Exception{
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        new ObjectOutputStream(b).writeObject(c);
        return (Circus)new ObjectInputStream(new ByteArrayInputStream(b.toByteArray())).readObject();
    }
    public static void main(String[]args)throws Exception{
        // Swipe samples end at 5/6 of the drag. The finger lifts at the real endpoint.
        for(int n=0;n<6;n++){
            Circus c=new Circus(n,false);
            int from=122;
            for(int i=0;i<c.count();i++){
                if(i>0)c.advance(.39);
                int goal=c.target();
                for(int j=0;j<6;j++){
                    c.steer(from+(goal-from)*j/6.);
                    c.advance(.025);
                }
                if(n==0 && i==3)check(Math.abs(goal-c.dest-c.side*Circus.ARM)==34);
                c.release(goal);
                check(c.dest+c.side*Circus.ARM==goal);
                while(c.index==i && c.misses==0)c.advance(.0167);
                check(c.index==i+1 && c.misses==0);
                from=goal;
            }
            check(c.sweets==c.count()/2 && c.state==Circus.BOW);
        }
        Circus held=new Circus(0,false);
        held.steer(122);held.advance(2);
        held.release(122);
        check(held.side==1 && held.dest==180);
        held.steer(310);held.cancel();
        check(held.dest==held.center);
        Circus easy=new Circus(0,true);
        easy.steer(20);
        easy.advance(30);
        check(easy.hearts==3 && easy.misses>10 && easy.index==0);
        Circus resumed=restore(easy);
        resumed.steer(122);
        resumed.advance(2.5);
        check(resumed.index==1 && resumed.stars==1 && resumed.side==1);
        Circus lost=new Circus(0,false);
        lost.steer(25);lost.advance(10);
        check(lost.misses==3 && lost.hearts==0 && lost.index==0 && lost.state==Circus.RETRY);
        Random random=new Random(37);
        for(int n=0;n<6;n++){
            int wins=0;
            for(int k=0;k<102;k++){
                Circus c=new Circus(n,k==0);
                c.begin();
                for(int i=0;i<c.count();i++){
                    double delay=k<2?0:.45+random.nextDouble()*.45;
                    int error=k<2?0:random.nextInt(51)-25;
                    c.advance(delay);
                    c.steer(c.target()+error);
                    while(c.index==i && c.misses==0){
                        double x=c.airX(),y=c.feet();
                        check(x>20 && x<340 && y>=140 && y<=460);
                        check(c.center>=85 && c.center<=275);
                        c.advance(.008+random.nextDouble()*.047);
                    }
                    if(c.misses>0)break;
                }
                if(c.state==Circus.BOW && c.misses==0 && c.stars==c.totalStars())wins++;
                if(k<2)check(c.sweets==c.count()/2 && c.bestChain==c.count());
            }
            System.out.println(n+" clean finishes "+wins+" / 102");
            check(wins>=99);
        }
    }
}
