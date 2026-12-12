package com.ksu.phonegames.shape_harbor;

public class HarborTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        Harbor first=new Harbor(0,0,0,0);
        check(first.atDeck(100,512)==0 && first.atIsland(110,264)==0 && first.fit(0,0));
        check(!first.fit(0,0) && first.atDeck(100,512)==-1);
        first.onward();check(first.stage==0 && !first.done());
        for(int trip=0;trip<18;trip++){
            Harbor h=new Harbor(0,trip,0,0);
            for(int s=0;s<18;s++){
                check(s==h.stage && h.count()>=2 && !h.cleared(s));
                int shapes=0;
                for(int i=0;i<h.count();i++){
                    int shape=h.piece(i);
                    check((shapes&(1<<shape))==0);
                    shapes|=1<<shape;
                    int cargo=h.cargoFor(i);
                    check(h.atDeck(h.deckX(cargo),512)==cargo);
                    check(h.atIsland(h.x(i),h.y(i))==i);
                    check(h.atIsland(h.x(i)+26,h.y(i)+18)==i);
                    int mask=h.mask;
                    check(!h.fit(cargo,(i+1)%h.count()) && h.mask==mask);
                    check(!h.fit(-1,i) && !h.fit(cargo,-1));
                    check(h.fit(cargo,i) && !h.fit(cargo,i));
                    check(h.atIsland(h.x(i),h.y(i))<0);
                    h=new Harbor(h.stage,h.trip,h.mask,h.chart);
                    check(h.filled(i));
                }
                check(h.done() && h.cleared(s));
                h.onward();
            }
            check(h.stage==0 && h.chart==(1<<18)-1);
            h.open(17);check(h.cleared(17) && !h.done());
        }
        Harbor bad=new Harbor(26,-1,999,0);
        check(bad.stage==0 && bad.trip==0 && !bad.done());
        System.out.println("324 island loads, touch regions, mistakes, duplicate inputs, completion, restore and replay passed");
    }
}
