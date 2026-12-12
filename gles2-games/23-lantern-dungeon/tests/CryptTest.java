package com.ksu.phonegames.lantern_dungeon;

import java.util.*;

public final class CryptTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static String route(Crypt c,int target,boolean safe){
        int start=c.player+121*(c.turns%4);
        String[] paths=new String[484];
        paths[start]="";
        ArrayDeque<Integer> q=new ArrayDeque<>();
        q.add(start);
        while(!q.isEmpty()){
            int u=q.remove(), turn=u/121+1;
            if(u%121==target)return paths[u];
            for(int d=0;d<5;d++){
                int v=c.next(u%121,d);
                if(v<0 || safe && c.danger(v,turn))continue;
                int k=v+121*(turn%4);
                if(paths[k]==null){paths[k]=paths[u]+d;q.add(k);}
            }
        }
        throw new AssertionError();
    }
    static String walk(Crypt c,int dest,boolean safe){
        String p=route(c,dest,safe);
        for(char d:p.toCharArray())check(c.move(d-'0')>0);
        return p;
    }
    public static void main(String[] args){
        for(int i=0;i<6;i++){
            Crypt c=new Crypt(i,false);
            check(c.next(0,3)==-1 && c.next(10,1)==-1);
            String path=walk(c,c.heart,true)+walk(c,c.relic,true)+walk(c,c.key,true)+walk(c,c.exit,true);
            check(c.won && c.treasure && c.lives==4);
            System.out.println(c.seed+" "+path);
            Crypt replay=new Crypt(i,false);
            check(Arrays.equals(c.floor,replay.floor));
            check(Arrays.equals(c.axis,replay.axis));
            check(Arrays.equals(c.patrol,replay.patrol));
            for(int k=0;k<121;k++)if(c.floor[k])route(replay,k,true);
            replay.move(0);
            check(replay.move(0)==0 && replay.turns==1 && replay.facing==0);
            replay.move(2);replay.move(4);check(replay.facing==2);
        }
        Crypt c=new Crypt(0,false);
        String fail=walk(c,c.patrol[0],false);
        while(c.lives>0){c.move(4);fail+="4";}
        System.out.println("loss "+fail);
    }
}
