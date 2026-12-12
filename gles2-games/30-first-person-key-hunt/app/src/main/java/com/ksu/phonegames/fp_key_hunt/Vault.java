package com.ksu.phonegames.fp_key_hunt;

import java.io.Serializable;
import java.util.Arrays;

final class Vault implements Serializable {
    static final long serialVersionUID=1;
    static final int STEP=1,KEY=2,CRYSTAL=4,LOCKED=8,ESCAPE=16,BLOCK=32;
    static final int[] DIR={-12,1,12,-1};
    static final double HALF=Math.PI*.5,DT=1./120,RADIUS=.245;
    static final class Room {
        final String name,cells;
        final int start,key,door,gem,color;
        final int[] toKey,toDoor;
        Room(String name,int color,String... rows){
            this.name=name;
            this.color=color;
            StringBuilder joined=new StringBuilder();
            for(String row:rows){
                if(row.length()!=12)throw new IllegalArgumentException(row);
                joined.append(row);
            }
            cells=joined.toString();
            start=cells.indexOf('S');key=cells.indexOf('K');door=cells.indexOf('D');gem=cells.indexOf('*');
            if(cells.length()!=144 || Math.min(Math.min(start,key),Math.min(door,gem))<0)
                throw new IllegalArgumentException(name);
            toDoor=distance(door);
            toKey=distance(key);
        }
        boolean solid(int t){
            if(t<0||t>=144)return true;
            char c=cells.charAt(t);
            return c=='#'||c=='L'||c=='D';
        }
        int[] distance(int goal){
            int[] queue=new int[144],cost=new int[144];
            Arrays.fill(cost,999);
            int head=0,tail=0;
            queue[tail++]=goal;cost[goal]=0;
            while(head<tail){
                int t=queue[head++];
                for(int d:DIR){
                    int n=t+d;
                    if(!solid(n)&&cost[n]==999){
                        cost[n]=cost[t]+1;
                        queue[tail++]=n;
                    }
                }
            }
            return cost;
        }
    }
    static final Room[] ROOMS={
        new Room("Courtyard Hut",0x3aa99a,
            "##D#########","#.........*#","#..L.......#","#..........#",
            "#..#######.#","#..#.....#.#","#..#..K..#.#","#..#.....#.#",
            "#..###.###.#","#..........#","#......S...#","############"),
        new Room("Twin Rooms",0xbf7089,
            "############","#D....#..*L#","#.....#...##","#..L..#..L.#",
            "#.....#....#","#.#####.####","#.....#....#","#..K..#....#",
            "#.....#....#","####.##....#","#......S...#","############"),
        new Room("Tower Ring",0x9573ce,
            "############","#*........D#","#..LLLLLL..#","#..LLLLLL..#",
            "#..LLLLLL..#","#..LLLLLL..#","#..........#","#...S......#",
            "#..........#","#.....#K#..#","#.....###..#","############"),
        new Room("Glass Garden",0x39a1cc,
            "############","#.K..#.....#","#..L.#.LLL.#","####...#...#",
            "#....###.#.#","#.LL..#..#D#","#..#..#.####","##.##...#.*#",
            "#...###.#..#","#.L.....##.#","#.S.###....#","############"),
        new Room("Amber Arch",0xe4864a,
            "############","#...L.....K#","#.#.###.####","#.#.....#.*#",
            "#.#####.#..#","#...L...##.#","###.#.#....#","#D..#.#.L..#",
            "#####.###.##","#..S..#....#","#..........#","############"),
        new Room("Moon Keep",0x497ace,
            "############","#....L....D#","#.##.L.#.#.#","#..#...#...#",
            "##.#.###.###","#*.#...#..K#","####.#.#####","#....#.....#",
            "#.######.L.#","#.S....#...#","#..LL....#.#","############")
    };
    final int stage;
    final boolean guide;
    double x,z,angle,elapsed,walk,bob,remaining,ax,az,spin;
    // A stick gesture has a fixed world reference. Using the changing camera
    // as its reference would turn a sustained sideways drag into circles.
    boolean assisted=true;
    double stickAngle,strideAngle;
    int events,steps;
    boolean key,gem,won,locked;
    Vault(int level,boolean guide){
        this.stage=level;
        this.guide=guide;
        x=room().start%12+.5;
        z=room().start/12+.5;
    }
    Room room(){return ROOMS[stage];}
    int tile(){return (int)x+12*(int)z;}
    int heading(){return (int)(Math.round(angle/HALF)&3);}
    boolean busy(){return remaining>0||spin!=0;}
    void turn(int sign){
        if(!busy()&&!won)spin=(Math.round(angle/HALF)+sign)*HALF-angle;
    }
    void beginStick(){stickAngle=angle;}
    private void face(double target,double rate){
        double gap=Math.IEEEremainder(target-angle,2*Math.PI);
        double step=Math.copySign(Math.min(Math.abs(gap),rate*DT),gap);
        angle=Math.IEEEremainder(angle+step,2*Math.PI);
    }
    void look(double delta){
        if(!won && !busy())angle=Math.IEEEremainder(angle+delta,2*Math.PI);
    }
    void stride(int direction){
        if(busy()||won)return;
        int cardinal=(direction+heading())&3;
        strideAngle=cardinal*HALF;
        int d=DIR[cardinal];
        int t=tile()+d;
        if(t==room().door && key)t=tile();
        else if(room().solid(t)){
            if(t==room().door&&!key)events|=LOCKED;
            else events|=BLOCK;
            return;
        }
        ax=t%12+.5-x;
        az=t/12+.5-z;
        remaining=Math.hypot(ax,az);
        if(remaining>0){ax/=remaining;az/=remaining;}
    }
    int hint(){
        int[] dist=key?room().toDoor:room().toKey;
        int t=tile();
        if(dist[t]==0)return -1;
        for(int i=0;i<4;i++)if(dist[t+DIR[i]]<dist[t])return (4+i-heading())&3;
        return -1;
    }
    boolean blocked(double a,double b){
        if(a<RADIUS||b<RADIUS||a>=12-RADIUS||b>=12-RADIUS)return true;
        for(int r=(int)(b-RADIUS);r<=(int)(b+RADIUS);r++)
            for(int c=(int)(a-RADIUS);c<=(int)(a+RADIUS);c++){
                if(!room().solid(r*12+c))continue;
                double dx=Math.max(0,Math.max(c-a,a-c-1));
                double dz=Math.max(0,Math.max(r-b,b-r-1));
                if(dx*dx+dz*dz<RADIUS*RADIUS)return true;
            }
        return false;
    }
    double range(int t){return Math.hypot(x-(t%12+.5),z-(t/12+.5));}
    void tick(double right,double forward){tick(right,forward,false);}
    void tick(double right,double forward,boolean looking){
        if(won)return;
        elapsed+=DT;
        if(spin!=0){
            double portion=Math.copySign(Math.min(Math.abs(spin),8*DT),spin);
            angle+=portion;
            spin-=portion;
            if(spin==0)angle=Math.IEEEremainder(angle,2*Math.PI);
            return;
        }
        double dx=0,dz=0;
        if(remaining>0){
            if(assisted)face(strideAngle,10.5);
            double amount=Math.min(remaining,3.25*DT);
            dx=amount*ax;dz=amount*az;
            remaining-=amount;
        }else{
            double length=Math.hypot(right,forward);
            if(length>.09){
                double step=DT*2.85/Math.max(1,length);
                double reference=assisted?stickAngle:angle;
                dx=(right*Math.cos(reference)+forward*Math.sin(reference))*step;
                dz=(right*Math.sin(reference)-forward*Math.cos(reference))*step;
                if(assisted&&!looking){
                    double target=Math.atan2(dx,-dz);
                    face(target,7.0);
                    double pace=.35+.65*Math.max(0,Math.cos(target-angle));
                    dx*=pace;dz*=pace;
                }
            }
        }
        double oldX=x,oldZ=z;
        if(!blocked(x+dx,z))x+=dx;
        if(!blocked(x,z+dz))z+=dz;
        double distance=Math.hypot(x-oldX,z-oldZ);
        walk+=distance;
        bob=distance>0?Math.sin(walk*7)*.019:0;
        if(walk>(steps+1)*.84){steps++;events|=STEP;}
        if(!key&&range(room().key)<.5){key=true;events|=KEY;}
        if(!gem&&range(room().gem)<.5){gem=true;events|=CRYSTAL;}
        int d=room().door;
        boolean near=(tile()/12==d/12||tile()%12==d%12)&&range(d)<1.26;
        if(near&&key){
            won=true;
            events|=ESCAPE;
        }else if(near&&!locked)events|=LOCKED;
        locked=near&&!key;
    }
}
