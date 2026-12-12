package com.ksu.phonegames.brick_breaker;

import java.io.Serializable;

final class Wall implements Serializable {
    private static final long serialVersionUID=1;
    static final String[][] MAP={
        {"########","########","########","........"},
        {"########","##.##.##","###..###","##.##.##"},
        {"########","##....##","##.##.##","##....##"},
        {"########","#..##..#","#......#","##....##"},
        {"########",".######.","..####..","...##..."}
    };
    static final int LEFT=12, RIGHT=348, TOP=82, CATCH=504, R=6;
    static final int SERVE=0, LIVE=1, WON=2, LOST=3;
    static final int LAUNCH=1, RETURN=2, HIT=4, BURST=8, FALL=16;
    static final double EPS=1e-8;
    final int stage,half;
    final boolean practice;
    final boolean[] alive=new boolean[32];
    final double speed;
    double x=180,y=CATCH,vx,vy,paddle=180;
    int lives=3,state=SERVE,score,left,returns,dry,combo,events,broken;
    boolean charged;
    static int cx(int i){return 33+i%8*42;}
    static int cy(int i){return 133+i/8*30;}
    Wall(int stage,boolean practice){
        this.stage=stage;
        this.practice=practice;
        speed=(380+stage*38)*(practice?.70:1);
        half=practice?63:49;
        for(int i=0;i<32;i++){
            alive[i]=MAP[stage][i/8].charAt(i%8)=='#';
            if(alive[i])left++;
        }
    }
    void drag(double target){
        if(state>=WON)return;
        paddle=Math.max(LEFT-R+half,Math.min(RIGHT+R-half,target));
        if(state==SERVE)x=paddle;
    }
    // Pick the lowest live tile in the nearest column, with a small bias
    // away from the previous empty vertical return.
    int target(){
        int k=-1;
        double best=Double.MAX_VALUE;
        for(int i=0;i<32;i++)if(alive[i]){
            double d=Math.abs(x-cx(i))-.12*cy(i);
            if(d<best){k=i;best=d;}
        }
        return k;
    }
    void aim(){
        int k=target();
        double dx=cx(k)-x,dy=cy(k)-y;
        double scale=speed/Math.hypot(dx,dy);
        vx=dx*scale;vy=dy*scale;
    }
    void launch(){
        if(state!=SERVE)return;
        state=LIVE;
        aim();
        events|=LAUNCH;
    }
    double landing(){
        if(state!=LIVE || vy<=0 || y<=cy(31)+17 || y>CATCH)return -1;
        double width=RIGHT-LEFT;
        double offset=(x-LEFT+(CATCH-y)*vx/vy)%(width*2);
        if(offset<0)offset+=width*2;
        return LEFT+Math.min(offset,2*width-offset);
    }
    private void rebound(){
        double fraction=(x-paddle)/half;
        charged=Math.abs(fraction)<=.30;
        returns++;
        dry++;
        combo=0;
        if(left<=3 || dry>=2 || (charged && Math.abs(fraction)<.07)){
            aim();
        }else{
            vx=speed*Math.max(-.78,Math.min(.78,fraction*.78));
            vy=-Math.sqrt(speed*speed-vx*vx);
        }
        events|=RETURN;
    }
    private void destroy(int i){
        if(i<0 || i>=32 || !alive[i])return;
        alive[i]=false;
        left--;
        score+=10+Math.min(5,combo++)*5;
        broken|=1<<i;
    }
    private void strike(int i){
        dry=0;
        destroy(i);
        events|=HIT;
        if(charged){
            events|=BURST;
            destroy(i-8);destroy(i+8);
            if(i%8>0)destroy(i-1);
            if(i%8<7)destroy(i+1);
            charged=false;
        }
        if(left==0){
            state=WON;
            score+=lives*50;
        }
    }
    private void miss(){
        events|=FALL;
        charged=false;
        combo=dry=0;
        if(!practice && --lives==0){state=LOST;return;}
        state=SERVE;
        x=paddle;y=CATCH;vx=vy=0;
    }
    // Ray against a brick expanded by the exact half-size of the square gem.
    // Return the first time of entry and combine simultaneous contact axes.
    void step(double seconds){
        if(state!=LIVE)return;
        for(int n=0;n<32 && seconds>EPS && state==LIVE;n++){
            double tx=vx>0?(RIGHT-x)/vx:vx<0?(LEFT-x)/vx:Double.POSITIVE_INFINITY;
            double ty=vy<0?(TOP-y)/vy:(544-y)/vy;
            double t=Math.min(tx,ty);
            boolean flipX=tx<=t+EPS,flipY=ty<=t+EPS;
            int tile=-1;
            boolean caught=false;
            if(vy>0 && y<=CATCH){
                double contact=(CATCH-y)/vy;
                if(contact<=t+EPS && Math.abs(x+vx*contact-paddle)<=half+R){
                    caught=true;
                    t=contact;
                }
            }
            double dist=Double.MAX_VALUE;
            if(Math.min(y,y+vy*seconds)<=cy(31)+17){
                for(int i=0;i<32;i++)if(alive[i]){
                    double dx=cx(i)-x,dy=cy(i)-y;
                    if(vx==0 && Math.abs(dx)>=25)continue;
                    double nearX=vx==0?Double.NEGATIVE_INFINITY:(dx-Math.copySign(25,vx))/vx;
                    double farX=vx==0?Double.POSITIVE_INFINITY:(dx+Math.copySign(25,vx))/vx;
                    double nearY=(dy-Math.copySign(17,vy))/vy;
                    double farY=(dy+Math.copySign(17,vy))/vy;
                    double enter=Math.max(nearX,nearY);
                    if(enter< -EPS || enter>t+EPS || enter>seconds+EPS ||
                        enter>=Math.min(farX,farY)-EPS)continue;
                    double d=Math.abs(dx-vx*enter)+Math.abs(dy-vy*enter);
                    if(enter<t-EPS){
                        flipX=flipY=false;
                        dist=Double.MAX_VALUE;
                    }
                    flipX|=nearX>=enter-EPS;
                    flipY|=nearY>=enter-EPS;
                    if(d<dist){tile=i;dist=d;}
                    t=Math.max(0,enter);
                    caught=false;
                }
            }
            double dt=Math.min(t,seconds);
            x+=vx*dt;y+=vy*dt;
            if(t>seconds)break;
            seconds-=dt;
            if(caught){y=CATCH;rebound();continue;}
            if(y>=544-EPS){miss();break;}
            if(flipX)vx=-vx;
            if(flipY)vy=-vy;
            if(tile>=0)strike(tile);
        }
    }
}
