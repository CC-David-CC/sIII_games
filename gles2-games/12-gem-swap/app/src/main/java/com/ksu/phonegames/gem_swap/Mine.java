package com.ksu.phonegames.gem_swap;

import java.io.Serializable;

import java.util.Random;

/** Single-owner board. Only completePhase changes a resolving board. */
final class Mine implements Serializable {
    private static final long serialVersionUID=1;
    static final int READY=0, SHIFT=1, RETURN=2, SPARK=3, DROP=4, DEAL=5, WON=6, LOST=7;
    static final String[] NAMES={"First light","Gold room","Star vault","Emerald grotto",
        "Twin veins","Ruby route","Lanterns","Crown chamber"};
    static final int[] BUDGET={10,12,15,11,14,16,16,18};
    static final int[] GOAL={20,0,0,18,16,12,0,14};
    static final int[] COLOR={-1,-1,-1,1,2,0,-1,3};
    static final String[] LABEL={"Gems","","","Emeralds","Sapphires","Rubies","","Stars"};
    static final int[][] SOCKETS={{},{0,5,14,15,20,21,30,35},
        {0,5,7,10,14,15,20,21,25,28,30,35},{},{},
        {3,8,13,18,24,31},{6,8,10,13,15,17,18,20,22,25,27,29},
        {6,11,12,14,15,17,19,20,21,22,25,26,27,28}};
    private static final String[] OPENINGS={
        "021210212022120101001120101002220120",
        "201021120210012102101210210101021020",
        "012102201021120210201021012102120210"};
    private static final long[] SEEDS={1,301,122,126,121,123,124,120};
    final int level,types;
    final boolean practice;
    final int[] cells=new int[36],fromRow=new int[36],collected=new int[5];
    final int total;
    final Random rng;
    long sockets,hit;
    int stage,moves,removed,chain,longest,a,b;
    boolean blast,help;
    double elapsed;

    Mine(int level,boolean practice){
        this.level=level;
        this.practice=practice;
        types=level==0?3:level<3?4:5;
        rng=new Random(SEEDS[level]);
        for(int i:SOCKETS[level])sockets|=1L<<i;
        total=SOCKETS[level].length;
        if(level<OPENINGS.length)load(OPENINGS[level]);
        else deal();
    }

    int left(){return BUDGET[level]-moves;}
    int remaining(){return Long.bitCount(sockets);}
    boolean goal(){
        if(sockets!=0)return false;
        if(level==0)return removed>=GOAL[0];
        if(level==4 && collected[1]<GOAL[level])return false;
        return GOAL[level]==0 || collected[COLOR[level]]>=GOAL[level];
    }
    static int cell(float x,float y){
        if(x<18 || y<155 || x>=342 || y>=479)return -1;
        return (int)((x-18)/54)+6*(int)((y-155)/54);
    }
    static boolean neighbors(int x,int y){
        return x>=0 && x<36 && y>=0 && y<36 && Math.abs(x/6-y/6)+Math.abs(x%6-y%6)==1;
    }
    private void load(String s){for(int i=0;i<36;i++)cells[i]=s.charAt(i)-'0';}
    private void swap(int x,int y){int value=cells[x];cells[x]=cells[y];cells[y]=value;}
    private long cross(int i){
        return (63L<<(i/6*6)) | (0x41041041L<<(i%6));
    }
    /** Union masks avoid counting intersections twice. A long run triggers
     * one cross through the third jewel from the top or left. */
    long matches(boolean expand){
        long matches=0;
        for(int k=0;k<12;k++){
            int step=k<6?1:6,base=k<6?k*6:k-6;
            for(int start=0;start<6;){
                int stop=start+1;
                while(stop<6 && cells[base+start*step]==cells[base+stop*step])stop++;
                if(stop-start>=3){
                    for(int j=start;j<stop;j++)matches|=1L<<(base+j*step);
                    if(expand && stop-start>=4)matches|=cross(base+(start+2)*step);
                }
                start=stop;
            }
        }
        return matches;
    }
    private void deal(){
        for(int tries=0;tries<48;tries++){
            for(int i=0;i<36;i++){
                int c=rng.nextInt(types);
                while((i%6>=2 && cells[i-1]==c && cells[i-2]==c) ||
                      (i>=12 && cells[i-6]==c && cells[i-12]==c))c=(c+1)%types;
                cells[i]=c;
            }
            if(recommend()>=0)return;
        }
        // Fallback proven playable by MineTest. Further refills use all colors.
        load(OPENINGS[0]);
    }
    /** Hint scores only the visible match and occupied sockets. No lookahead. */
    int recommend(){
        int move=-1,best=0;
        for(int i=0;i<36;i++)for(int step=1;step<=6;step+=5){
            int j=i+step;
            if(!neighbors(i,j) || cells[i]==cells[j])continue;
            swap(i,j);
            long mask=matches(true);
            int score=Long.bitCount(mask)+15*Long.bitCount(mask&sockets);
            if(COLOR[level]>=0){
                for(long bits=mask;bits!=0;bits&=bits-1){
                    int color=cells[Long.numberOfTrailingZeros(bits)];
                    if((color==COLOR[level] || (level==4 && color==1)) && collected[color]<GOAL[level])score+=5;
                }
            }
            swap(i,j);
            if(score>best){move=i*36+j;best=score;}
        }
        return move;
    }

    boolean request(int x,int y){
        if(stage!=READY || !neighbors(x,y))return false;
        a=x;b=y;
        elapsed=0;stage=SHIFT;chain=0;
        return true;
    }
    double duration(){
        switch(stage){
            case SPARK:return .18;
            case DROP:return .23;
            case DEAL:return .5;
            default:return .14;
        }
    }
    void tick(double dt){
        if(stage==READY || stage>=WON)return;
        elapsed+=dt;
        if(elapsed<duration())return;
        elapsed=0;
        switch(stage){
            case SHIFT:
                swap(a,b);
                hit=matches(true);
                if(hit==0)stage=RETURN;
                else{moves++;spark();}
                break;
            case RETURN:swap(a,b);stage=READY;break;
            case SPARK:
                removed+=Long.bitCount(hit);
                sockets&=~hit;
                for(long m=hit;m!=0;m&=m-1)collected[cells[Long.numberOfTrailingZeros(m)]]++;
                fall();
                stage=DROP;
                break;
            case DROP:
                hit=matches(true);
                if(hit!=0 && chain<15)spark();
                else if(hit!=0 || recommend()<0){deal();hit=0;stage=DEAL;}
                else settle();
                break;
            case DEAL:settle();break;
            default:throw new IllegalStateException();
        }
    }
    private void spark(){
        blast=hit!=matches(false);
        chain++;
        longest=Math.max(longest,chain);
        stage=SPARK;
    }
    private void settle(){
        stage=goal()?WON:!practice && left()==0?LOST:READY;
    }
    private void fall(){
        for(int col=0;col<6;col++){
            int dest=30+col;
            for(int i=dest;i>=0;i-=6)if((hit&(1L<<i))==0){
                cells[dest]=cells[i];fromRow[dest]=i/6;dest-=6;
            }
            int y=-1;
            while(dest>=0){cells[dest]=rng.nextInt(types);fromRow[dest]=y--;dest-=6;}
        }
    }
}
