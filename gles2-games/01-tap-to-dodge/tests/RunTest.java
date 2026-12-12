package com.ksu.phonegames.tap_to_dodge;

class RunTest {
    static void check(boolean condition) {
        if(!condition) throw new AssertionError();
    }
    static void ride(int route,boolean practice,int seed) {
        Run r=new Run(route,practice,seed);
        int goal=route==3 ? 400 : r.target;
        while(!r.done() && r.score<goal) {
            Run.Obstacle b=r.queue[0];
            if(b.lane==r.lane) {
                check(b.entry()-r.time>=.4899);
                r.step(.42);
                r.tap();
            }
            check(Math.abs(b.x(b.entry())-(b.lane==0?103:257))<.001);
            int before=r.score;
            r.step(b.exit()-r.time+.000001);
            check(!r.crashed && r.score==before+1);
        }
        check(r.score==goal && (route==3 || r.won));
    }
    public static void main(String[] args) {
        for(int route=0;route<4;route++) {
            for(int seed=0;seed<50;seed++){
                ride(route,true,seed);
                ride(route,false,seed);
            }
        }
        Run r=new Run(0,false,0);
        r.step(10);
        check(r.crashed && r.score==0);
        r=new Run(0,false,0);
        r.tap();
        r.step(r.queue[0].exit()-.001);
        check(r.score==0);
        r.tap();
        check(r.crashed && r.score==0);
        System.out.println("All routes, practice, 40000 endless obstacles and edge tests passed");
    }
}
