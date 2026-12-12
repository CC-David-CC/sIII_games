package com.ksu.phonegames.tinker_treehouse;

import java.io.Serializable;
import java.util.ArrayDeque;
import java.util.Arrays;

/** Every device has a one-shot latch. All arrivals on a beat trigger together. */
final class Workshop implements Serializable {
    static final long serialVersionUID=1;
    static final int ROLL=1,SPRING=2,FORK=3,ERASE=4;
    static final int EDIT=0,RUN=1,STOPPED=2,WON=3;
    static final int E=4,S=5,W=6,N=7,JE=8,JS=9,JW=10,JN=11,ES=12,SW=13,WN=14,NE=15;
    static int bit(int t){return 1<<t;}
    static int mask(int... ids){int m=0;for(int i:ids)m|=bit(i);return m;}
    static final class Plan {
        final String name;
        final int start,homes,star,blocked;
        final int[] limit,recipe;
        final int[] fixed=new int[25];
        Plan(String name,int start,int homes,int star,int blocked,int[] limit,int[] fixed,int... recipe){
            this.name=name;this.start=start;this.homes=homes;this.star=star;
            this.blocked=blocked;this.limit=limit;this.recipe=recipe;
            for(int i=0;i<fixed.length;i+=2)this.fixed[fixed[i]]=fixed[i+1];
            this.fixed[start]=E;
        }
        boolean editable(int t){return t>=0&&t<25&&fixed[t]==0&&((blocked|homes)&bit(t))==0;}
    }
    static int[] a(int... args){return args;}
    static final Plan[] PLANS={
        new Plan("First light",10,mask(13),12,mask(),a(1,0,0),a(11,E),12,E),
        new Plan("Up the oak",15,mask(13),11,mask(17),a(3,0,0),a(11,E),16,N,12,E),
        new Plan("Boing!",10,mask(14),13,mask(12),a(0,1,0),a(13,E),11,JE),
        new Plan("Brook bend",20,mask(13),11,mask(15,16,17),a(5,1,0),a(),21,JN,11,E,12,E),
        new Plan("Twin lamps",10,mask(14,17),13,mask(7),a(3,0,1),a(),11,E,12,ES,13,E),
        new Plan("Berry bridge",10,mask(1,14),6,mask(13,7),a(4,1,1),a(),11,NE,6,N,12,JE),
        new Plan("Apple row",15,mask(9,12,23),21,mask(18,3),a(6,2,2),a(),
            16,ES,17,JN,7,ES,8,E,21,E,22,E),
        new Plan("Windmill",5,mask(10,19,22),18,mask(13,16,3),a(6,2,2),a(),
            6,E,7,ES,8,JS,18,E,12,SW,17,S,11,W),
        new Plan("Owl hollow",10,mask(6,14,23),16,mask(12,22,7),a(5,3,2),a(),
            11,JE,13,ES,18,SW,17,W,16,JN),
        new Plan("Festival",20,mask(1,9,19,23),12,mask(11,13,3,15,5),a(7,3,3),a(),
            21,N,16,JN,6,NE,7,ES,8,E,12,S,17,ES,18,E,22,E),
        new Plan("My workshop",10,mask(4,14,24),2,mask(),a(25,25,25),a(),
            11,NE,6,N,1,E,2,ES,3,E,7,S,12,ES,13,E,17,S,22,E,23,E)
    };
    final int level;
    final int[] tiles=new int[25];
    final ArrayDeque<int[]> history=new ArrayDeque<>();
    int tool=ROLL,state=EDIT,front,seen,stuck,lit,wave,attempts;
    boolean hint;
    Workshop(int level){
        this.level=level;
        hint=level<3;
        System.arraycopy(plan().fixed,0,tiles,0,25);
        tool=plan().recipe[1]/4;
    }
    Plan plan(){return PLANS[level];}
    int left(int kind){
        int n=plan().limit[kind-1];
        for(int t=0;t<25;t++)if(plan().editable(t)&&tiles[t]/4==kind)n--;
        return n;
    }
    int count(){
        int n=0;
        for(int i=0;i<25;i++)if(plan().editable(i)&&tiles[i]!=0)n++;
        return n;
    }
    boolean select(int kind){
        if(state==RUN||state==WON||kind<1||kind>ERASE||kind<ERASE&&plan().limit[kind-1]==0)return false;
        tool=kind;
        return true;
    }
    void edit(){state=EDIT;front=seen=lit=stuck=wave=0;}
    void remember(){
        if(history.size()==80)history.removeFirst();
        history.addLast(tiles.clone());
        edit();
    }
    boolean tap(int t){
        if(state==RUN||state==WON||!plan().editable(t))return false;
        int next=0;
        if(tool==ERASE){
            if(tiles[t]==0)return false;
        }else if(tiles[t]/4==tool){
            next=tool*4+((tiles[t]+1)&3);
        }else{
            if(left(tool)<=0)return false;
            next=tool*4;
        }
        remember();
        tiles[t]=next;
        return true;
    }
    boolean undo(){
        if(history.isEmpty()||state==RUN||state==WON)return false;
        System.arraycopy(history.removeLast(),0,tiles,0,25);
        edit();
        return true;
    }
    void reset(){
        if(state==RUN||state==WON)return;
        remember();
        System.arraycopy(plan().fixed,0,tiles,0,25);
    }
    // Hints describe one example. A different valid circuit wins normally.
    int suggestion(){
        if(!hint||state==RUN||state==WON)return -1;
        int[] recipe=plan().recipe;
        for(int k=0;k<recipe.length;k+=2){
            int t=recipe[k],piece=recipe[k+1];
            if(tiles[t]==piece)continue;
            if(tiles[t]/4!=piece/4&&left(piece/4)==0){
                for(int i=0;i<25;i++)if(plan().editable(i)&&tiles[i]/4==piece/4){
                    boolean used=false;
                    for(int j=0;j<k;j+=2)if(recipe[j]==i)used=true;
                    if(!used)return i*16;
                }
            }
            return t*16+piece;
        }
        return -1;
    }
    int destination(int t,int branch){
        int part=tiles[t];
        if(part==0||branch<0||branch>0&&(part/4!=FORK||branch!=1))return -1;
        int dir=(part+branch)&3;
        int d=part/4==SPRING?2:1;
        int x=t%5+(dir==0?d:dir==2?-d:0);
        int y=t/5+(dir==1?d:dir==3?-d:0);
        return x<0||y<0||x>4||y>4?-1:x+y*5;
    }
    // Explain one failed branch even when another branch lit a house.
    static final int MORE_HOMES=0, EMPTY=1, ROCK=2, EDGE=3, REPEATED=4;
    int stopReason(){
        if(stuck==0)return MORE_HOMES;
        int t=Integer.numberOfTrailingZeros(stuck);
        if((plan().blocked&bit(t))!=0)return ROCK;
        if(tiles[t]==0)return EMPTY;
        if(destination(t,0)<0 || tiles[t]/4==FORK && destination(t,1)<0)return EDGE;
        return REPEATED;
    }
    void go(){
        if(state==RUN||state==WON)return;
        edit();
        attempts++;
        state=RUN;
        seen=front=bit(plan().start);
    }
    void advance(){
        if(state!=RUN)return;
        int arrivals=0;
        wave++;
        for(int i=0;i<25;i++)if((front&bit(i))!=0){
            for(int j=0;j<(tiles[i]/4==FORK?2:1);j++){
                int next=destination(i,j);
                if(next<0||(seen&bit(next))!=0)stuck|=bit(i);
                else arrivals|=bit(next);
            }
        }
        seen|=arrivals;
        lit|=arrivals&plan().homes;
        front=0;
        for(int i=0;i<25;i++)if((arrivals&bit(i))!=0){
            if(tiles[i]!=0)front|=bit(i);
            else if((plan().homes&bit(i))==0)stuck|=bit(i);
        }
        if(front==0)state=lit==plan().homes?WON:STOPPED;
    }
    boolean star(){return state==WON && (seen&bit(plan().star))!=0;}
    String layout(){
        StringBuilder s=new StringBuilder();
        for(int value:tiles)s.append((char)('a'+value));
        return s.toString();
    }
    boolean load(String s){
        if(s.length()!=25)return false;
        int[] copy=new int[25];
        int[] spare=plan().limit.clone();
        for(int i=0;i<25;i++){
            int v=s.charAt(i)-'a';
            if(!plan().editable(i)){
                if(v!=plan().fixed[i])return false;
            }else if(v!=0&&(v<4||v>15||--spare[v/4-1]<0))return false;
            copy[i]=v;
        }
        System.arraycopy(copy,0,tiles,0,25);
        history.clear();edit();
        return true;
    }
}
