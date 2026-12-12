package com.ksu.phonegames.the_lantern_map;

import static com.ksu.phonegames.the_lantern_map.Story.*;

public class StoryTest {
    static Story reload(Story s) {
        Story copy = Story.load(s.encode());
        assert copy.encode().equals(s.encode());
        return copy;
    }

    public static void main(String[] args) {
        Story s = new Story();
        assert !s.open(-1) && !s.open(3);
        String[] songs = {"021","102","1220","2012","00212","21001"};
        for (int r = 0; r < 6; r++) {
            for (String order : new String[]{"012","021","120","102","210","201"}) {
                s.open(r/2);
                for (int i=0; i<3; i++) {
                    assert s.x(i) > 40 && s.x(i) < 320 && s.y(i) > 100 && s.y(i) < 435;
                    int t = order.charAt(i)-'0';
                    assert s.tap(t) == (i == 2 ? TURN : FOUND);
                    s = reload(s);
                    if (i < 2) assert s.tap(t) == MISS;
                }
                assert s.page()==CHOOSE && s.tap(2)==MISS;
                assert s.tap(r%2)==TURN;
                s = reload(s);
                for (char c : songs[r].toCharArray()) {
                    assert s.page()==SONG;
                    int before = s.step();
                    assert s.tap((c-'0'+1)%3)==MISS && s.step()==before;
                    assert s.tap(c-'0')!=MISS;
                    s = reload(s);
                }
                for(int t=0;t<3;t++){
                    assert s.page()==BUILD && s.tap((t+1)%3)==MISS;
                    assert s.tap(t)==(t==2 ? FINISH : MAKE);
                    s = reload(s);
                }
                assert s.page()==END && s.stamped(r) && s.tap(0)==MISS;
                s.revisit();
                assert s.page()==CHOOSE && reload(s).stamped(r);
                s.map();
                s=reload(s);
            }
        }
        assert s.stamps()==63;
        for (String broken : new String[]{null,"1","3,0,2,7,0,2,1","1,0,2,7,0,3,1",
                "1,1,2,7,0,0,1","1,0,3,7,0,3,6","1,0,0,7,-1,0,0","1,0,4,7,0,0,2","1,0,0,0,-1,0,-1"})
            assert Story.load(broken).page()==MAP;
        assert Story.load("1,0,2,7,0,9,31").stamps()==31;
        System.out.println("All six endings, 36 paths through the search, picture songs, stamps and interrupted bookmarks passed");
    }
}
