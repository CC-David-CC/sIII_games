package com.ksu.phonegames.sliding_picture;
import java.io.Serializable;
import java.util.Random;

final class Tray implements Serializable {
    static final int TOUR=0,LESSON=1,PRACTICE=2;
    private static final long serialVersionUID=1;
    static final int[][] START={
        {3,2,5,1,8,0,6,4,7},
        {3,2,8,1,5,4,0,7,6},
        {8,7,4,5,1,3,0,2,6}
    };
    final int[] tiles;
    final int level,mode,par;
    int moves,gap,hint=-1;
    boolean assisted;
    static int rank(int[] a){
        int r=0;
        for(int i=0;i<9;i++){
            int smaller=0;
            for(int j=i+1;j<9;j++)if(a[j]<a[i])smaller++;
            r=r*(9-i)+smaller;
        }
        return r;
    }
    static boolean near(int a,int b){
        return b>=0 && b<9 && Math.abs(a%3-b%3)+Math.abs(a/3-b/3)==1;
    }
    static void swap(int[] a,int i,int j){
        int t=a[i];a[i]=a[j];a[j]=t;
    }
    Tray(int level,int mode,byte[] table,Random rng){
        this.level=level;
        this.mode=mode;
        tiles=mode==LESSON?new int[]{0,1,2,3,4,5,6,8,7}:START[level].clone();
        if(mode==PRACTICE){
            int goal=4+level*4;
            do {
                for(int i=0;i<9;i++)tiles[i]=i;
                int hole=8;
                for(int n=0;n<goal;n++){
                    int choice=-1,count=0;
                    for(int k=0;k<9;k++)if(near(hole,k)){
                        swap(tiles,k,hole);
                        if(table[rank(tiles)]==n+1 && rng.nextInt(++count)==0)choice=k;
                        swap(tiles,k,hole);
                    }
                    if(choice<0)break;
                    swap(tiles,hole,choice);
                    hole=choice;
                }
            }while(table[rank(tiles)]!=goal);
        }
        par=table[rank(tiles)];
        while(tiles[gap]!=8)gap++;
    }
    int suggest(byte[] table){
        int d=table[rank(tiles)];
        for(int i=0;i<9;i++)if(near(gap,i)){
            swap(tiles,gap,i);
            boolean better=table[rank(tiles)]==d-1;
            swap(tiles,gap,i);
            if(better){assisted=true;return hint=i;}
        }
        return -1;
    }
    boolean solved(){return rank(tiles)==0;}
    boolean slide(int i){
        if(solved() || !near(gap,i))return false;
        swap(tiles,gap,i);
        gap=i;
        moves++;
        hint=-1;
        return true;
    }
}
