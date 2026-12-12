package com.ksu.phonegames.river_crossing;
import java.util.Random;

public class CrossingTest {
    static final String[] ROUTES={"UUUUUUUU","UUUUUUUUL","UUUUUUUUR","UUUUUUUUL","UUURRUUUUU"};
    static final String[] BONUS={"UUURLUUUUU","UUULUUUUU","UUURRUUUUUL","UUUUUULLRUU","UUURRUUUUU"};
    static final Random rng=new Random(157);
    private static void check(boolean b){if(!b)throw new AssertionError();}
    private static boolean route(int i,boolean practice,double error,boolean bonus){
        Crossing c=new Crossing(i,practice);
        String steps=bonus?BONUS[i]:ROUTES[i];
        double last=0;
        for(int j=0;j<steps.length();j++){
            double now=j*.8/c.scale;
            if(bonus){
                if(i==0 && j>=5)now+=3.2;
                if(i==0 && j>=7)now+=3;
                if(i==1 && j>=4)now+=3.05;
                if(i==2 && j>=5)now+=.15;
                if(i==3 && j>=9)now+=.90;
            }
            if(j!=0)now+=error*(rng.nextDouble()*2-1);
            c.advance(now-last);last=now;
            if(!c.hop("URDL".indexOf(steps.charAt(j))))return false;
        }
        c.advance(.4);
        return c.state==Crossing.WON && c.losses==0 && (!bonus || c.collected);
    }
    // Sample the visual hint across every lane and tile. A green indicator
    // must always permit the advertised landing and decision interval.
    static void forecasts(int i,boolean practice){
        Crossing c=new Crossing(i,practice);
        check(c.open(Crossing.UP));
        for(int r=1;r<=8;r++){
            Crossing.Lane lane=c.lane(r);
            if(lane==null)continue;
            c.row=r-1;
            for(int col=0;col<9;col++){
                c.x=col+.5;
                int openings=0;
                for(int phase=0;phase<500;phase++){
                    c.t=phase*.025;
                    if(!c.open(Crossing.UP))continue;
                    openings++;
                    for(int tick=0;tick<=(lane.river?36:114);tick++){
                        double arrival=c.t+(Crossing.HOP+tick*Crossing.STEP)*c.scale;
                        check(lane.supports(c.x,arrival));
                    }
                }
                check(openings>0);
            }
        }
    }
    public static void main(String[] args){
        for(int i=0;i<5;i++){
            forecasts(i,false);forecasts(i,true);
            check(route(i,false,0,true));
            check(route(i,false,0,false));
            for(double jitter:new double[]{.1,.15,.2}){
                int wins=0;
                for(int n=0;n<1000;n++){
                    if(route(i,false,jitter,false))wins++;
                    if(jitter==.2)check(route(i,true,jitter,false));
                }
                System.out.printf("Course %d +/- %d ms  %d/1000%n",i+1,(int)(jitter*1000),wins);
                check(wins>=(jitter==.1?990:jitter==.15?950:800));
            }
            for(Crossing.Lane l:Crossing.MAP[i])if(l!=null){
                double length=l.river?2*(l.half-.16):l.spacing-2*(l.half+Crossing.RADIUS);
                check(length/Math.abs(l.speed)>1.8);
                for(int col=0;col<9;col++)for(int tick=0;tick<1000;tick++){
                    double t=tick/40.0,dist=Double.POSITIVE_INFINITY;
                    for(double x=l.first(t);x<=9+l.spacing;x+=l.spacing)
                        dist=Math.min(dist,Math.abs(x-col-.5));
                    check(Math.abs(l.distance(col+.5,t)-dist)<1e-8);
                }
            }
        }
        Crossing c=new Crossing(0,false);
        check(!c.hop(2) && c.hop(0) && !c.hop(0));
        c.advance(.8);check(c.hop(0));
        c.advance(.2);check(c.riding());
        double x=c.x;
        c.advance(1);check(Math.abs(c.x-x-.45)<1e-6);
        int col=c.col();check(c.hop(0));
        c.advance(.2);check(!c.riding() && c.col()==col);
        x=c.x;c.advance(8);check(c.x==x);
        c=new Crossing(0,false);
        c.hop(0);c.advance(5);c.hop(0);c.advance(.2);
        check(c.cause==Crossing.WATER && c.lives==2 && !c.hop(0));
        c.advance(1.4);check(c.row==1 && c.bank==1);
        c=new Crossing(4,false);
        c.hop(0);c.advance(3.6);check(c.cause==Crossing.DRIFT && c.lives==2);
        for(boolean practice:new boolean[]{false,true}){
            c=new Crossing(1,practice);
            for(int j=0;j<3;j++){
                check(c.hop(0));
                c.advance(7);
                check(c.cause==Crossing.CAR && c.losses==j+1);
            }
            check(c.state==(practice?Crossing.PLAY:Crossing.LOST));
        }
        System.out.println("Bonus routes, moving geometry, drift, bank transfer and losses passed.");
    }
}
