package com.ksu.phonegames.shadow_patrol;

import java.io.Serializable;

/** Every legal action moves time forward a single patrol beat. */
final class Gallery implements Serializable {
    private static final long serialVersionUID=1;
    static final int LIVE=0,LIT=1,SWEPT=2,ESCAPED=3;
    static final int UP=-7,RIGHT=1,DOWN=7,LEFT=-1,WAIT=0;
    static final class Patrol {
        final int first,dir,steps,offset;
        Patrol(int first,int last,int offset){
            if(first/7!=last/7 && first%7!=last%7)throw new IllegalArgumentException();
            this.first=first;
            dir=Integer.signum(last-first)*(first/7==last/7?1:7);
            steps=(last-first)/dir;
            this.offset=offset;
        }
        int period(){return 2*(steps+1);}
        int pos(int t){
            int p=(t+offset)%period();
            return first+dir*Math.min(p,period()-1-p);
        }
        int face(int t){
            return (t+offset)%period()<=steps?dir:-dir;
        }
    }
    static final class Room {
        final String name,hint,tiles;
        final Patrol[] guards;
        final int start,exit,seal,period;
        final long[] danger;
        final boolean[] solid=new boolean[49];
        final int[] walls;
        Room(String name,String hint,String tiles,Patrol... guards){
            this.name=name;this.hint=hint;
            this.tiles=tiles.replace("/","");
            if(this.tiles.length()!=49)throw new IllegalArgumentException(name);
            this.guards=guards;
            start=this.tiles.indexOf('S');
            exit=this.tiles.indexOf('E');
            seal=this.tiles.indexOf('*');
            int count=0;
            for(int i=0;i<49;i++){
                char v=this.tiles.charAt(i);
                solid[i]=v=='P'||v=='#';
                if(solid[i])count++;
            }
            walls=new int[count];
            for(int i=0,j=0;i<49;i++)if(solid[i])walls[j++]=i;
            int p=1;
            for(Patrol patrol:guards){
                int cycle=patrol.period();
                int n=p;
                while(n%cycle!=0)n+=p;
                p=n;
            }
            period=p;
            danger=new long[p];
            for(int t=0;t<p;t++){
                long occupied=0;
                for(Patrol g:guards){
                    int src=g.pos(t);
                    if(solid[src] || (occupied&(1L<<src))!=0)
                        throw new IllegalArgumentException("Invalid patrol "+name+" at "+src);
                    occupied|=1L<<src;
                    for(int i=0;i<49;i++)if(!solid[i]&&lit(src,g.face(t),i))danger[t]|=1L<<i;
                }
            }
            if(start<0||exit<0||seal<0||dangerous(start,0))throw new IllegalArgumentException("Entrance "+name);
        }
        boolean dangerous(int tile,int t){
            return (danger[t%period]&(1L<<tile))!=0;
        }
        boolean lit(int from,int dir,int tile){
            if(tile==from)return true;
            int dx=tile%7-from%7,dy=tile/7-from/7;
            int front=dx*(dir%7)+dy*(dir/7);
            double distance=Math.hypot(dx,dy);
            if(distance>3.2 || front<distance*Math.cos(Math.toRadians(35)))return false;
            return cast(from,dx/distance,dy/distance)>=distance;
        }
        // Both the board fan and tile-center test stop at the nearest closed slab.
        // Tile centers sit at integer coordinates. A corner touch blocks light.
        double cast(int origin,double dx,double dy){
            double x=origin%7,y=origin/7;
            double end=3.2;
            if(dx!=0)end=Math.min(end,(dx>0?6.5-x:-.5-x)/dx);
            if(dy!=0)end=Math.min(end,(dy>0?6.5-y:-.5-y)/dy);
            for(int i:walls){
                double ax=i%7-x,ay=i/7-y;
                if(dx==0 && ax!=0 || dy==0 && ay!=0)continue;
                double nx=dx==0?-100:(ax-Math.copySign(.5,dx))/dx;
                double fx=dx==0?100:(ax+Math.copySign(.5,dx))/dx;
                double ny=dy==0?-100:(ay-Math.copySign(.5,dy))/dy;
                double fy=dy==0?100:(ay+Math.copySign(.5,dy))/dy;
                double near=Math.max(nx,ny);
                if(near>=0 && near<=Math.min(fx,fy)+1e-9)end=Math.min(end,near);
            }
            return end;
        }
    }
    static final Room[] ROOMS={
        new Room("Pillar Hall","Stay behind the pillars.",
            "...E.../.#...#./..P.P../...P.../......./.#...#./.*.S...",
            new Patrol(29,33,2),new Patrol(15,22,0)),
        new Room("Side Passage","Wait for a gap in the patrol.",
            ".....E./..#..../..#..P./..#..../......./.P..##./.S....*",
            new Patrol(31,34,0),new Patrol(25,4,1)),
        new Room("Central Court","Choose a side around the court.",
            ".E...../.....#./.P.#.../...#.../...#.../......./*....S.",
            new Patrol(9,11,2),new Patrol(19,40,4)),
        new Room("Lantern Walk","Watch for turns at each end.",
            "....E../.#.P.#./......./.P.#.P./......./.#.P.#./..S...*",
            new Patrol(14,20,1),new Patrol(34,28,2)),
        new Room("Twin Wings","The side aisles offer shelter.",
            "...E.../.P...P./...#.../.*...../..#.#../.P...P./...S...",
            new Patrol(7,35,4),new Patrol(13,41,2),new Patrol(0,2,3)),
        new Room("Moon Vault","Watch both sweeps before crossing.",
            ".E.*#../...P.../.#...#./......./.#.P.#./......./..#..S.",
            new Patrol(14,0,0),new Patrol(22,26,2),new Patrol(36,40,3))
    };
    final int stage;
    final boolean practice;
    int position,turn,state;
    boolean seal;
    private final int[] history=new int[256];
    private int size;
    Gallery(int level,boolean practice){
        stage=level;
        this.practice=practice;
        position=room().start;
    }
    Room room(){return ROOMS[stage];}
    boolean valid(int tile){
        return tile>=0 && tile<49 && !room().solid[tile] &&
            Math.abs(tile%7-position%7)+Math.abs(tile/7-position/7)<=1;
    }
    boolean move(int tile){
        if(state!=LIVE || !valid(tile))return false;
        if(practice){
            history[turn%history.length]=position+(seal?64:0);
            size=Math.min(size+1,history.length);
        }
        position=tile;
        if(room().dangerous(tile,turn))state=LIT;
        else if(room().dangerous(tile,turn+1))state=SWEPT;
        turn++;
        if(state==LIVE){
            if(position==room().seal)seal=true;
            if(position==room().exit)state=ESCAPED;
        }
        return true;
    }
    boolean undo(){
        if(!practice || size==0)return false;
        int old=history[--turn%history.length];
        size--;
        state=LIVE;
        seal=old>=64;
        position=old%64;
        return true;
    }
}
