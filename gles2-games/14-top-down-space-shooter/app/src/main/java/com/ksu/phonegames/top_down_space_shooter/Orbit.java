package com.ksu.phonegames.top_down_space_shooter;

import java.io.Serializable;

final class Orbit implements Serializable{
    static final int[] COUNT={6,6,8,8,1};
    static final int BURST=1,DAMAGE=2,WARN=4,FIRE=8;
    static final double DT=1./120;
    static final int LINE=505;
    static final class Body implements Serializable{
        double x,y,vx,vy,alarm,next,aim;
        int hp;
        boolean live;
    }
    static Body[] pool(int n){
        Body[] b=new Body[n];
        for(int i=0;i<n;i++)b[i]=new Body();
        return b;
    }
    final Body[] drones=pool(8), stars=pool(48), rays=pool(12), orbs=pool(36);
    final boolean practice;
    int stage,lives=3,spawned,cleared,points,signal;
    boolean won,lost;
    double x,target,time,shield,clock,fire;
    Orbit(int stage,boolean practice){
        this.practice=practice;
        next(stage);
    }
    void next(int level){
        stage=level;
        won=lost=false;
        spawned=cleared=signal=0;
        time=clock=0;fire=.32;shield=1;
        x=target=180;
        for(Body[] pool:new Body[][]{drones,stars,rays,orbs})for(Body b:pool)b.live=false;
    }
    void steer(double aim){target=Math.min(339,Math.max(21,aim));}
    static double sq(double v){return v*v;}
    static boolean near(double x,double y,Body b,double r){return sq(b.x-x)+sq(b.y-y)<=r*r;}
    int radius(){return stage==4?32:15;}
    void advance(double seconds){
        clock+=seconds*(practice?.75:1);
        while(clock>=DT && !won && !lost){clock-=DT;step();}
    }
    private void add(Body[] pool,double x,double y,double vx,double vy){
        for(Body b:pool)if(!b.live){
            b.live=true;b.x=x;b.y=y;b.vx=vx;b.vy=vy;return;
        }
    }
    private void damage(){
        if(shield>0)return;
        lives--;shield=1.6;signal|=DAMAGE;
        if(lives<=0)lost=true;
    }
    private void burst(Body b){
        for(int i=0;i<10;i++){
            double a=2*Math.PI*i/10;
            add(stars,b.x,b.y,80*Math.cos(a),80*Math.sin(a));
        }
        signal|=BURST;
    }
    private void spawn(int i){
        Body d=drones[i];
        d.live=true;d.y=104;d.x=49+((i*3+stage)%6)*52;
        d.alarm=0;d.next=time+1.45+i*.22;
        d.hp=stage==4?14:stage==3?2:1;
    }
    private void drift(Body d,int i){
        double a=time+i*2.1;
        switch(stage){
            case 0:
                d.y+=DT*(i<2?58:83);
                if(d.y<240)d.x+=Math.signum(x-d.x)*DT*Math.min(35,Math.abs(x-d.x)*.6);
                if(d.y>535){d.y=104;d.x=45+54*(i%6);}
                break;
            case 1:
                d.x=47+i*53+19*Math.sin(a*1.32);
                d.y=142+49*(i%2)+15*Math.sin(a);
                break;
            case 2:
                int phase=(int)(time/3)%3;
                double tx=phase==0?40+40*i:phase==1?60+80*(i%4):102+156*(i%2);
                double ty=phase==0?130+Math.abs(i-3.5)*29:phase==1?135+i/4*66:121+i/2*48;
                d.x+=(tx-d.x)*2.5*DT;d.y+=(ty-d.y)*2.5*DT;
                break;
            case 3:
                d.x=180+128*Math.cos(time*.74+i*Math.PI/4);
                d.y=193+78*Math.sin(time*.74+i*Math.PI/4);
                break;
            default:
                d.x=180+113*Math.sin(time*.9);
                d.y=165+30*Math.sin(time*.55);
        }
        if(stage==0 || (stage==2 && i%2==0) || (stage==3 && i%2!=0))return;
        if(d.alarm>0){
            d.alarm-=DT;
            if(d.alarm<=0){
                double speed=stage==4?198:175;
                double vy=speed;
                double vx=(d.aim-d.x)*speed/(LINE-d.y);
                add(orbs,d.x,d.y,vx,vy);
                if(stage==4){
                    add(orbs,d.x,d.y,vx-58,vy);
                    add(orbs,d.x,d.y,vx+58,vy);
                }
                d.next=time+(stage==4?1.22:2.35);
            }
        }else if(time>=d.next){
            d.alarm=.78;
            d.aim=stage==2?d.x:x;
            signal|=WARN;
        }
    }
    private void step(){
        time+=DT;
        shield=Math.max(0,shield-DT);
        x+=Math.max(-560*DT,Math.min(560*DT,target-x));
        double delay=stage==0?.85:stage==1?.54:.22;
        if(spawned<COUNT[stage] && time>=.54+delay*spawned)spawn(spawned++);
        for(int i=0;i<spawned;i++)if(drones[i].live)drift(drones[i],i);
        for(Body b:stars)if(b.live){
            b.x+=b.vx*DT;b.y+=b.vy*DT;
            b.vx*=.967;b.vy*=.967;
            if(sq(b.vx)+sq(b.vy)<190)b.live=false;
        }
        for(Body b:orbs)if(b.live){
            b.x+=b.vx*DT;b.y+=b.vy*DT;
            if(near(x,LINE,b,15)){
                b.live=false;
                damage();if(lost)return;
            }else if(b.x< -10 || b.x>370 || b.y>548)b.live=false;
        }
        for(Body b:drones)if(b.live && near(x,LINE,b,radius()+9)){
            damage();if(lost)return;
            b.y=104;
        }
        fire-=DT;
        if(fire<=0){
            add(rays,x,LINE-17,0,-525);
            signal|=FIRE;
            fire=.152;
        }
        for(Body b:rays)if(b.live){
            b.y+=b.vy*DT;
            if(b.y<65){b.live=false;continue;}
            for(Body d:drones)if(d.live && near(b.x,b.y,d,radius()+4)){
                b.live=false;
                points+=10;
                if(--d.hp==0){
                    d.live=false;
                    burst(d);cleared++;points+=40;
                    if(cleared==COUNT[stage]){won=true;return;}
                }
                break;
            }
        }
    }
}
