package com.ksu.phonegames.pocket_pinball;

import java.io.Serializable;

/** Coordinates are playfield units. Time advances at 240 ticks per second. */
final class Pin implements Serializable {
    static final long serialVersionUID=1;
    static final int READY=0,LIVE=1,LOCK=2,WON=3,LOST=4;
    static final int CATCH=1,BUMP=2,GOLD=4,DRAIN=8,CLEAR=16;
    static final double DT=1./240,GRAVITY=450,R=7,PAD=6,RAIL=3,RING=18,ARM=62;
    static final int[] PIVOT={88,239};
    static final int BASE=465;
    static final class Table {
        final String name;
        final int[] x,y;
        final int[][] rails;
        Table(String name,int[] x,int[] y,int[]... extra){
            this.name=name;
            this.x=x;
            this.y=y;
            int[][] common={{20,531,20,80},{20,80,295,80},{295,80,340,120},{340,120,340,531},
                {340,531,307,531},{307,531,307,174},{20,408,88,465},{307,408,239,465}};
            rails=new int[common.length+extra.length][];
            System.arraycopy(common,0,rails,0,common.length);
            System.arraycopy(extra,0,rails,common.length,extra.length);
        }
    }
    static final Table[] TABLES={
        new Table("First Lane",new int[]{139,65,250,215},new int[]{174,238,248,196}),
        new Table("Bank Lane",new int[]{221,84,264,149},new int[]{193,158,284,216},
            new int[]{177,80,183,165},new int[]{20,292,66,328}),
        new Table("Return Alley",new int[]{130,224,65,228},new int[]{120,172,306,251},
            new int[]{20,340,95,389},new int[]{307,340,242,389}),
        new Table("Orbit",new int[]{73,258,155,93},new int[]{170,196,300,248},
            new int[]{20,134,78,80},new int[]{165,80,192,114},new int[]{307,280,262,321}),
        new Table("Twin Peaks",new int[]{87,203,121,235},new int[]{240,265,344,210},
            new int[]{20,295,80,325},new int[]{307,203,249,240},new int[]{20,352,60,390})
    };
    final int stage;
    final boolean practice;
    int state=READY,balls=3,score,lit,events,magnet=-1,shots,hits,contacts,age,stall;
    boolean gold;
    double x=323.5,y=514,vx,vy;
    final double[] tilt={0,0};
    final boolean[] held={false,false};
    final int[] flash={0,0,0};
    Pin(int stage,boolean practice){this.stage=stage;this.practice=practice;}
    Table table(){return TABLES[stage];}
    boolean launch(){
        if(state!=READY)return false;
        state=LIVE;
        x=323.5;y=514;vx=0;vy=-730;
        age=stall=0;
        contacts=0;
        return true;
    }
    void clear(){held[0]=held[1]=false;}
    double endX(int i){return PIVOT[i]+(i==0?1:-1)*ARM*StrictMath.cos(.45-.89*tilt[i]);}
    double endY(int i){return BASE+ARM*StrictMath.sin(.45-.89*tilt[i]);}
    // Flight time to the touched point for a constant-speed magnetic release.
    // Use the low arc. All points on the board are within its range.
    double aimTime(double tx,double ty){
        double dx=tx-x,dy=ty-y,d2=dx*dx+dy*dy;
        double b=760*760+GRAVITY*dy;
        return Math.sqrt(2*d2/(b+Math.sqrt(b*b-GRAVITY*GRAVITY*d2)));
    }
    boolean shoot(double tx,double ty){
        if(state!=LOCK || ty>y-32 || tx<20 || tx>307 || ty<80)return false;
        double t=aimTime(tx,ty);
        vx=(tx-x)/t;
        vy=(ty-y)/t-.5*GRAVITY*t;
        state=LIVE;
        magnet=-1;
        age=stall=0;
        shots++;
        return true;
    }
    // Sample the release through the first contact with neither flipper held.
    // The scratch pin never contributes scores, sounds or saves.
    static final class Preview {
        final double[] x=new double[32],y=new double[32];
        int size;
        boolean bounced;
        private Pin probe;
        void trace(Pin source,double tx,double ty){
            size=0;
            bounced=false;
            if(source.state!=LOCK)return;
            if(probe==null || probe.stage!=source.stage)probe=new Pin(source.stage,true);
            Pin p=probe;
            p.state=LOCK;
            p.x=source.x;p.y=source.y;
            p.lit=source.lit;p.gold=source.gold;p.contacts=source.contacts;
            p.score=p.events=p.shots=0;
            p.clear();
            System.arraycopy(source.flash,0,p.flash,0,3);
            System.arraycopy(source.tilt,0,p.tilt,0,2);
            if(!p.shoot(tx,ty))return;
            int stop=(int)Math.ceil(source.aimTime(tx,ty)/DT);
            for(int tick=1;tick<=stop && size<x.length;tick++){
                double u=p.vx,v=p.vy+GRAVITY*DT;
                p.step();
                bounced=p.vx!=u || p.vy!=v;
                if(tick%5==0 || bounced || tick==stop || p.state!=LIVE){
                    x[size]=p.x;y[size]=p.y;size++;
                }
                if(bounced || p.state!=LIVE)break;
            }
        }
    }
    private void rail(double ax,double ay,double bx,double by,int bat,double omega){
        double dx=bx-ax,dy=by-ay;
        double u=Math.max(0,Math.min(1,((x-ax)*dx+(y-ay)*dy)/(dx*dx+dy*dy)));
        double px=ax+u*dx,py=ay+u*dy;
        double nx=x-px,ny=y-py,r=R+(bat<0?RAIL:PAD);
        double d2=nx*nx+ny*ny;
        if(d2>=r*r)return;
        double d=Math.sqrt(d2);
        if(d<1e-8){nx=0;ny=-1;}else{nx/=d;ny/=d;}
        x=px+nx*r;y=py+ny*r;
        double rvx=-omega*(py-ay),rvy=omega*(px-ax);
        double normal=(vx-rvx)*nx+(vy-rvy)*ny;
        if(normal>=0)return;
        if(bat>=0 && held[bat] && !held[1-bat] && tilt[bat]>=1 && ny<-.25 && age>20){
            state=LOCK;
            magnet=bat;
            vx=vy=0;
            events|=CATCH;
            clear();
            return;
        }
        double elasticity=bat>=0?.39:.70;
        vx-=(1+elasticity)*normal*nx;
        vy-=(1+elasticity)*normal*ny;
        if(bat>=0&&omega!=0&&rvy<0)hits++;
    }
    private void bumper(int i){
        double dx=x-table().x[i],dy=y-table().y[i],d2=dx*dx+dy*dy;
        int bit=1<<i;
        double r=R+RING;
        if(d2>(r+1)*(r+1))contacts&=~bit;
        if(d2>=r*r)return;
        double d=Math.sqrt(d2);
        double nx=d==0?0:dx/d,ny=d==0?-1:dy/d;
        x=table().x[i]+nx*r;
        y=table().y[i]+ny*r;
        double speed=vx*nx+vy*ny;
        if(speed>=0)return;
        double kick=.75*-speed;
        if((contacts&bit)==0 && flash[i]==0){
            kick=Math.max(kick,300);
            flash[i]=38;
            score+=(lit&bit)==0?100:25;
            lit|=bit;
            events|=BUMP;
        }
        contacts|=bit;
        vx+=(kick-speed)*nx;
        vy+=(kick-speed)*ny;
    }
    private void cap(){
        double v=vx*vx+vy*vy;
        if(v>830*830){
            double scale=830/Math.sqrt(v);
            vx*=scale;vy*=scale;
        }
    }
    private void serve(boolean drained){
        if(drained){
            if(!practice)balls--;
            events|=DRAIN;
        }
        state=balls==0?LOST:READY;
        x=323.5;y=514;vx=vy=0;
        age=stall=0;
        clear();
        for(int i=0;i<3;i++)flash[i]=0;
        tilt[0]=tilt[1]=0;
    }
    void step(){
        if(state!=LIVE)return;
        age++;
        for(int i=0;i<3;i++)if(flash[i]>0)flash[i]--;
        cap();
        x+=vx*DT;
        y+=(vy+.5*GRAVITY*DT)*DT;
        vy+=GRAVITY*DT;
        for(int[] wall:table().rails)rail(wall[0],wall[1],wall[2],wall[3],-1,0);
        for(int i=0;i<3;i++)bumper(i);
        for(int i=0;i<2;i++){
            double old=tilt[i];
            tilt[i]=held[i]?Math.min(1,old+1./24):Math.max(0,old-1./28);
            rail(PIVOT[i],BASE,endX(i),endY(i),i,(i==0?-.89:.89)*(tilt[i]-old)/DT);
            if(state==LOCK)return;
        }
        cap();
        double dx=x-table().x[3],dy=y-table().y[3];
        if(!gold && dx*dx+dy*dy<=18*18){
            gold=true;
            score+=500;
            events|=GOLD;
        }
        if(lit==7){
            state=WON;
            score+=practice?0:100*(balls-1);
            events|=CLEAR;
            clear();
            return;
        }
        if(y>510&&x<307){serve(true);return;}
        if(x>307&&y>505&&vy>0){serve(false);return;}
        stall=vx*vx+vy*vy<22*22?stall+1:0;
        if(stall>240||age>240*36)serve(false);
    }
}
