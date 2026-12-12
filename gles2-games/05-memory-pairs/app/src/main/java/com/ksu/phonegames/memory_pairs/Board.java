package com.ksu.phonegames.memory_pairs;

import java.io.Serializable;
import java.util.Random;

final class Board implements Serializable {
    private static final long serialVersionUID=1;
    static final int DIVE=0, STUDY=1, CHALLENGE=2;
    static final int READY=0, FIRST=1, HIT=2, MISS=3;
    final int level, mode;
    final int[] deck;
    final boolean[] found;
    int turns, pairs, streak, longest, first=-1, second=-1;
    double wait, preview;
    boolean finished, won;

    Board(int level,int mode,Random rng) {
        this.level=level;
        this.mode=mode;
        deck=new int[8+level*4];
        found=new boolean[deck.length];
        int[] animals={0,1,2,3,4,5,6,7};
        shuffle(animals,rng);
        for(int i=0;i<deck.length;i++)deck[i]=animals[i/2];
        shuffle(deck,rng);
        preview=mode==CHALLENGE?4:0;
    }
    private static void shuffle(int[] a,Random rng) {
        for(int i=a.length-1;i>0;i--){
            int j=rng.nextInt(i+1);
            int temp=a[i]; a[i]=a[j]; a[j]=temp;
        }
    }
    boolean face(int i){return preview>0 || found[i] || i==first || i==second;}
    int air(){return 3+level-(turns-pairs);}
    int pick(int i){
        if(i<0 || i>=deck.length || finished || second!=-1 || face(i))return READY;
        if(first==-1){first=i;return FIRST;}
        second=i;
        turns++;
        if(deck[first]==deck[i]){
            found[first]=found[i]=true;
            pairs++;
            longest=Math.max(longest,++streak);
            wait=.40;
            return HIT;
        }
        streak=0;
        wait=mode==STUDY?1.6:.94;
        return MISS;
    }
    void peek(){
        if(mode==STUDY && !finished && second<0 && preview<=0)preview=2.5;
    }
    void tick(double dt){
        preview=Math.max(0,preview-dt);
        if(second<0)return;
        wait-=dt;
        if(wait>0)return;
        first=second=-1;
        won=pairs==deck.length/2;
        finished=won || (mode==CHALLENGE && air()==0);
    }
}
