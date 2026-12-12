package com.ksu.phonegames.brick_breaker;
import java.util.Random;
public class ReturnTime {
    public static void main(String[] a){
        for(int level=0;level<5;level++){
            int num=0, success=0;
            Random random=new Random(657);
            for(int i=0;i<500;i++){
                Wall w=new Wall(level,false);
                w.drag(random.nextInt(360));w.launch();
                int ticks=0;
                boolean handled=false;
                for(int j=0;j<60*180 && w.state<2;j++){
                    double target=w.landing();
                    if(target>=0){
                        if(!handled){
                            ticks++;
                            if(ticks==18){
                                handled=true;
                                w.drag(target+random.nextGaussian()*15);
                            }
                        }
                    }else{ticks=0;handled=false;}
                    w.step(1./60);
                    if((w.events&Wall.RETURN)!=0){
                        num++;
                    }
                    w.events=0;
                    if(w.state==0)w.launch();
                }
                if(w.state==2)success++;
            }
            if(success<490)throw new AssertionError();
            System.out.printf("%d %d/500 wins %d returns%n",level+1,success,num);
        }
    }
}
