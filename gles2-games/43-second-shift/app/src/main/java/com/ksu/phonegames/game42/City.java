package com.ksu.phonegames.game42;

import static java.lang.Math.*;
import static com.ksu.phonegames.game42.Observation.*;
import java.util.Arrays;
import java.util.Random;

/** One shared world. One tick is one 60 Hz Game 42 physics step. */
final class City {
    static final String[] TITLES={"Ferry keys","An old friend","Under Sail","Two lines","Port rush","Change cars",
        "On duty","A quiet stop","In print","Out of service","Night parcel","Another morning"};
    final World world=new World();
    final Car[] cars=new Car[24], active=new Car[24];
    final Person[] people=new Person[64];
    final int[] driver=new int[24],passenger=new int[24],wear=new int[24],index=new int[24],lane=new int[24],
        service=new int[24],lastHit=new int[24],jam=new int[24],backup=new int[24];
    final double[] cruise=new double[24],gap=new double[24],turn=new double[24],look=new double[24],target=new double[24];
    final boolean[] near=new boolean[24];
    final Controls controls=new Controls();
    final Controls[] motors=new Controls[24];
    final PolicyBank policies;
    final Ledger ledger=new Ledger();
    final StreetReplay history=new StreetReplay();
    final World.Hit ground=new World.Hit();
    final World.Solid[] local=new World.Solid[128];
    long seed;
    int tick,shift,player,score,shiftStart,stage,reported=-1,incident=1,crash=-1,assignedAt,correctAt=-1,arrived,
        nextEvent,mission,ride=-1,follow=-1,followUntil,disruption,previous,contactTick=-600;
    double goalX,goalZ,walkX,walkZ;
    boolean allActive,corrected,completed,pursuit,statement;
    String notice="Walk to your compact",bulletin="Ferry every five minutes";
    static int model(int v){return v==1||v==2?1:v==3||v%3==2?2:0;}
    City(PolicyBank p){this(p,43);}
    City(PolicyBank p,long seed){
        this.seed=seed;policies=p;
        Random rng=new Random(seed);
        Arrays.fill(driver,-1);Arrays.fill(passenger,-1);Arrays.fill(lastHit,-1000);
        for(int v=0;v<24;v++){
            Car a=cars[v]=new Car(model(v));motors[v]=new Controls();
            cruise[v]=6.6+rng.nextDouble()*2.5;
            lane[v]=v==1?2:v==3||v==4?2:v%2;
            if(v==0)a.place(0,0,0,0);
            else if(v==1)a.place(71,0,-52.2,-PI/2);
            else if(v==3||v==4)a.place(v==3?-9:-19,0,-147.8,PI/2);
            else if(v<=13){
                int k=v==2?0:v-4;
                a.place((v%2==0?-1:1)*(12+11*(k/2))+rng.nextDouble(),0,v%2==0?-4.6:4.6,v%2==0?-PI/2:PI/2);
            }else a.place((v-19)*5,0,27,0);
            a.align(world);if(v==4)a.vx=12.2;rejoin(v);
        }
        for(int i=0;i<64;i++){
            Person a=people[i]=new Person(i);
            a.x=(i%14-7)*3;a.z=12+i/14*1.6;
            if(i==0){a.x=0;a.z=6;}
            if(i==3){a.x=-12;a.z=9;}
            if(i>=14&&i<24){a.x=cars[i].x+1.7;a.z=21;}
            if(i>=48&&i<56){a.x=i-52;a.z=-143;}
            if(i>=56){a.x=98+(i-56)*2;a.z=-246;a.y=12;}
            a.homeX=a.x;a.homeZ=a.z;a.workX=-a.x;a.workZ=i>=56?-255:i>=48?-154:7.5;
            if(i==25){a.workX=-4;a.workZ=2;}
            a.due=1200+rng.nextInt(2200);a.stress=rng.nextDouble();
            if(i==1||i==2)board(i,i,0);
            if(i>=4&&i<=14)board(i,i-1,0);
            if(i>=15&&i<25){a.assigned=i-1;a.workX=cars[i-1].x+1.6;a.workZ=27;a.rest=(i-14)*117;}
        }
        goals();
    }
    void rejoin(int v){
        double[][] path=ROUTES[lane[v]];Car a=cars[v];double best=1e10;
        for(int j=0;j<path.length-1;j++){
            double[] pt=path[j];double d=hypot(pt[0]-a.x,pt[2]-a.z)+3*abs(pt[1]-a.y);
            if(d<best){index[v]=j;best=d;}
        }
    }
    void aboard(Person p){
        Car c=cars[p.car];p.x=c.x;p.y=c.y;p.z=c.z;p.yaw=c.yaw;p.deck=c.deck;p.pace=abs(c.speed());
    }
    void board(int id,int v,int seat){
        Person p=people[id];int[] seats=seat==0?driver:passenger;
        if(p.car!=-1||seats[v]!=-1||service[v]>0||seat<0||seat>1)throw new IllegalStateException("Seat unavailable");
        seats[v]=id;p.car=v;p.seat=seat;aboard(p);
        if(seat==0)rejoin(v);
    }
    static double range(Person a,Car b){return hypot(a.x-b.x,a.z-b.z)+abs(a.y-b.y)*2;}
    final StreetSpace space=new StreetSpace();
    boolean clear(Person p,double x,double y,double z){
        if(!world.sample(x,z,y+.4,ground)||abs(ground.y-y)>.41)return false;
        if(!space.room(people,p,x,ground.y,z))return false;
        int n=world.query(x,z,.36,local);
        for(int j=0;j<n;j++){
            World.Solid s=local[j];if(s.bottom>ground.y+1.7||s.top<ground.y+.08)continue;
            double dx=x-s.x,dz=z-s.z,c=cos(s.yaw),b=sin(s.yaw);
            if(abs(dx*c+dz*b)<s.width*.5+.29&&abs(dz*c-dx*b)<s.length*.5+.29)return false;
        }
        for(Car a:cars){
            double dx=x-a.x,dz=z-a.z;
            if(abs(dx)>4||abs(dz)>4||abs(a.y-y)>2)continue;
            if(StreetSpace.touches(a,dx,dz,a.fx,a.fz,StreetSpace.R))return false;
        }
        return true;
    }
    void walk(Person p,double ux,double uz,double speed){
        p.pace=0;
        if(speed<.01)return;
        double dx=ux*speed/60,dz=uz*speed/60;
        if(!clear(p,p.x+dx,p.y,p.z+dz)){
            if(p.id==player){
                if(abs(dx)>.00001&&clear(p,p.x+dx,p.y,p.z))dz=0;
                else if(abs(dz)>.00001&&clear(p,p.x,p.y,p.z+dz))dx=0;
                else return;
            }else{
                // Prefer the right shoulder if both walkers face each other.
                // Try tangents before waiting beside a wall or a parked car.
                boolean found=false;
                for(int k=0;k<6;k++){
                    double u=StreetSpace.COS[k],v=StreetSpace.SIN[k];
                    double a=u*dx-v*dz,b=v*dx+u*dz;
                    if(clear(p,p.x+a,p.y,p.z+b)){dx=a;dz=b;found=true;break;}
                }
                if(!found)return;
            }
        }
        p.yaw=atan2(dx,-dz);
        p.x+=dx;p.z+=dz;p.y=ground.y;p.deck=ground.deck;p.pace=60*hypot(dx,dz);
    }
    void door(Person p,int v,int seat){p.door=18;p.doorCar=v;p.doorSeat=seat;}
    boolean leave(Person p){
        Car a=cars[p.car];
        for(int i=0;i<4;i++){
            double side=((i+p.seat)%2==0?-1:1)*(a.width*.5+.68);
            double f=i<2?.36:-.74;
            double x=a.x-side*a.fz+f*a.fx,z=a.z+side*a.fx+f*a.fz;
            if(!clear(p,x,a.y,z))continue;
            boolean blocked=false;
            for(Person q:people)if(q!=p&&q.car<0&&abs(q.y-ground.y)<1.6&&hypot(q.x-x,q.z-z)<.56){blocked=true;break;}
            if(blocked)continue;
            (p.seat==0?driver:passenger)[p.car]=-1;
            p.car=p.seat=-1;p.x=x;p.z=z;p.y=ground.y;p.deck=ground.deck;p.pace=0;return true;
        }
        return false;
    }
    void transfer(Person p){
        int v=p.doorCar;Car c=cars[v];
        if(--p.door!=0)return;
        p.doorCar=-1;
        boolean ok=abs(c.speed())<.65&&range(p,c)<3.8&&service[v]==0;
        if(ok&&p.car==v)ok=leave(p);
        else if(ok&&p.car<0&&(p.doorSeat==0?driver:passenger)[v]<0)board(p.id,v,p.doorSeat);
        else ok=false;
        if(p.id==25&&shift==1&&customer==v){
            customer=-1;
            if(ok&&p.car==v&&driver[v]>=0){
                mission=1;p.rest=0;p.goal="Ferry passenger";
                memory(p,"SAW",driver[v],"Rode with "+people[driver[v]].name);
                notice="Dev aboard • to East Quay";
            }else notice="Stop closer • try again";
        }
        if(p.id==player){
            controls.clear();controls.reverse=p.car>=0&&c.reverse;
            notice=ok?(p.car<0?"On foot":p.seat==0?"Stop and tap D or R to shift":"Riding along"):"Door blocked";
            if(ok&&p.car>=0&&p.seat==1){ride=v;rideStart=tick;hail=-1;p.rest=0;}
            if(ok&&p.car<0&&shift==5&&ride==v&&tick-rideStart<90){ride=-1;notice="Ride a little longer";}
            if(ok&&shift==9&&p.car==previous&&mission==2)finish(100);
        }
    }
    int closest(Person p){
        int best=-1;double d=3.65;
        for(int v=0;v<24;v++){
            if(service[v]!=0||passenger[v]>=0&&driver[v]>=0||abs(cars[v].speed())>.58)continue;
            if(v==1||v==2){if(p.id!=v)continue;}
            double r=range(p,cars[v]);if(r<d){best=v;d=r;}
        }
        return best;
    }
    void interact(){
        Person p=people[player];if(p.door>0)return;
        int v=p.car<0?closest(p):p.car;
        if(v<0){notice="Stand beside a stopped car";return;}
        if(abs(cars[v].speed())>.6){if(p.seat==1){p.rest=tick+600;notice="Stop requested";}else notice="Brake before leaving";return;}
        door(p,v,p.car==v?p.seat:driver[v]<0?0:1);
    }
    String prompt(){
        Person p=people[player];if(p.door>0)return "Door";
        if(p.car>=0)return p.seat==1&&abs(cars[p.car].speed())>.6?"Stop":"Exit";
        int v=closest(p);return v>=0&&driver[v]>=0?"Ride":"Enter";
    }
    void role(int id){
        if(id< -1||id>=64)throw new IllegalArgumentException();
        player=id;controls.clear();walkX=walkZ=0;
        if(id>=0){Person p=people[id];if(p.car>=0)controls.reverse=cars[p.car].reverse;notice=p.name+" • "+p.job;}
        goals();
    }
    // The signed turn to Lower Quay splits off before the bridge ramp. Rejoin the
    // northern return loop once the patrol clears the freight entrance.
    static final double[][] LOWER=Routes.shift(new Routes.Line(78,0,-50).to(42,-50)
        .arc(42,-64,90).to(28,-136).arc(14,-136,-90).to(-18,-150)
        .arc(-18,-164,90).grade(-32,12,-236,true).arc(-18,-236,90).to(-14,-250)
        .arc(-14,-236,90).grade(0,7,-174,true).to(0,-126).grade(0,0,-64,true)
        .arc(14,-64,-90).to(78,-50).points(),2.2,false);
    static final double[][][] ROUTES={Routes.shift(Routes.CITY,4.15,false),Routes.shift(Routes.CITY,4.15,true),Routes.FIGURE8,Routes.shift(Routes.FIGURE8_CENTER,2.2,true),LOWER};
    void sense(int v){
        Car a=cars[v];double[][] route=ROUTES[lane[v]];
        int n=route.length-1,k=index[v];double best=1e9;
        for(int j=-2;j<=8;j++){
            int h=(index[v]+j+n)%n;double[] b=route[h];
            double dx=b[0]-a.x,dz=b[2]-a.z,dy=b[1]-a.y;
            double d=dx*dx+dz*dz+4*dy*dy;
            if(d<best){k=h;best=d;}
        }
        index[v]=k;double f=0,r=0,d=0;
        for(int j=0;j<12;j++){
            double[] b=route[(k+j)%n];double dx=b[0]-a.x,dz=b[2]-a.z;
            r=dz*a.fx-dx*a.fz;f=dx*a.fx+dz*a.fz;d=hypot(f,r);
            if(f>1&&d>max(4.6,.84*a.speed()))break;
        }
        if(follow>=0&&driver[v]==1&&range(people[follow],a)<35){
            Person q=people[follow];double dx=q.x-a.x,dz=q.z-a.z;
            r=dz*a.fx-dx*a.fz;f=dx*a.fx+dz*a.fz;d=hypot(f,r);
        }
        turn[v]=atan2(r,f);look[v]=d;
        double free=32;
        for(Car b:cars){
            if(a==b||abs(a.y-b.y)>2.2)continue;
            double dx=b.x-a.x,dz=b.z-a.z;
            f=dx*a.fx+dz*a.fz;r=dz*a.fx-dx*a.fz;
            if(f>0&&f<36&&abs(r)<2.25)free=min(free,f-(a.length+b.length)*.5);
        }
        for(Person q:people){
            if(q.car>=0||abs(q.y-a.y)>2)continue;
            double dx=q.x-a.x,dz=q.z-a.z;
            f=dx*a.fx+dz*a.fz;r=dz*a.fx-dx*a.fz;
            if(f>0&&f<18&&abs(r)<1.5)free=min(free,f-a.length*.5-.45);
        }
        gap[v]=free;
    }
    double walkingGap(Person a){
        double d=32;
        for(Car b:cars)if(abs(b.y-a.y)<2&&abs(b.speed())>.5)d=min(d,range(a,b)-b.length*.5);
        return d;
    }
    double destination(Person p){
        if(p.id==1&&p.told>=0)return hypot(p.x,p.z+150)+abs(p.y-(p.informed>=0?0:7))*3;
        if(p.assigned>=0)return range(p,cars[p.assigned]);
        return hypot((p.leg==0?p.workX:p.homeX)-p.x,(p.leg==0?p.workZ:p.homeZ)-p.z);
    }
    void decide(Person p){
        int id=p.id,v=p.car;
        int role=id==3?DISPATCHER:id==1||id==2?OFFICER:v<0?WALKER:p.seat==1?PASSENGER:DRIVER;
        Observation o=policies.input(id,role,tick);
        if(role==DISPATCHER){
            o.set(DUTY,stage==1?1:0).set(CORRECTION,stage>1&&correctAt>=0&&tick>=correctAt&&!corrected?1:0).set(BUSY,stage>=2&&stage<5?1:0);
            if(reported>=0)o.set(AGE,(tick-reported)/60.);
        }else{
            // After an initial fright a witness can settle and choose to call.
            // Only the observer's own elapsed time and disposition are used.
            double calm=p.seen<0?0:min(1,max(0,(tick-p.seen-42)/72.));
            o.set(SPEED,p.pace).set(STRESS,p.stress*(1-.55*calm)).set(LATE,(tick-p.due)/60.).set(HAZARD,p.seen>=0&&tick-p.seen<360?1:0)
                .set(DISTANCE,destination(p)).set(TASK,p.assigned>=0&&v<0?1:0);
            if(v>=0)o.set(GAP,gap[v]).set(TURN,turn[v]).set(PASSENGERS,passenger[v]<0?0:1)
                .set(REQUEST,passenger[v]>=0&&people[passenger[v]].rest>tick?1:0);
            else o.set(GAP,walkingGap(p));
            if(role==OFFICER){
                o.set(DUTY,p.told>=0?1:0).set(CORRECTION,p.informed>=0?1:0).set(TASK,p.told>=0&&stage>=3?1:0);
                if(p.told>=0)o.set(AGE,(tick-p.told)/60.);
            }
        }
        p.action=policies.decide(id);p.lastAction=tick;p.reason="";
        if(p.action==ENTER&&v<0&&p.assigned>=0&&range(p,cars[p.assigned])<3.2&&driver[p.assigned]<0)door(p,p.assigned,0);
        if(p.action==REPORT&&p.seen>=0&&p.reports<incident&&tick-p.seen<360)report(p);
        if(id==3){
            if(p.action==ASSIGN&&stage==1)assign();
            if(p.action==CORRECT&&correctAt>=0&&!corrected)correct();
        }
        if(id==1&&stage==2&&p.action==ACK)acknowledge();
        if(id==1&&stage==3&&p.action==HELP&&destination(p)<12&&p.y<2)arrive();
    }
    // Reverse only into visible empty space. A pedestrian,
    // parked vehicle or a deliberate stop does not count as a stuck motor.
    boolean clearBehind(Car c){
        double dx=-c.fx*(c.length*.5+1.25),dz=-c.fz*(c.length*.5+1.25);
        double x=c.x+dx,z=c.z+dz;
        if(!world.sample(x,z,c.y+1,ground)||abs(ground.y-c.y)>1)return false;
        double margin=.5*c.width+.25;
        int count=world.query(x,z,margin,local);
        for(int i=0;i<count;i++){
            World.Solid s=local[i];
            if(s.bottom>ground.y+c.height||s.top<ground.y+.08)continue;
            double u=x-s.x,v=z-s.z,co=cos(s.yaw),si=sin(s.yaw);
            if(abs(u*co+v*si)<s.width*.5+margin&&abs(v*co-u*si)<s.length*.5+margin)return false;
        }
        for(Person p:people)if(p.car<0&&abs(p.y-c.y)<2&&
            hypot(p.x-c.x-dx,p.z-c.z-dz)<3.4)return false;
        for(Car b:cars)if(b!=c&&abs(b.y-c.y)<2&&
            hypot(b.x-c.x-dx,b.z-c.z-dz)<b.reach+2.3)return false;
        return true;
    }
    void motor(int v){
        Car c=cars[v];Person p=people[driver[v]];
        double wanted=min(cruise[v],10-5*min(1,abs(turn[v])*1.9));
        if(p.action==YIELD)wanted=min(wanted,max(0,(gap[v]-1)*.74));
        wanted=min(wanted,sqrt(8*max(0,gap[v]-1)));
        if(v==3&&incident==1&&tick>80&&stage<5||p.id==1&&stage==4||p.action==STOP||
            passenger[v]>=0&&people[passenger[v]].rest>tick||p.id==follow&&!pursuit||p.door>0)wanted=0;
        if(p.id==1&&p.action==FOLLOW&&p.informed>=0)wanted=min(wanted,max(0,destination(p)-6));
        if(v>=14&&c.z>6)wanted=min(3,wanted);
        if(v==hail||p.id==follow&&pursuit&&tick>followUntil-360)wanted=0;
        target[v]=wanted;
        policies.input(64+v,VEHICLE,tick).set(GAP,gap[v]).set(SPEED,c.speed()).set(TURN,turn[v])
            .set(YAW_RATE,c.yawRate).set(TARGET,wanted).set(LENGTH,c.length).set(WHEELBASE,c.wheelbase)
            .set(DISTANCE,look[v]).set(GRIP,c.material==World.LOOSE?.55:c.material==World.DAMP?.73:1);
        Controls m=motors[v];policies.motion(64+v,m);
        if(wanted==0&&m.brake<.4){m.set(0,0,.9,0,false,false);p.reason="Stopped by traffic";}
        if(wanted<2||gap[v]<4||abs(c.speed())>.3||backup[v]>tick)jam[v]=0;
        else if(++jam[v]>=(near[v]?45:14)){
            jam[v]=0;
            if(clearBehind(c))backup[v]=tick+58;
        }
        if(backup[v]>tick){
            if(wanted<2||!clearBehind(c)){
                backup[v]=0;
                m.set(0,0,1,0,c.reverse,false);
            }else{
                m.set(-m.steer,c.speed()>-1.65?.46:0,0,0,true,false);
                p.reason="Backing clear";
            }
        }
        m.apply(c);
    }
    // If the walking line crosses the long side of a stopped vehicle, head
    // for its nearer end until the walker can turn behind the corner.
    // Work in car space so this applies to both sides and all orientations.
    private boolean bypass(Person p,double dx,double dz,double speed){
        for(Car car:cars){
            double x=p.x-car.x,z=p.z-car.z;
            if(abs(x)>5||abs(z)>5||abs(car.y-p.y)>1.9||abs(car.speed())>.35)continue;
            double u=x*car.fx+z*car.fz,v=z*car.fx-x*car.fz;
            double du=dx*car.fx+dz*car.fz,dv=dz*car.fx-dx*car.fz;
            double end=.5*car.length+.6,side=.5*car.width+.6;
            if(abs(u)>end+1||abs(v)>side+1.7||dv*v>=0||abs(dv)<.01)continue;
            // Project through the near and far edges, including foot clearance.
            double in=(copySign(side,v)-v)/dv,out=(-copySign(side,v)-v)/dv;
            if(in>1||out<0)continue;
            double a=u+max(0,in)*du,b=u+min(1,out)*du;
            if(min(a,b)>end-.1||max(a,b)<.1-end)continue;
            double direction=copySign(1,u+.18*du);
            double su=direction*(end+.12)-u;
            double sv=copySign(side,v)-v;
            if(abs(u)>=end-.05){su=direction*.22;sv=copySign(side,-v)-v;}
            double len=hypot(su,sv);
            if(len<.01)continue;
            walk(p,(su*car.fx-sv*car.fz)/len,(su*car.fz+sv*car.fx)/len,speed);
            p.reason="Passing stopped vehicle";
            return true;
        }
        return false;
    }
    void pedestrian(Person p){
        if(p.id==player){double speed=hypot(walkX,walkZ);if(speed>0)walk(p,walkX/speed,walkZ/speed,min(1,speed)*5.3);else p.pace=0;return;}
        if(shift==1&&p.id==25&&mission==0&&hypot(p.x+4,p.z-2)<.45){p.pace=0;return;}
        if(p.id==3||p.rest>tick||p.action==WAIT||p.action==REPORT&&tick-p.seen<220){p.pace=0;return;}
        double dx=(p.leg==0?p.workX:p.homeX)-p.x,dz=(p.leg==0?p.workZ:p.homeZ)-p.z;
        if(follow>=0&&p.id==1){dx=people[follow].x-p.x;dz=people[follow].z-p.z;}
        if(shift==1&&p.id==25&&mission==0){dx=-4-p.x;dz=2-p.z;}
        if(shift>0&&p.id>=48&&p.id<56&&abs(p.z+148)<5&&p.seen>=0&&tick-p.seen>360){
            // Cross behind a stopped van instead of waiting forever at its bumper.
            if(abs(p.x)<5){dx=9-p.x;dz=0;}
        }
        if(p.action==RUN&&tick-p.seen<360){dx=p.x-cars[3].x;dz=p.z-cars[3].z;}
        double d=hypot(dx,dz);
        if(d<.4){
            p.rest=tick+180+(p.id%7)*65;p.leg=1-p.leg;p.pace=0;
            p.goal=p.leg==0?"Return to work":"Catch ferry";p.due=p.rest+1200;return;
        }
        double speed=1.1+p.stress*.6;
        // Long commutes under time pressure use a steady jog, slower than
        // running from a hazard. Keep the original destinations and deadlines.
        if(abs(p.homeX-p.workX)+abs(p.homeZ-p.workZ)>90 && d>(p.due-tick)/60.*speed){
            speed=3.4+.32*p.stress;
            p.reason="Jogging to appointment";
        }
        if(p.action==RUN)speed=4.2;
        else if(bypass(p,dx,dz,speed))return;
        walk(p,dx/d,dz/d,speed);
    }
    void step(){
        Person eye=people[player<0?0:player];
        for(int v=0;v<24;v++){
            near[v]=allActive||range(eye,cars[v])<(near[v]?110:90)||v==1||v==3||v==4;
            if(driver[v]>=0&&(tick==0||(tick+v)%(near[v]?3:10)==0))sense(v);
        }
        for(Person p:people){
            p.near=allActive||abs(p.x-eye.x)+abs(p.z-eye.z)<(p.near?130:100)||p.id<=3||p.seen>=0&&tick-p.seen<480;
            if(p.door>0)transfer(p);
            else if(p.id!=player&&(tick==0||(tick+p.id)%(p.near?10:40)==0))decide(p);
            if(p.car<0&&p.door==0)pedestrian(p);
        }
        int n=0;
        for(int v=0;v<24;v++){
            Car c=cars[v];int i=driver[v];
            if(i<0){
                c.gas=0;c.hand=1;c.brake=1;
                if(abs(c.speed())<.04&&!near[v]){
                    boolean close=false;
                    for(int j=0;j<24;j++)if(driver[j]>=0&&abs(c.x-cars[j].x)<10&&abs(c.z-cars[j].z)<10){close=true;break;}
                    if(!close)continue;
                }
            }else if(i==player)controls.apply(c);
            else if(tick==0||(tick+v)%(near[v]?3:10)==0)motor(v);
            active[n++]=c;
        }
        space.begin(active,n);
        Car.step(world,active,n);
        space.commit(this,n);
        for(Person p:people)if(p.car>=0)aboard(p);
        events();
        goals();
        if(tick%30==0||tick==crash)history.record(this);
        tick++;
    }
    int secondCaller=-1,revision,collisionCount,completedMask,lateMask,missedMask,returnAt;
    boolean secondary,secondDone,disputed;
    int hail=-1,rideStart,customer=-1,garageVisit,flashUntil;
    byte[] opening;
    void emit(String kind,int from,int to,String text){ledger.event(tick,shift,kind,incident,from,to,text);}
    void memory(Person p,String kind,int from,String text){
        p.remember(tick,kind,text);
        ledger.event(tick,shift,kind,kind.equals("RECEIPT")||kind.equals("BULLETIN")?incident:-1,p.id,from,text);
    }
    void witness(){
        crash=tick;
        for(Person p:people)if(range(p,cars[3])<16&&abs(p.y-cars[3].y)<2){
            p.seen=tick;
            memory(p,"SAW",4,cars[3].impact>.15?"Impact by Sail Bridge":"Van stranded below Sail");
        }
    }
    void report(Person p){
        if(stage>=5||p.reports>=incident)return;
        p.reports=incident;
        if(stage==0){
            stage=1;reported=tick;
            emit("SOURCE",p.id,3,"Sail Bridge");
            memory(people[3],"RECEIPT",p.id,"Sail Bridge");
            notice=p.name+" called • Sail Bridge";
        }else{
            emit("CALLER",p.id,3,"Van below the span • Lower Quay");
            memory(people[3],"RECEIPT",p.id,"Van below the span • Lower Quay");
            if(secondCaller<0){secondCaller=p.id;correctAt=tick+150;}
        }
        p.goal="Call complete • resume";
    }
    void assign(){
        stage=2;assignedAt=tick;
        emit("ASSIGN",3,1,"Unit 1 to Sail Bridge");
        Person p=people[1];p.told=tick;p.goal="Sail Bridge";
        memory(p,"RECEIPT",3,"Unit 1 to Sail Bridge");
        if(corrected)relay(p);
        notice="Unit 1 assigned";
    }
    void relay(Person p){
        p.informed=tick;p.goal="Lower Quay";
        memory(p,"RECEIPT",3,"Lower Quay");
        if(p.car>=0){if(cars[p.car].z> -62&&cars[p.car].x>25){lane[p.car]=4;rejoin(p.car);}}
    }
    void correct(){
        if(stage<=0||stage>=5)return;
        emit("CORRECT",3,secondCaller,"Lower Quay");
        corrected=true;notice="Correction • Lower Quay";
        memory(people[3],"TOLD",secondCaller,"Lower Quay confirmed");
    }
    void acknowledge(){
        stage=3;emit("ACK",1,1,"On my way");notice="Unit 1 responding";
    }
    void arrive(){
        stage=4;arrived=tick;emit("ARRIVE",1,1,"At van");notice="Unit 1 at Lower Quay";
    }
    void clearCall(){
        emit("CLEAR",1,1,"Traffic moving");
        emit("CLOSE",3,1,"Assistance complete");
        stage=5;nextEvent=tick+120;people[1].goal="Back to patrol";
        people[1].informed=people[1].told=-1;
        notice="Call cleared • filing";
    }
    void revision(String type,int who,String text){emit(type,who,revision++,text);}
    void submit(){
        revision("DRAFT",1,"Van stopped by bridge");
        emit("PARTY",1,4,"Van driver");emit("PROPERTY",1,3,"Delivery van");
        revision("SUBMIT",1,"Van attended at Sail Bridge");
        stage=6;nextEvent=tick+180;
    }
    void review(){
        if(!disputed){
            disputed=true;revision("RETURN",26,"Confirm the deck");
            nextEvent=tick+120;notice="Returned • deck unclear";
        }else{
            revision("SUBMIT",1,"Van stopped on Lower Quay");
            revision("APPROVE",26,"Location checked");
            bulletin="Lower Quay open • van safe";
            emit("PUBLISH",28,revision,bulletin);
            memory(people[28],"BULLETIN",26,bulletin);
            stage=7;notice="Bulletin • "+bulletin;
        }
    }
    void sideCall(){
        if(!secondary){
            secondary=true;
            ledger.event(tick,shift,"SOURCE",100,26,3,"Lost bag at ferry");
            ledger.event(tick,shift,"ASSIGN",100,3,2,"Ferry duty");
            ledger.event(tick,shift,"ACK",100,2,2,"Looking for bag");
            people[2].goal="Ferry patrol";
        }else if(!secondDone&&tick>900&&abs(cars[2].z)<8){
            secondDone=true;
            ledger.event(tick,shift,"ARRIVE",100,2,2,"At ferry");
            ledger.event(tick,shift,"CLEAR",100,2,2,"Bag returned");
            ledger.event(tick,shift,"CLOSE",100,3,2,"Found");
            people[2].goal="Quay patrol";
        }
    }
    void events(){
        sideCall();
        for(int v=0;v<24;v++){
            Car c=cars[v];
            if(c.impact>.75&&tick-lastHit[v]>45){
                lastHit[v]=tick;collisionCount++;wear[v]=min(100,wear[v]+(int)ceil(c.impact*3));
                if(v==3&&crash<0)witness();
                if(pursuit&&driver[v]==follow&&c.impact>2&&range(people[1],c)<18){
                    flashUntil=tick+24;follow=-1;pursuit=false;notice="Arcade flash • stop";
                    c.vx*=.42;c.vz*=.42;
                }
                if(driver[v]==player&&player>=0){
                    disruption++;score=max(0,score-5);notice="Body damage • "+wear[v]+"%";
                    if(c.impact>3&&player!=1&&range(people[1],c)<45){follow=player;followUntil=tick+1200;notice="Pull over • tap Act";}
                }
            }
            if(service[v]>0&&tick>=service[v]){
                service[v]=0;wear[v]=0;ledger.event(tick,shift,"REPAIRED",-1,25,v,"Ferry Garage");
                notice="Repair complete • car "+v;
            }
        }
        if(crash<0&&tick>150&&abs(cars[3].speed())<.35)witness();
        if(corrected&&stage>=2&&stage<=4&&people[1].informed<0&&tick>=correctAt+60)relay(people[1]);
        if(stage==4&&player!=1&&tick-arrived>=300)clearCall();
        if(stage==5&&player!=1&&tick>=nextEvent)submit();
        if(stage==6&&player!=3&&tick>=nextEvent)review();
        if(follow>=0){
            Person p=people[follow];
            if(tick>followUntil||p.pace<.5&&tick>followUntil-1020){
                notice=p.pace<.5?"Peaceful stop":"Follow ended";
                follow=-1;pursuit=false;
                if(shift==7)finish(55);
            }else if(p.pace>6&&tick>followUntil-990)pursuit=true;
        }
    }
    static final double[][] STOPS={{0,-42},{42,0},{0,-150},{-12,9},{78,-50},{-42,0},{0,-150},{0,-50},{-12,9},{-4,2},{0,-250},{0,0}};
    void goals(){
        goalX=STOPS[shift][0];goalZ=STOPS[shift][1];
        if(player<0)return;
        Person p=people[player];
        if(shift==0&&p.car<0&&mission==0){goalX=cars[0].x;goalZ=cars[0].z;}
        if(shift==0&&p.car>=0)mission=1;
        if(shift==1&&mission==0||shift==9&&mission>0){
            goalX=people[25].x;goalZ=people[25].z;
        }
        if(shift==5&&ride<0&&hail>=0){goalX=cars[hail].x;goalZ=cars[hail].z;}
        if(shift==5&&ride>=0&&p.car<0){goalX=cars[0].x;goalZ=cars[0].z;}
        if(shift==9&&mission==2){goalX=cars[previous].x;goalZ=cars[previous].z;}
        if(shift==7){goalX=people[5].x;goalZ=people[5].z;}
    }
    String task(){
        if(completed)return "Done • next shift or roam";
        if(player==3&&shift!=8)return stage==1?"Assign Unit 1":correctAt>=0&&!corrected?"Correct to Lower Quay":"Check calls • Act";
        switch(shift){
            case 0:return mission==0?"Walk up • enter compact":"Deliver parts • stop + Act";
            case 1:return mission==0?"Stop by Dev • Act":"East Quay • stop + Act";
            case 2:return "Check under Sail via east road";
            case 3:return "Check ferry call";
            case 4:return "Depot delivery • Act";
            case 5:return ride<0?hail<0?"Hail a ride • Act":pOnFoot()?"Board marked ride":"Exit your car":people[player].car==ride?"Ride • request stop":pOnFoot()?"Return to compact":"West Quay • stop + Act";
            case 6:return stage==2?"Acknowledge • Act":stage<=3?"Below Sail • stop + Act":stage==4?"Clear scene • Act":"File report • Act";
            case 7:return follow<0?"Follow florist • Act":"Request stop • Act";
            case 8:return "Review deck • Act";
            case 9:return mission==0?"Garage • park for repair":mission==2?"Collect repaired car":service[previous]>0?"Repair • "+((service[previous]-tick+59)/60)+"s":"Talk to Dev • Act";
            case 10:return "Deliver above Sail";
            default:return "New role • return to ferry";
        }
    }
    boolean pOnFoot(){return player>=0&&people[player].car<0;}
    void finish(int points){
        if(completed)return;
        completed=true;completedMask|=1<<shift;
        if(tick-shiftStart>60*180){lateMask|=1<<shift;points/=2;}
        score+=points;notice="Shift complete • +"+points;
    }
    boolean responding(int v){
        return v==1?(stage>=2&&stage<=4||pursuit):v==2&&secondary&&!secondDone;
    }
    Person neighbor(Person p){
        Person q=null;double best=7;
        for(Person b:people)if(b!=p&&abs(p.y-b.y)<2){
            double d=hypot(p.x-b.x,p.z-b.z);
            if(d<best){q=b;best=d;}
        }
        return q;
    }
    void talk(Person p){
        Person q=neighbor(p);
        if(q==null){notice="Move closer to meet someone";return;}
        String heard=q.count==0?q.job:q.memory();
        notice=q.name+" • "+heard;
        if(tick-contactTick>120){memory(p,"TOLD",q.id,q.name+" • "+q.job);memory(q,"SAW",p.id,"Met "+p.name);contactTick=tick;}
    }
    // Use the same interaction thresholds as act(). In particular, arriving
    // above the quay and bringing a passenger to the wrong car are not stops.
    String approach(double distance,double dy){
        Person p=people[player];
        if(completed||player==3||p.door>0||distance>32)return "";
        if(player==1){
            if(stage==2||stage==4||stage==5)return "";
            if(stage==3){
                if(p.informed<0)return "Awaiting location update";
                if(p.y>=2)return "Lower Quay • below you";
                if(destination(p)>=12)return "";
                return p.pace<3?"Arrive • tap Act":"Brake here";
            }
        }
        if(shift==7&&player==1&&distance<32){
            if(abs(dy)>=2)return dy<0?"Florist below you":"Florist above you";
            return follow<0?"Request stop • tap Act":distance<12?"Resolve • tap Act":"Stay within 12 m";
        }
        if(shift==0&&mission==0||shift==3||shift==5&&
                (ride<0||p.car<0||p.car==ride||p.seat!=0)||shift==8)return "";
        if(abs(dy)>=2)return dy<0?"Destination below you":"Destination above you";
        if(shift==1&&mission==0){
            if(p.car<0||p.seat!=0)return "Bring an empty car";
            if(distance>=3.6)return "Park within 3 m of Dev";
            if(passenger[p.car]>=0)return "Passenger seat occupied";
            return p.pace<.5?"Pick up Dev • tap Act":"Stop beside Dev";
        }
        if(shift==9){
            if(mission==1)return distance<6&&service[previous]==0&&p.pace<3?"Talk to Dev • tap Act":"";
            if(mission!=0||distance>=12||p.car<0||p.seat!=0)return "";
            if(passenger[p.car]>=0)return "Drop off passenger first";
            return abs(cars[p.car].speed())<.5?"Book repair • tap Act":"Park for service";
        }
        if(distance>=13||shift==11&&player==0||shift==4&&p.car<0||
            shift==1&&(p.car<0||passenger[p.car]!=25)||shift==6&&(stage<6||player!=1))return "";
        if(p.pace>=3||shift==1&&p.pace>.5)return p.car<0?"Slow to a walk":"Brake here";
        return "At destination • tap Act";
    }
    void act(){
        if(player<0)return;
        Person p=people[player];goals();
        double d=hypot(p.x-goalX,p.z-goalZ);
        if(p.id==3){
            if(stage==1){assign();return;}
            if(correctAt>=0&&!corrected){correct();if(shift==3)finish(100);return;}
            if(stage==6){review();if(stage==7&&shift==8)finish(100);return;}
            if(shift==3&&(corrected||stage>=5)){
                if(stage>0&&stage<5)emit("HANDOFF",3,2,"Confirm ferry desk");
                finish(70);return;
            }
            if(shift==8&&stage==7&&!completed){
                revision("SUPPLEMENT",1,"Deck confirmed • quay entrance");
                finish(80);return;
            }
            notice=bulletin;return;
        }
        if(follow==player){follow=-1;pursuit=false;notice="Stopped • no escalation";return;}
        if(p.id==1){
            if(stage==2){acknowledge();return;}
            if(shift==6&&stage==1){notice="Waiting for assignment";return;}
            if(stage==3&&p.y<2&&destination(p)<12&&p.pace<3){arrive();return;}
            if(stage==4){clearCall();return;}
            if(stage==5){submit();if(shift==6)finish(100);return;}
            if(shift==6&&stage>=6&&d<15&&p.y<2){finish(70);return;}
            if(shift==7&&d<32){if(follow<0){follow=5;followUntil=tick+1200;notice="Stop requested";}else if(d<12){follow=-1;pursuit=false;finish(95);}return;}
        }
        if(!completed&&shift==5&&ride<0){
            double best=Double.MAX_VALUE;
            for(int v=3;v<24;v++)if(driver[v]>=0&&driver[v]!=player&&passenger[v]<0&&service[v]==0){
                double dist=range(p,cars[v]);if(dist<best){best=dist;hail=v;}
            }
            if(hail>=0){notice=people[driver[hail]].name+" is pulling over";goals();return;}
        }
        if(!completed&&p.pace<3){
            if(shift==1&&mission==0){
                if(d<3.6&&p.pace<.5&&p.seat==0&&passenger[p.car]<0&&people[25].car<0&&people[25].door==0){
                    customer=p.car;door(people[25],p.car,1);notice="Wait for Dev";return;
                }
                notice="Park within 3 m of Dev";return;
            }
            if(shift==9&&mission==0&&d<12&&p.car>=0&&p.seat==0&&abs(cars[p.car].speed())<.5){
                int v=p.car;
                if(passenger[v]<0&&leave(p)){
                    previous=v;service[v]=tick+3600;mission=1;
                    score=max(0,score-75);garageVisit++;
                    Person worker=people[25];worker.leg=0;worker.rest=0;worker.goal="Repair booked car";
                    ledger.event(tick,shift,"SERVICE",-1,25,v,"Ferry Garage");
                    notice="Repair booked • 75 credits";return;
                }
            }
            if(shift==9&&mission==1&&service[previous]==0&&d<6){
                mission=2;notice=people[25].count>0?"Dev remembers • "+people[25].memory():"Dev • ready to collect";
                memory(people[25],"SAW",player,"Returned car "+previous);return;
            }
            if(d<13){
                if(shift==0&&mission>0||shift==1&&mission>0&&p.car>=0&&passenger[p.car]==25||
                    shift==4&&p.car>=0||shift==5&&ride>=0&&p.car>=0&&p.car!=ride&&p.seat==0||
                    shift==10&&p.y>10||shift==11&&player!=0&&player!=3){
                    if(shift==1){
                        if(p.pace>.5){notice="Stop for Dev";return;}
                        door(people[25],p.car,1);
                        memory(p,"TOLD",25,"Ferry boards on each five");
                    }
                    finish(100);return;
                }
                if(shift==2&&p.y<2){statement=true;memory(p,"SAW",4,"Lower Quay stop");if(stage<5)report(p);finish(90);return;}
            }
        }
        talk(p);
    }
    // A follow-up request must have a real sender. Use the last submitted account
    // and its recorded clarification, never a new collision manufactured by the clock.
    void callback(){
        Person author=people[0];
        if(!statement||stage!=7)return;
        incident++;if(incident==100)incident++;
        stage=1;disputed=corrected=false;revision=0;reported=tick;
        emit("SOURCE",author.id,3,"Recheck at Sail Bridge");
        memory(people[3],"RECEIPT",author.id,"Recheck at Sail Bridge");
        emit("CALLER",author.id,3,"Please check the lower entrance");
        memory(people[3],"RECEIPT",author.id,"Please check the lower entrance");
        secondCaller=author.id;correctAt=tick+90;
    }
    void nextShift(){
        if(!completed)missedMask|=1<<shift;
        shift=(shift+1)%12;mission=0;ride=hail=customer=-1;completed=false;shiftStart=tick;
        if(shift==1){
            Person dev=people[25];dev.leg=0;dev.rest=0;dev.goal="Meet courier at garage";dev.due=tick+2700;
            memory(dev,"TOLD",0,(completedMask&1)!=0?"Parts arrived • ready for work":"Parts overdue • cover late ferry");
            if((completedMask&1)==0)dev.rest=tick+480;
        }
        if(shift==3||shift==6)callback();
        if(shift==4){
            for(int id=29;id<37;id++){
                Person p=people[id];p.leg=0;p.rest=tick+(id-29)*80;p.workZ=-7;p.goal="Cross to loading bay";
            }
        }
        role(shift==3||shift==8?3:shift==6||shift==7?1:0);
        notice=TITLES[shift];history.size=0;
        opening=CitySnapshot.write(this,false);
    }
    City replay(int roleId){
        PolicyBank isolated=policies.fork();
        City c=opening==null?new City(isolated,seed):restore(isolated,opening);
        c.opening=opening;c.role(roleId);return c;
    }
    byte[] save(){return CitySnapshot.write(this,true);}
    static City restore(PolicyBank policy,byte[] data){return CitySnapshot.read(policy,data);}
}
