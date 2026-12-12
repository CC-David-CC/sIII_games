package com.ksu.phonegames.garden_defense;

import java.io.Serializable;


/** One coordinate system for the trail, sprinkler ranges and taps. */
final class Garden implements Serializable {
    private static final long serialVersionUID=1L;
    static final String[] NAMES={"Clover Bend","Pepper Patch","Moon Orchards"};
    static final int BUILD=0,RUN=1,LOST=2,WON=3;
    static final int FAST=1,LONG=2;
    static final int[] COST={0,10,15},RANGE={0,62,107},COOL={0,25,70};
    static final int[] HEALTH={3,1,9},SPEED={85,146,62};
    static final int STEP=46, X=42,Y=119;
    static final String[][] MAP={
        {"00 50 52 12 14 64 66","06 66 64 04 02 52 50 00","11 31 41 23 43 15 35 55"},
        {"00 04 24 22 42 46 66","60 20 24 64 66 06 02","11 31 51 13 33 53 15 35 55"},
        {"03 23 20 60 62 42 46 06","06 02 22 24 64 60 00","11 31 51 33 53 15 35 55"}
    };
    // Runners can overtake armor, changing priority even between two sprays.
    static final String[][] ORDERS={
        {"000000","010101010","02020202","012021220112"},
        {"00110011","111000111000","2002200202","221112201100"},
        {"2001001","110011100111","2200200200","221112022112"}
    };
    static final int[][] DELAY={{53,44,50,28},{48,32,42,30},{48,27,38,28}};
    static int x(String cell){return X+(cell.charAt(0)-'0')*STEP;}
    static int y(String cell){return Y+(cell.charAt(1)-'0')*STEP;}

    static final class Plot implements Serializable {
        final int x,y;
        int type,cooldown,flash;
        boolean boosted;
        double tx,ty;
        Plot(String cell){x=x(cell);y=y(cell);}
        int value(){return COST[type]+(boosted?10:0);}
        int range(){return RANGE[type];}
        boolean covers(Bug b){
            double dx=x-b.x,dy=y-b.y;
            return dx*dx+dy*dy<=range()*range();
        }
    }
    static final class Bug implements Serializable {
        int kind,hp,segment,hit;
        double x,y,d;
        boolean live(){return hp>0;}
    }
    static final class Path implements Serializable {
        final int[] x,y,length;
        final int total;
        Path(String spec){
            String[] cells=spec.split(" ");
            int n=cells.length;
            x=new int[n];y=new int[n];length=new int[n];
            for(int i=0;i<n;i++){
                x[i]=x(cells[i]);y[i]=y(cells[i]);
                if(i>0)length[i]=length[i-1]+Math.abs(x[i]-x[i-1])+Math.abs(y[i]-y[i-1]);
            }
            total=length[n-1];
        }
        void position(Bug b){
            int i=b.segment;
            while(length[i+1]<b.d)i++;
            b.segment=i;
            double f=(b.d-length[i])/(length[i+1]-length[i]);
            b.x=x[i]+(x[i+1]-x[i])*f;
            b.y=y[i]+(y[i+1]-y[i])*f;
        }
    }

    final int level;
    final Plot[] plots;
    final Bug[] bugs=new Bug[12];
    final Path[] trails=new Path[2];
    int state,wave,water=25,vault=3,spawned,kills,elapsed,leak,slow;
    int beforeVault=3;
    boolean rainReady,spray;
    double remainder;
    Garden(int level){
        this.level=level;
        for(int i=0;i<2;i++)trails[i]=new Path(MAP[level][i]);
        String[] cells=MAP[level][2].split(" ");
        plots=new Plot[cells.length];
        for(int i=0;i<cells.length;i++)plots[i]=new Plot(cells[i]);
        for(int i=0;i<bugs.length;i++)bugs[i]=new Bug();
    }
    String order(){return ORDERS[level][wave];}
    Path path(){return trails[wave/2];}
    int health(int kind){return HEALTH[kind]+(kind==2?level+wave:level>0 || wave==3?1:0);}
    int spot(float x,float y){
        int best=-1;
        float distance=27*27;
        for(int i=0;i<plots.length;i++){
            Plot p=plots[i];
            float d=(x-p.x)*(x-p.x)+(y-p.y)*(y-p.y);
            if(d<distance){best=i;distance=d;}
        }
        return best;
    }
    boolean buy(int i,int type){
        if((state!=BUILD && state!=RUN) || i<0 || i>=plots.length || type<1 || type>2)return false;
        Plot p=plots[i];
        int price=p.type==0?COST[type]:10;
        if(water<price || p.boosted || (p.type!=0 && p.type!=type))return false;
        water-=price;
        if(p.type==0)p.type=type;
        else p.boosted=true;
        return true;
    }
    boolean refund(int i){
        if(state!=BUILD || i<0 || i>=plots.length || plots[i].type==0)return false;
        Plot p=plots[i];
        water+=p.value();
        p.type=0;p.boosted=false;
        return true;
    }
    private void clearField(){
        for(Plot p:plots)p.flash=p.cooldown=0;
        for(Bug b:bugs)b.hp=b.hit=b.segment=0;
        remainder=0;
        elapsed=spawned=slow=leak=kills=0;
        spray=false;
        rainReady=true;
    }
    void start(){
        if(state!=BUILD)return;
        clearField();
        beforeVault=vault;
        state=RUN;
    }
    void retry(){
        if(state!=LOST && state!=RUN)return;
        vault=beforeVault;
        clearField();
        state=BUILD;
    }
    boolean rain(){
        if(!rainReady || state!=RUN)return false;
        rainReady=false;
        slow=180;
        return true;
    }
    void advance(double dt){
        if(state!=RUN)return;
        remainder+=dt*60;
        while(remainder>=1 && state==RUN){
            remainder--;
            tick();
        }
    }
    Bug target(Plot p){
        Bug goal=null;
        for(Bug b:bugs)if(b.live() && (goal==null || b.d>goal.d) && p.covers(b))goal=b;
        return goal;
    }
    private void tick(){
        if(leak>0)leak--;
        if(spawned<order().length() && elapsed>=spawned*DELAY[level][wave]){
            Bug b=bugs[spawned];
            b.kind=order().charAt(spawned++)-'0';
            b.hp=health(b.kind);
            b.d=0;
        }
        elapsed++;
        Path path=path();
        for(Bug b:bugs)if(b.live()){
            if(b.hit>0)b.hit--;
            b.d+=SPEED[b.kind]*(slow>0?.40:1)/60;
            if(b.d>=path.total){
                b.hp=0;leak=35;
                if(--vault==0){state=LOST;return;}
            }else path.position(b);
        }
        if(slow>0)slow--;
        for(Plot p:plots)if(p.type!=0){
            if(p.flash>0)p.flash--;
            if(p.cooldown>0 && --p.cooldown>0)continue;
            Bug target=target(p);
            if(target==null)continue;
            p.cooldown=COOL[p.type];
            p.tx=target.x;p.ty=target.y;
            p.flash=8;
            spray=true;
            int damage=p.type*(p.boosted?2:1);
            target.hit=6;
            target.hp-=damage;
            if(!target.live())kills++;
        }
        if(spawned==order().length()){
            for(Bug b:bugs)if(b.live())return;
            if(wave==3)state=WON;
            else {
                water+=10;
                wave++;
                clearField();
                state=BUILD;
            }
        }
    }
}
