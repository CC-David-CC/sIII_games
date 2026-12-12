package com.ksu.phonegames.island_tactics;

import java.util.Arrays;
import java.io.Serializable;

/** Two action points buy a hill or up to two steps on grass. */
final class Race implements Serializable {
    static final long serialVersionUID=1;
    static final int SOLO=0,LOCAL=1,PRACTICE=2,PLAY=-1,DRAW=2;
    static final int[] DIR={1,-1,6,-6};
    static boolean near(int a,int b){
        return a>=0&&b>=0&&b<36&&a<36&&Math.abs(a%6-b%6)+Math.abs(a/6-b/6)==1;
    }
    static final class Island {
        final int[] home,spawn;
        final String name;
        final int[] cost=new int[36];
        final int[][] dist=new int[36][36];
        final int shell;
        Island(String name,int lighthouse,int a,int b,int[] hills,int[] sea,int shell){
            this.name=name;
            home=new int[]{lighthouse,35-lighthouse};
            spawn=new int[]{a,b,35-a,35-b};
            Arrays.fill(cost,1);
            for(int i:hills)cost[i]=2;
            for(int i:sea)cost[i]=0;
            this.shell=shell;
            for(int i=0;i<36;i++){
                for(int j=0;j<36;j++)
                    dist[i][j]=i==j?0:near(i,j)&&cost[j]>0?cost[j]:100;
            }
            for(int k=0;k<36;k++)for(int i=0;i<36;i++)for(int j=0;j<36;j++)
                dist[i][j]=Math.min(dist[i][j],dist[i][k]+dist[k][j]);
        }
        boolean shellAt(int tile){return shell>=0 && (tile==shell||tile==35-shell);}
        int distance(int side,int tile,boolean collected){
            int target=home[1-side];
            if(shell<0 || collected)return dist[tile][target];
            return Math.min(dist[tile][shell]+dist[shell][target],
                dist[tile][35-shell]+dist[35-shell][target]);
        }
    }
    static int[] cells(int... points){return points;}
    static final Island[] ISLANDS={
        new Island("Winding Pair",0,7,12,cells(9,15,26),cells(),-1),
        new Island("Twin Gates",0,1,6,cells(12,13,15,16,18,19,21,22),cells(),-1),
        new Island("Crossroads",30,24,25,cells(8,9,14,15,18,23),cells(),-1),
        new Island("Shell Cove",0,1,6,cells(8,13,22,27),cells(14,15,20,21),10),
        new Island("Tide Pools",30,24,31,cells(9,26,12,23),cells(8,27,16,19,3,32),13),
        new Island("Narrows",0,1,6,cells(8,27,10,25,15,20),cells(12,23,13,22,16,19),14)
    };
    int mode,stage,opener,turn,side,ready,outcome=PLAY;
    int[] units,score={0,0};
    final int[] history=new int[49];
    int from=-1,to=-1,via=-1;
    Race(int stage,int mode){
        this.mode=mode;
        reset(stage,0);
    }
    Island board(){return ISLANDS[stage];}
    boolean bot(){return side==1&&mode!=LOCAL&&outcome==PLAY;}
    boolean armed(int team){return board().shell<0 || (ready&(1<<team))!=0;}
    boolean finished(){return score[0]>=2||score[1]>=2;}
    void reset(int level,int first){
        if(mode!=LOCAL)Arrays.fill(score,0);
        stage=level;
        opener=side=first;
        units=board().spawn.clone();
        from=to=via=-1;
        turn=ready=0;
        outcome=PLAY;
        history[0]=pack();
    }
    void next(){
        if(mode==LOCAL&&!finished()&&outcome!=PLAY)reset((stage+1)%ISLANDS.length,1-opener);
    }
    int pack(){
        int v=(ready<<1)|side;
        for(int i:units)v=(v<<6)|i;
        return v;
    }
    boolean undo(){
        if(mode!=PRACTICE||turn==0)return false;
        if(outcome>=0&&outcome<2)score[outcome]--;
        turn=(turn-1)&~1;
        int v=history[turn];
        for(int i=3;i>=0;i--){units[i]=v&63;v>>=6;}
        side=v&1;
        ready=v>>1;
        outcome=PLAY;
        from=to=via=-1;
        return true;
    }
    int at(int square){
        for(int i=0;i<4;i++)if(units[i]==square)return i;
        return -1;
    }
    boolean free(int t){
        Island b=board();
        return b.cost[t]>0 && at(t)<0 && t!=b.home[side] && (t!=b.home[1-side]||armed(side));
    }
    // Shortest paths for this two-point budget contain at most two edges.
    // Record intermediate tiles so a diagonal motion bends around an obstacle.
    static final class Reach {
        final int[] cost=new int[36],via=new int[36];
    }
    void moves(int scout,Reach r){
        Arrays.fill(r.cost,0);
        Arrays.fill(r.via,-1);
        if(outcome!=PLAY||scout<0||scout>=4||scout/2!=side)return;
        int origin=units[scout];
        Island b=board();
        for(int d:DIR){
            int a=origin+d;
            if(!near(origin,a)||!free(a))continue;
            r.cost[a]=b.cost[a];
            if(b.cost[a]>1||a==b.home[1-side])continue;
            for(int dd:DIR){
                int t=a+dd;
                if(near(a,t)&&free(t)&&b.cost[t]==1){
                    r.cost[t]=2;
                    r.via[t]=a;
                }
            }
        }
    }
    boolean canMove(){
        Reach r=new Reach();
        for(int i=2*side;i<2*side+2;i++){
            moves(i,r);
            for(int c:r.cost)if(c>0)return true;
        }
        return false;
    }
    boolean move(int scout,int target){
        Reach r=new Reach();
        moves(scout,r);
        if(target<0||target>=36||r.cost[target]==0)return false;
        via=r.via[target];
        from=units[scout];
        to=units[scout]=target;
        if(board().shellAt(to))ready|=1<<side;
        int actor=side;
        side=1-side;
        int current=history[++turn]=pack();
        if(to==board().home[side]){
            score[actor]++;
            outcome=actor;
        }else{
            int repeated=0;
            for(int i=0;i<=turn;i++)if(history[i]==current)repeated++;
            if(repeated>=3 || turn==48 || !canMove())outcome=DRAW;
        }
        return true;
    }
    // Choose a real reachable tile. The captain weighs terrain and shell
    // detours. Practice uses a less precise Manhattan estimate on grass.
    int choice(){
        if(!bot())return -1;
        Reach r=new Reach();
        Island b=board();
        int best=Integer.MIN_VALUE,choice=-1;
        for(int scout=2;scout<=3;scout++){
            moves(scout,r);
            for(int t=0;t<36;t++)if(r.cost[t]>0){
                boolean mark=b.shellAt(t);
                int finish=b.home[0];
                int remaining=b.distance(side,t,armed(side)||mark);
                if(mode==PRACTICE && armed(side))
                    remaining=Math.abs(t/6-finish/6)+Math.abs(t%6-finish%6);
                int value=-100*remaining+5*r.cost[t]+(mark&&!armed(side)?48:0);
                // Prefer to occupy a rival's short route when equally fast.
                if(mode==SOLO)for(int j=0;j<2;j++){
                    int u=units[j];
                    if(b.dist[u][t]+b.dist[t][b.home[1]]==b.dist[u][b.home[1]])value+=8;
                }
                if(value>best){best=value;choice=36*scout+t;}
            }
        }
        return choice;
    }
    boolean botMove(){
        int pick=choice();
        return pick>=0&&move(pick/36,pick%36);
    }
}
