package com.ksu.phonegames.hide_and_peep;
import java.util.Arrays;

public class MeadowTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        check(Meadow.hit(90,236)==0 && Meadow.hit(270,424)==3);
        check(Meadow.hit(180,149)==1 && Meadow.hit(179,330)==0);
        check(Meadow.hit(123,53)==-1 && Meadow.hit(200,560)==-1);
        for(int visit=0;visit<250;visit++){
            Meadow m=new Meadow(0,visit,0,0,0);
            for(int stage=0;stage<Meadow.STAGES;stage++){
                m.open(stage);
                check(m.count()==0 && !m.solved(stage));
                int seen=0;
                for(int a:m.animals){
                    check(a>=0 && a<12 && (seen&(1<<a))==0);
                    seen|=1<<a;
                }
                if(m.mode()==Meadow.DUET)
                    for(int i=0;i<6;i+=2)check(m.tune[i]!=m.tune[i+1]);
                check(m.press(-1)==Meadow.IGNORE && m.press(4)==Meadow.IGNORE);
                int used=0;
                for(int i=0;i<m.length();i++){
                    int slot=i;
                    if(m.mode()!=Meadow.PEEK){
                        check(m.phraseEnd()>i && m.phraseEnd()<=i+2);
                        slot=0;
                        while(slot<4 && m.animals[slot]!=m.need())slot++;
                        check(slot<4 && m.press((slot+1)%4)==Meadow.WRONG && m.answer==i);
                        used|=1<<slot;
                    }else check(!m.visible(slot));
                    check(m.press(slot)==(i+1==m.length()?Meadow.COMPLETE:Meadow.RIGHT));
                    if(m.mode()==Meadow.PEEK)check(m.visible(slot) && m.press(slot)==Meadow.SING);
                    Meadow restored=new Meadow(m.stage,m.visit,m.found,m.answer,m.book);
                    check(Arrays.equals(m.animals,restored.animals) && Arrays.equals(m.tune,restored.tune));
                    check(m.count()==restored.count() && restored.count()==i+1 && restored.need()==m.need());
                    m=restored;
                }
                check((m.mode()==Meadow.PEEK || used==15) && m.done() && m.solved(stage));
                check(m.press(0)==Meadow.SING && m.need()==-1);
            }
            check(m.book==4095);
            m.open(8);check(m.book==4095 && !m.done());
        }
        Meadow bad=new Meadow(-1,-1,15,99,0);
        check(bad.stage==0 && bad.count()==0 && bad.visit==0);
        System.out.println("3,000 replays, 12 voices, mistakes, double taps, duets, restoration and collection passed");
    }
}
