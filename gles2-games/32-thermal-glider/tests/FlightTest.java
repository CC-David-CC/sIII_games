package com.ksu.phonegames.thermal_glider;
import java.util.Random;
class FlightTest {
    static void fly(int n,int seed) {
        Flight f = new Flight(n);
        Random rand = new Random(seed);
        int next=0;
        double stick=0,nose=0;
        for(int i=0;i<7300 && !f.done();i++){
            if(i==next) {
                next+=seed==0?12:10+rand.nextInt(8);
                stick=f.hintX/6.+(seed==0?0:(rand.nextDouble()-.5)*.15);
                nose=f.hintY/6.+(seed==0?0:(rand.nextDouble()-.5)*.15);
            }
            f.step(stick,nose);
        }
        require(f.won && f.passed==f.route().gates.length && f.score>0 && f.score<=1000,
                "flight "+n+" seed "+seed+" "+f.failure);
        if(seed==0) System.out.printf("flight %d seed %d %.1fs gates %d position %.1f %.1f %.1f score %d %s%n",n,seed,f.elapsed,f.passed,f.x,f.y,f.z,f.score,f.failure);
    }
    static void require(boolean value,String reason) {
        if (!value) throw new AssertionError(reason);
    }

    static void gates() {
        Flight f=new Flight(0);
        Route.Gate g=new Route.Gate(0,10,0,0);
        f.y=10;
        f.z=0;
        require(f.crossing(g,0,10,1)==0,"endpoint");
        require(f.crossing(g,0,10,-1)<0,"reverse");
        f.x=3.2;
        require(f.crossing(g,3.2,10,1)<0,"wing overlaps marker");
        f.x=2;
        require(f.crossing(g,2,10,1)>0,"legal offset");
        f.yaw=1.1;
        require(f.crossing(g,2,10,1)<0,"diagonal wing overlap");
        f.z=.1;
        require(f.crossing(g,-2,10,.1)<0,"parallel");
    }

    static void landings() {
        for(int i=0;i<7;i++) {
            Flight f=new Flight(3);
            Route r=f.route();
            f.passed=r.gates.length;
            f.z=r.stripZ-10;
            f.x=r.stripX;
            switch(i) {
                case 1: f.z=r.stripZ+1; break;
                case 2: f.z=r.stripZ-38; break;
                case 3: f.vertical=-2; break;
                case 4: f.yaw=Math.PI; break;
                case 5: f.passed--; break;
                case 6: f.bank=.6; break;
            }
            f.land();
            require(f.done() && f.won==(i==0),"landing case "+i);
        }
    }

    public static void main(String[] args){
        Flight f=new Flight(1);
        for(int i=0;i<60;i++) f.step(0,1);
        require(f.y<8 && f.vertical<0,"climb outside lift");
        gates();
        landings();
        for(int i=0;i<Route.ALL.length;i++)for(int s=0;s<41;s++)fly(i,s);
    }
}
