package com.ksu.phonegames.parade_pals;
import java.util.*;
import java.io.*;

public class MarchTest {
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args)throws Exception{
        Random rng=new Random(38);
        for(int song=0;song<5;song++){
            March g=new March(song,false);
            check(g.tap(g.symbols[0],g.centers[0]-g.window-1)==0,"early");
            check(g.tap(g.symbols[0],g.centers[0]+g.window+1)==0,"late");
            check(g.tap(4,g.centers[0])==0,"pad");
            for(int i=0;i<g.count;i++){
                int t=g.centers[i];
                March watch=new March(song,false);watch.advance(t-g.width*g.beat);
                check(!watch.echo()&&watch.index()==i,"listen");
                g.advance(t-g.window);
                check(g.echo()&&g.index()==i&&g.accepting(i),"pad lights at the first valid instant");
                g.advance(t);
                check(g.echo()&&g.index()==i,"echo");
                check(g.tap(g.symbols[i],t)==2&&g.tap(g.symbols[i],t)==0,"double");
            }
            g.advance(g.end);
            check(g.perfect==g.count&&g.stars()==3&&g.done,"perfect");
            g=new March(song,false);g.advance(g.end);
            check(g.done&&g.misses==g.count&&g.stars()==0,"keep going");
            g=new March(song,true);
            for(int i=0;i<g.count;i++){
                g.advance(g.end);
                check(g.waiting&&g.playhead==g.centers[i],"practice hold");
                check(g.tap((g.symbols[i]+1)%4,g.playhead)==-1&&g.waiting,"correction");
                ByteArrayOutputStream data=new ByteArrayOutputStream();
                new ObjectOutputStream(data).writeObject(g);
                g=(March)new ObjectInputStream(new ByteArrayInputStream(data.toByteArray())).readObject();
                check(g.tap(g.symbols[i],g.playhead)>0&&!g.waiting,"delayed reply");
            }
            g.advance(g.end);
            check(g.done&&g.hits==g.count&&g.misses==0,"rehearsal");
            for(int attempt=0;attempt<1500;attempt++){
                g=new March(song,false);
                for(int i=0;i<g.count;i++){
                    int t=g.centers[i]+rng.nextInt(381)-190;
                    g.advance(t+45);
                    check(g.tap(g.symbols[i],t)>0,"timing");
                }
                g.advance(g.end);
                check(g.done&&g.stars()==3,"jitter");
            }
            System.out.println(g.song().name+" echoes "+g.count+" length "+g.end+" ms");
        }
        System.out.println("7,500 jittered runs, phrase cues, timing limits, silence, practice recovery and restore passed");
    }
}
