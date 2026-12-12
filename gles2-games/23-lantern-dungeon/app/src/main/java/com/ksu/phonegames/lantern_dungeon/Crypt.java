package com.ksu.phonegames.lantern_dungeon;

import java.util.*;

final class Crypt implements java.io.Serializable {
    static final int[] DIR={-11,1,11,-1,0};
    static final int[] SEEDS={17,34,51,68,85,102};
    final int seed;
    final boolean practice;
    final boolean[] floor=new boolean[121], seen=new boolean[121];
    final int[] centers={12,16,20,56,60,64,100,104,108};
    final int[] patrol,axis;
    int facing=2, player=12, key, exit, heart, relic, turns, lives=3;
    boolean hasKey, treasure, healed, won;
    String hint="Find the key and walk to the stairs";
    Crypt(int level,boolean practice){
        seed=SEEDS[level];
        this.practice=practice;
        Random rng=new Random(seed);
        // A randomized spanning tree plus two extra links for alternate routes.
        List<Integer> links=new ArrayList<>();
        for(int i=0;i<9;i++){
            if(i%3<2)links.add(i*10+i+1);
            if(i<6)links.add(i*10+i+3);
            for(int y=-1;y<=1;y++)for(int x=-1;x<=1;x++)
                floor[centers[i]+x+y*11]=true;
        }
        Collections.shuffle(links,rng);
        int[] region={0,1,2,3,4,5,6,7,8};
        int extra=2;
        for(int edge:links){
            int a=edge/10,b=edge%10;
            int old=region[b];
            if(region[a]==old && extra--<=0)continue;
            floor[(centers[a]+centers[b])/2]=true;
            for(int j=0;j<9;j++)if(region[j]==old)region[j]=region[a];
        }
        List<Integer> rooms=new ArrayList<>(Arrays.asList(1,2,3,4,5,6,7,8));
        Collections.shuffle(rooms,rng);
        key=centers[rooms.get(0)];
        exit=centers[rooms.get(1)];
        relic=centers[rooms.get(2)];
        heart=centers[rooms.get(3)];
        patrol=new int[2+level];
        axis=new int[patrol.length];
        // Patrols sweep a room doorway, never a pickup.
        for(int i=0;i<patrol.length;i++){
            axis[i]=rng.nextBoolean()?1:11;
            patrol[i]=centers[rooms.get(i)]+(axis[i]==1?11:1)*(rng.nextBoolean()?1:-1);
        }
        reveal();
    }
    int ghost(int i,int time){
        int phase=(time+i)%4;
        return patrol[i]+axis[i]*(phase==0?-1:phase==2?1:0);
    }
    boolean danger(int tile,int time){
        for(int i=0;i<patrol.length;i++)if(ghost(i,time)==tile)return true;
        return false;
    }
    boolean lit(int k){
        return Math.max(Math.abs(k%11-player%11),Math.abs(k/11-player/11))<=2;
    }
    void reveal(){for(int i=0;i<121;i++)seen[i]|=lit(i);}
    int next(int tile,int d){
        int n=tile+DIR[d];
        return n<0 || n>=121 || !floor[n] || Math.abs(n%11-tile%11)>1?-1:n;
    }
    // 0 wall, 1 step, 2 pickup, 3 hit, 4 escape
    int move(int d){
        if(won || lives==0)return 0;
        int n=next(player,d);
        if(n<0){hint="Stone wall • no turn spent";return 0;}
        int result=1;
        player=n;
        if(d!=4)facing=d;
        turns++;
        reveal();
        hint=d==4?"Waited one turn":"Avoid the rose marks on the next turn";
        if(n==key && !hasKey){hasKey=true;hint="Key found • seek the stairs";result=2;}
        if(n==heart && !healed){healed=true;lives++;hint="Lantern heart • one extra life";result=2;}
        if(n==relic && !treasure){treasure=true;hint="Crystal found • escape to keep it";result=2;}
        if(n==exit){
            if(hasKey){won=true;hint="Stairs unlocked";return 4;}
            hint="Locked • find the gold key";
        }
        if(danger(n,turns)){
            if(!practice)lives--;
            hint=practice?"Ghost contact • protected in practice":"Ghost contact • lost one heart";
            return 3;
        }
        return result;
    }
}
