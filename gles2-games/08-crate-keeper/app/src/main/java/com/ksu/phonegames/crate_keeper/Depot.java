package com.ksu.phonegames.crate_keeper;

import java.io.Serializable;

final class Depot implements Serializable {
    private static final long serialVersionUID=1;
    static final int[] DIR={-8,1,8,-1};
    final int level,par;
    transient byte[] data;
    int keeper,a,b,moves,head,size,end;
    boolean assisted;
    // 4,096 snapshots, with crate identities preserved for animation.
    final int[] trail=new int[4096];
    Depot(int level,byte[] data){
        this.level=level;
        this.data=data;
        for(int i=0;i<64;i++){
            if(data[i]=='K')keeper=i;
            if(data[i]=='C'){a=b;b=i;}
        }
        par=distance();
        if(par<1)throw new IllegalArgumentException("No solution");
        trail[0]=snapshot();
    }
    private int snapshot(){return keeper*4096+a*64+b;}
    private int index(int k,int x,int y){
        return 64+k*4096+Math.min(x,y)*64+Math.max(x,y);
    }
    int distance(){return (data[index(keeper,a,b)]&255)-1;}
    boolean target(int i){return data[i]=='T';}
    int placed(){return (target(a)?1:0)+(target(b)?1:0);}
    private int next(int d){
        int k=keeper+d;
        if(data[k]=='#')return -1;
        int x=k==a?a+d:a, y=k==b?b+d:b;
        if(x==y || data[x]=='#' || data[y]=='#')return -1;
        return k*4096+x*64+y;
    }
    private void restore(int code){
        keeper=code/4096;
        a=code/64%64;
        b=code%64;
    }
    int hint(){
        int n=distance();
        if(n<=0)return -1;
        for(int i=0;i<4;i++){
            int code=next(DIR[i]);
            if(code>=0 && (data[index(code/4096,code/64%64,code%64)]&255)==n){
                assisted=true;
                return i;
            }
        }
        throw new IllegalStateException("Missing route");
    }
    boolean walk(int direction){
        if(placed()==2 || direction<0 || direction>3)return false;
        int code=next(DIR[direction]);
        if(code<0)return false;
        if(size==trail.length-1)head=(head+1)%trail.length;
        else size++;
        end=size;
        trail[(head+size)%trail.length]=code;
        restore(code);
        moves++;
        return true;
    }
    // Undo to the most recent reachable configuration without discarding redo.
    // If it aged out of the ring, leave the board untouched.
    boolean recover(){
        if(distance()>=0)return false;
        for(int i=size-1;i>=0;i--){
            int code=trail[(head+i)%trail.length];
            if(data[index(code/4096,code/64%64,code%64)]!=0){
                restore(code);
                moves-=size-i;
                size=i;
                return true;
            }
        }
        return false;
    }
    boolean undo(){
        if(size==0)return false;
        restore(trail[(head+ --size)%trail.length]);
        moves--;return true;
    }
    boolean redo(){
        if(size==end)return false;
        restore(trail[(head+ ++size)%trail.length]);
        moves++;return true;
    }
}
