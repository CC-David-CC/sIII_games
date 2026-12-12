package com.ksu.phonegames.whistle_woods;

import java.util.*;

public class WoodsTest{
    static final String[] PLANS={"1","62","59d","1567","10451","510451",
        "5673267","159dea65","4512654012","1048cd95489d","512659a6215984","73267ba659a65123"};
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        Woods.Search hints=new Woods.Search();
        for(int i=0;i<PLANS.length;i++){
            Woods game=new Woods(i);
            Woods.Level level=game.spec();
            for(char c:PLANS[i].toCharArray())check(game.move(Character.digit(c,16)));
            check(game.status()>0);
            while(game.back()){}
            check(game.board==level.initial && game.status()==0);
            // Enumerate the complete component and verify every move is
            // reversible. Every board can return to the proven start.
            Map<Long,Integer> distance=new HashMap<>();
            ArrayList<Long> states=new ArrayList<>();
            distance.put(game.board,0);states.add(game.board);
            int first=999,skips=0;
            for(int j=0;j<states.size();j++){
                long z=states.get(j);
                int d=distance.get(z);
                int[] path=new int[16];
                int n=level.trace(z,path);
                if(n<0)skips++;
                if(n>0){
                    first=Math.min(first,d);
                    check(path[0]==level.start && path[n-1]==level.goal);
                    for(int k=1;k<n;k++)check(Woods.adjacent(path[k-1],path[k]));
                    for(int pet:level.animals){
                        int count=0;
                        for(int k=0;k<n;k++)if(path[k]==pet)count++;
                        check(count==1);
                    }
                }
                for(int k=0;k<16;k++)if(level.movable(z,k)){
                    int gap=Woods.hole(z);
                    long next=Woods.slide(z,k,gap);
                    check(level.movable(next,gap) && Woods.slide(next,gap,k)==z);
                    if(distance.putIfAbsent(next,d+1)==null)states.add(next);
                }
            }
            check(states.size()<=15120 && first==level.par && first==PLANS[i].length());
            for(int k=0;k<first;k++)check(game.move(hints.hint(level,game.board)));
            check(game.status()>0);
            System.out.printf("Route %d  minimum %d  reachable %d  bypasses rejected %d%n",i+1,first,states.size(),skips);
        }
    }
}
