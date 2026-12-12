package com.ksu.phonegames.shadow_patrol;
import java.util.*;
import java.io.*;

public class GalleryTest {
    static final int[] ACTIONS={-7,1,0,7,-1};
    static String route(int level,boolean stamp,int desired){
        Gallery g=new Gallery(level,false);
        Gallery.Room room=g.room();
        Queue<String> todo=new ArrayDeque<>();
        todo.add("");
        BitSet visited=new BitSet();
        while(!todo.isEmpty()){
            String path=todo.remove();
            g=new Gallery(level,false);
            for(int i=0;i<path.length();i++)g.move(g.position+ACTIONS["URWDL".indexOf(path.charAt(i))]);
            if(g.state==desired && (!stamp || g.seal))return path;
            if(g.state!=0)continue;
            int index=g.position+(g.seal?49:0)+98*(g.turn%room.period);
            if(visited.get(index))continue;
            visited.set(index);
            for(int j=0;j<ACTIONS.length;j++)if(g.valid(g.position+ACTIONS[j]))todo.add(path+"URWDL".charAt(j));
        }
        return "none";
    }
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[]args)throws Exception{
        for(int i=0;i<Gallery.ROOMS.length;i++){
            Gallery.Room room=Gallery.ROOMS[i];
            for(int t=0;t<room.period;t++){
                for(Gallery.Patrol a:room.guards){
                    int src=a.pos(t);
                    check(room.dangerous(src,t),"Sentry square");
                    for(Gallery.Patrol b:room.guards)if(a!=b){
                        check(src!=b.pos(t),"Overlapping positions");
                        check(src!=b.pos(t+1) || a.pos(t+1)!=b.pos(t),"Swap");
                    }
                }
                for(int tile=0;tile<49;tile++)if(room.solid[tile])
                    check(!room.dangerous(tile,t),"Wall marked");
            }
            for(boolean stamp:new boolean[]{false,true}){
                String path=route(i,stamp,3);
                check(!path.equals("none"),"Impossible room "+i);
                Gallery g=new Gallery(i,true);
                System.out.println(room.name+" "+(stamp?"Seal":"Exit")+" "+path+" "+path.length());
                for(int n=0;n<path.length();n++){
                    int a=ACTIONS["URWDL".indexOf(path.charAt(n))];
                    int tile=g.position+a;
                    check(!g.move(-1) && !g.move(52) && !g.move(g.position+8),"Invalid move");
                    check(g.move(tile) && g.turn==n+1,"Move");
                    check(g.undo() && g.turn==n && g.state==0,"Undo");
                    check(g.move(tile),"Replay");
                }
                check(g.state==3 && (g.seal || !stamp),"Goal");
                check(!g.move(g.position),"Frozen finish");
                ByteArrayOutputStream stream=new ByteArrayOutputStream();
                new ObjectOutputStream(stream).writeObject(g);
                Gallery save=(Gallery)new ObjectInputStream(new ByteArrayInputStream(stream.toByteArray())).readObject();
                check(save.undo() && save.turn==path.length()-1,"Saved history");
            }
            for(int alarm=1;alarm<=2;alarm++){
                String p=route(i,false,alarm);
                System.out.println(room.name+" Alarm "+alarm+" "+p);
                check(!p.equals("none"),"Missing alarm path");
                Gallery g=new Gallery(i,false);
                for(int n=0;n<p.length();n++)check(g.move(g.position+ACTIONS["URWDL".indexOf(p.charAt(n))]),"Alarm route");
                check(g.state==alarm && !g.undo() && !g.move(g.position),"Freeze on alarm");
            }
        }
        Gallery.Room hall=Gallery.ROOMS[0];
        check(!hall.lit(10,7,31),"Pillar shadow");
        check(hall.lit(10,7,17),"Lit before pillar");
        check(hall.cast(10,0,1)==1.5,"Beam stops on pillar face");
        check(!hall.lit(10,7,11),"Outside cone");
        check(!hall.lit(0,1,4),"Beyond range");
        System.out.println("All rooms, seals, turn phases, contacts, cover, wait, alarms, undo and restore passed");
    }
}
