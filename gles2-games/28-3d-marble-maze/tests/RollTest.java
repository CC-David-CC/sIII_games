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
        for(double angle:new double[]{0,.65,1.52}){
            Roll.Neutral neutral=new Roll.Neutral();
            double y=9.81*Math.sin(angle),z=9.81*Math.cos(angle);
            neutral.add(Double.NaN,y,z);
            check(neutral.samples==0);
            for(int k=0;k<36;k++)neutral.add(k%2==0?1:-1,y,z);
            check(!neutral.ready() && neutral.vertical(2,7)==0);
            for(int k=0;k<18;k++)neutral.add(k%2==0?.07:-.07,y,z);
            check(neutral.ready() && neutral.horizontal(0)==0 && neutral.vertical(y,z)==0);
            for(int sign:new int[]{-1,1}){
                double d=angle+.2*sign;
                double x=neutral.horizontal(-1.95*sign);
                double v=neutral.vertical(9.81*Math.sin(d),9.81*Math.cos(d));
                check(sign*x>.7 && sign*v>.7 && Math.abs(x-v)<.002);
                Roll h=new Roll(3,false);h.tick(.3,x,0);
                check(sign*h.x>.1);
                Roll b=new Roll(0,false);b.x=0;b.z=2;b.tick(.3,0,v);
                check(sign*(b.z-2)>.1);
            }
            neutral.reset();
            check(!neutral.ready() && neutral.horizontal(-5)==0);
        }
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
