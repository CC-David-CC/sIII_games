package com.ksu.phonegames.orchard_snake;

import java.io.Serializable;
import java.util.Random;

final class Orchard implements Serializable {
    static final long serialVersionUID=1L;
    static final int[] DX={1,0,-1,0},DY={0,1,0,-1};
    static final String[] TITLE={"Sunny lawn","Apple grove","Split rail"};
    static final int[][] POSTS={{},{30,31,32,22},{15,24,33,51,60,69,19,21,22}};
    static final int[][] FRUIT={
        {42,60,56,20,25,70,64,10},
        {43,16,10,55,59,50,52,70,65,38},
        {43,16,11,29,28,55,59,77,79,43,39,30}
    };
    final int level;
    final boolean practice,shuffle;
    final Random random;
    final boolean[] post=new boolean[81];
    final int[] body=new int[81];
    int size=3,dir,queued=-1,apple,count,moves,crash=-1;
    // Encoded as direction + 1, so older serialized games load with an empty second slot.
    int second;
    String reason="";
    Orchard(int level,boolean practice,boolean shuffle,long seed){
        this.level=level;
        this.practice=practice;
        this.shuffle=shuffle;
        random=new Random(seed);
        body[0]=40;body[1]=39;body[2]=38;
        for(int p:POSTS[level])post[p]=true;
        spawn();
    }
    int goal(){return FRUIT[level].length;}
    boolean won(){return count==goal();}
    boolean done(){return won() || !reason.isEmpty();}
    boolean free(int p){
        if(post[p])return false;
        for(int i=0;i<size;i++)if(body[i]==p)return false;
        return true;
    }
    void spawn(){
        // A detour may leave the next planned fruit beneath the snake.
        // Choose a visible free cell in that case, never underneath the tail.
        int planned=FRUIT[level][count];
        if(!shuffle && free(planned)){
            apple=planned;
            return;
        }
        int seen=0;
        for(int p=0;p<81;p++)if(free(p) && random.nextInt(++seen)==0)apple=p;
    }
    boolean turn(int d){
        int from=queued>=0?queued:dir;
        if(done() || d<0 || d>3 || second>0 || d==from || (d+2)%4==from)return false;
        if(queued<0)queued=d;
        else second=d+1;
        return true;
    }
    double period(){return (practice?.69:.46-level*.035)-.004*count;}
    int nextCell(){
        int d=queued>=0?queued:dir;
        int x=body[0]%9+DX[d], y=body[0]/9+DY[d];
        return x<0 || x>=9 || y<0 || y>=9?-1:y*9+x;
    }
    boolean blocked(int cell){
        if(cell<0 || post[cell])return true;
        for(int i=0;i<size-1;i++)if(body[i]==cell)return true;
        return false;
    }
    void step(){
        if(done())return;
        int next=nextCell();
        if(queued>=0)dir=queued;
        queued=second-1;
        second=0;
        moves++;
        if(next<0){
            reason="Fence hit. Turn one square earlier.";
            return;
        }
        if(post[next]){
            crash=next;
            reason="Tree ahead. Take the gap between trunks.";
            return;
        }
        if(blocked(next)){
            reason="Caught your tail. Leave a wider loop.";
            crash=next;
            return;
        }
        if(next==apple){
            size++;
            count++;
        }
        System.arraycopy(body,0,body,1,size-1);
        body[0]=next;
        if(next==apple && !won())spawn();
    }
}
