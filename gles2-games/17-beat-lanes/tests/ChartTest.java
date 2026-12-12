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
        for(int offset=-180;offset<=180;offset++){
            Chart shifted=new Chart(7,Chart.TOUR,offset);
            for(int i=0;i<shifted.times.length;i++){
                int visibleBeat=shifted.times[i]+offset;
                check(shifted.chartTime(visibleBeat)==shifted.times[i]);
                shifted.advance(visibleBeat+50);
                check(shifted.tap(shifted.lanes[i],visibleBeat)==i);
            }
            check(shifted.accuracy()==100 && shifted.celebration());
        }
        Chart late=new Chart(0,Chart.TOUR,0);
        for(int i=0;i<late.times.length;i++)check(late.tap(late.lanes[i],late.times[i]+100)==i);
        check(late.hits==8 && late.late==8 && late.accuracy()==66 && !late.celebration());
        Chart chord=new Chart(4,Chart.TOUR,0);
        chord.tap(0,chord.times[0]);
        chord.tap(2,chord.times[1]);
        chord.advance(chord.times[2]+chord.window+76);
        check(chord.misses==2 && chord.missedLanes==5);
        chord.advance(chord.times[2]+chord.window+77);
        check(chord.missedLanes==0);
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
