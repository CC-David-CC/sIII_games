package com.ksu.phonegames.marble_maze;
import java.util.Random;
public class RollTest {
    static final String[] ROUTES={"RU","RuLUR","UrDRU","RUL","Rul","RULdr"};
    static void check(boolean v){if(!v)throw new AssertionError();}
    public static void main(String[] args){
        Random rnd=new Random(8);
        check(Roll.right(-2,0)>0 && Roll.right(2,0)<0);
        check(Roll.down(6,4)>0 && Roll.down(2,4)<0);
        check(Roll.right(.15,0)==0 && Roll.down(5,5.12)==0);
        for(int i=0;i<6;i++){
            int wins=0;
            for(int j=0;j<200;j++){
                Roll r=new Roll(i,false);
                for(char d:ROUTES[i].toCharArray()){
                    int dir="RDLU".indexOf(Character.toUpperCase(d));
                    double error=j==0?0:.20*(rnd.nextDouble()-.5);
                    double a=dir*Math.PI/2;
                    r.tick((Character.isUpperCase(d)?2.32:.914)+error,Math.cos(a),Math.sin(a));
                    r.tick(.96,0,0);
                    check(Math.abs(r.x)<=4.21 && Math.abs(r.z)<=4.21);
                    if(j==0)System.out.printf("%s %.2f %.2f falls=%d%n",d,r.x,r.z,r.falls);
                }
                if(r.won && r.falls==0)wins++;
            }
            System.out.println(i+" wins "+wins);check(wins>=185);
        }
    }
}
