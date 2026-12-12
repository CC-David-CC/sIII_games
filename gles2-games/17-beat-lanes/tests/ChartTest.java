package com.ksu.phonegames.beat_lanes;

import java.util.Random;

public class ChartTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        Random r=new Random(1701);
        for(int level=0;level<8;level++){
            Chart empty=new Chart(level,0,0);
            empty.advance(empty.end);
            check(empty.misses==empty.times.length && !empty.passed());
            for(int mode=0;mode<=2;mode++){
                Chart score=new Chart(level,mode,0);
                int min=9999;
                for(int i=0;i<score.times.length;i++){
                    int t=score.times[i],l=score.lanes[i];
                    if(i>0){
                        int gap=t-score.times[i-1];
                        if(gap==0)check(score.lanes[i-1]<2 && l>=2);
                        else min=Math.min(min,gap);
                    }
                    check(score.tap(l,t)==i);
                    check(score.tap(l,t)==-1);
                }
                check(score.hits==score.times.length && score.wrong==score.hits && !score.passed());
                if(mode==0)System.out.println("Track "+(level+1)+" notes "+score.hits+" min spacing "+min+" ms");
                check(min>=280 && (level>0 || min>=1000));
                for(int run=0;run<500;run++){
                    int delay=r.nextInt(361)-180;
                    Chart c=new Chart(level,mode,delay);
                    for(int i=0;i<c.times.length;i++){
                        int when=c.times[i]+delay+r.nextInt(241)-120;
                        c.advance(when+50);
                        check(c.tap(c.lanes[i],when)==i);
                    }
                    check(c.hits==c.times.length && c.misses==0);
                    if(mode!=0)check(!c.passed());
                }
            }
        }
        Chart c=new Chart(0,1,0);
        check(c.tap(0,0)==-2 && c.wrong==0);
        check(c.tap(0,2870)==0);
        check(c.tap(2,4800)==-1);
        c.advance(7000);
        check(c.misses==2);
        check(c.tap(3,8330)==3);
        Chart sync=new Chart(0,3,90);
        for(int t:sync.times)sync.tap(0,t+65);
        check(sync.calibration()==65);
    }
}
