package com.ksu.phonegames.shape_harbor;

/** Each berth is part of the island painting. The deck carries precisely those pieces. */
final class Harbor {
    static final int CIRCLE=0, ROOF=1, BOX=2, KITE=3, STAR=4, HEART=5, ARCH=6;
    static final String[] NAMES={"Beacon Bay","Coconut Cove","Puffin Rail","Snowcap","Whirligig","Star Castle"};
    static final String[] WORDS={"circle","triangle","square","diamond","star","heart","arch"};
    // Target centres in 360 × 640 art coordinates.
    static final int[][] X={{110,110,256},{100,242,260},{85,250,91},{209,78,77},{107,107,260},{76,284,180}};
    static final int[][] Y={{264,139,158},{258,134,276},{297,294,155},{274,137,277},{151,290,241},{162,162,279}};
    static final int[][] JOBS={
        {CIRCLE,ROOF},{BOX,ROOF,STAR},{HEART,ROOF,KITE},
        {BOX,KITE},{ARCH,HEART,CIRCLE},{STAR,KITE,HEART},
        {CIRCLE,STAR},{BOX,HEART,STAR},{KITE,CIRCLE,BOX},
        {ARCH,CIRCLE},{BOX,STAR,HEART},{HEART,KITE,STAR},
        {STAR,ARCH},{KITE,BOX,HEART},{CIRCLE,HEART,STAR},
        {ROOF,KITE},{HEART,STAR,ARCH},{STAR,KITE,HEART}
    };
    int stage, trip, mask, chart;
    Harbor(int stage,int trip,int mask,int chart){
        this.stage=stage>=0 && stage<JOBS.length?stage:0;
        this.trip=trip>=0 && trip<100000?trip:0;
        this.chart=chart&((1<<JOBS.length)-1);
        this.mask=mask&full();
        if(done() && !cleared(this.stage))this.mask=0;
    }
    int island(){return stage/3;}
    int count(){return JOBS[stage].length;}
    int full(){return (1<<count())-1;}
    boolean done(){return mask==full();}
    boolean cleared(int i){return (chart&(1<<i))!=0;}
    int x(int slot){return X[island()][slot];}
    int y(int slot){return Y[island()][slot];}
    int deckX(int i){return count()==2?100+160*i:68+112*i;}
    int piece(int slot){return JOBS[stage][slot];}
    int socket(int cargo){
        int direction=(stage/3+trip)%2==0?1:-1;
        return (3*count()+stage+stage/3+trip+direction*cargo)%count();
    }
    int cargoFor(int slot){
        for(int i=0;i<count();i++)if(socket(i)==slot)return i;
        return -1;
    }
    boolean filled(int i){return (mask&(1<<i))!=0;}
    int atDeck(float x,float y){
        if(y<447 || y>581)return -1;
        for(int i=0;i<count();i++)if(!filled(socket(i)) && Math.abs(deckX(i)-x)<=56)return i;
        return -1;
    }
    int atIsland(float x,float y){
        int best=-1;
        double radius=67*67;
        for(int i=0;i<count();i++){
            if(filled(i))continue;
            double d=(x-x(i))*(x-x(i))+(y-y(i))*(y-y(i));
            if(d<radius){best=i;radius=d;}
        }
        return best;
    }
    // A miss never consumes a piece, a turn, an award or an earlier placement.
    boolean fit(int cargo,int slot){
        if(cargo<0 || cargo>=count() || slot!=socket(cargo) || filled(slot))return false;
        mask|=1<<slot;
        if(done())chart|=1<<stage;
        return true;
    }
    void open(int s){
        if(s<0 || s>=JOBS.length)return;
        trip=(trip+1)%100000;
        stage=s;
        mask=0;
    }
    void onward(){if(done())open((stage+1)%JOBS.length);}
}
