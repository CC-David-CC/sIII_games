package com.ksu.phonegames.word_trail;

public class TrailTest{
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[]args){
        for(int level=0;level<12;level++){
            for(int jitter=-14;jitter<=14;jitter++){
                Trail t=new Trail(level,false);
                for(int j=0;j<3;j++){
                    int[] route=t.hint();
                    int last=route[0];
                    check(t.begin(Trail.x(last),Trail.y(last)));
                    for(int k:route){
                        for(int s=1;s<=12;s++){
                            float x=Trail.x(last)+(Trail.x(k)-Trail.x(last))*s/12f;
                            float y=Trail.y(last)+(Trail.y(k)-Trail.y(last))*s/12f;
                            t.move(x+jitter,y-jitter);
                        }
                        last=k;
                    }
                    check(t.release(Trail.x(last),Trail.y(last))==Trail.FOUND);
                }
                check(t.count==3);
            }
        }
        Trail t=new Trail(0,false);
        check(!t.begin(80,170.99f) && !t.begin(19,180));
        check(t.begin(60,211));
        check(t.release(220,211)==Trail.JUMP);
        t.begin(60,211);t.move(140,211);t.move(140,291);
        check(t.release(60,211)==Trail.REUSE);
        t.begin(60,211);t.move(140,211);t.move(220,211);
        check(t.release(352,399)==Trail.OUTSIDE && t.count==0);
        System.out.println("All 36 words with 29 finger offsets and invalid moves passed");
    }
}
