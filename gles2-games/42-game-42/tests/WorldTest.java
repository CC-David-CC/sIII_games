package com.ksu.phonegames.game42;

import static java.lang.Math.*;
import java.util.*;

/** Physical survey. All distances are metres. No production route constrains the player. */
public final class WorldTest {
    static final World w=new World();
    static final Car van=new Car(2);
    static final World.Hit ground=new World.Hit();
    static int placements;
    static double maxHeightError,maxGrade;
    static void check(boolean ok,String problem){
        if(!ok)throw new AssertionError(problem);
    }
    static void place(String name,double x,double y,double z,double yaw){
        van.place(x,y,z,yaw);
        if(!van.align(w))throw new AssertionError(name+" unsupported at "+x+","+y+","+z);
        if(!van.clear(w,null,0)){
            for(int i=0;i<van.candidates;i++){
                World.Solid b=van.nearby[i];
                if(van.patch.hit(van,b,.035))throw new AssertionError(name+" blocked at "+
                    x+","+y+","+z+" by "+b.name+" #"+b.id);
            }
            throw new AssertionError(name+" unsafe at "+x+","+y+","+z);
        }
        placements++;
    }

    /** Offsets move sideways from a segment. Test support up to and including both endpoints. */
    static double survey(String name,double[][] line,double offset){
        double length=0,previous=0;
        for(int i=1;i<line.length;i++){
            double[] a=line[i-1],b=line[i];
            double dx=b[0]-a[0],dz=b[2]-a[2],len=hypot(dx,dz);
            check(len>0,name+" repeated station "+i);
            length+=hypot(len,b[1]-a[1]);
            int count=(int)ceil(len/.2);
            for(int j=0;j<=count;j++){
                double f=(double)j/count;
                double x=a[0]+f*dx-offset*dz/len,z=a[2]+f*dz+offset*dx/len;
                double y=a[1]+f*(b[1]-a[1]);
                if(!w.sample(x,z,y+.55,ground)||abs(ground.y-y)>.55)
                    throw new AssertionError(name+" missing surface at "+x+","+y+","+z);
                double grade=abs(previous-ground.y)/(len/count);
                if(j>0 || (i>1&&offset==0)){
                    if(grade>.27)throw new AssertionError(name+" grade "+grade+" at "+
                        x+","+y+","+z+" surface "+ground.id);
                    maxGrade=max(maxGrade,grade);
                }
                previous=ground.y;
                maxHeightError=max(maxHeightError,abs(ground.y-y));
                place(name,x,ground.y,z,atan2(dx,-dz));
            }
        }
        return length;
    }
    static String key(double[] p){
        return round(p[0]*1000)+"/"+round(p[1]*1000)+"/"+round(p[2]*1000);
    }
    static void network(){
        Map<String,List<String>> adjacency=new TreeMap<>();
        ArrayList<double[][]> links=Routes.streets();
        double km=0;
        for(int i=0;i<links.size();i++){
            double[][] line=links.get(i);
            String u=key(line[0]),v=key(line[line.length-1]);
            adjacency.computeIfAbsent(u,k->new ArrayList<>());
            adjacency.computeIfAbsent(v,k->new ArrayList<>());
            check(!adjacency.get(u).contains(v),"Duplicate road "+i+" "+u+" to "+v);
            adjacency.get(u).add(v);adjacency.get(v).add(u);
            km+=survey("street "+i,line,0)/1000;
        }
        Set<String> reached=new HashSet<>();
        ArrayDeque<String> queue=new ArrayDeque<>();
        queue.add("0/0/0");
        while(!queue.isEmpty()){
            String k=queue.removeFirst();
            if(reached.add(k))queue.addAll(adjacency.get(k));
        }
        int forks=0;
        for(String k:adjacency.keySet()){
            check(reached.contains(k),"Disconnected street near "+k+" mm");
            if(adjacency.get(k).size()>=3)forks++;
        }
        int cycles=links.size()-adjacency.size()+1;
        System.out.printf(Locale.ROOT,"centerline_km=%.4f links=%d nodes=%d junctions=%d cycle_rank=%d%n",
            km,links.size(),adjacency.size(),forks,cycles);
        check(km>=4&&km<=6&&forks>=12&&cycles>=3,"Street network");
    }
    static void routes(){
        for(double offset:new double[]{0,2,-2}){
            double high=survey("high",Routes.HIGH,offset);
            double express=survey("express",Routes.EXPRESS,offset);
            double low=survey("low",Routes.LOW,offset);
            double scenic=survey("scenic",Routes.SCENIC,offset);
            if(offset==0)System.out.printf(Locale.ROOT,
                "garage_to_beacon_m high=%.1f express=%.1f low=%.1f scenic=%.1f%n",high,express,low,scenic);
            survey("tower",Routes.TOWER,offset);
            survey("city",Routes.CITY,offset);
            survey("coast",Routes.COAST,offset);
            survey("alley",Routes.ALLEY,offset);
            survey("jump",Routes.JUMP,offset);
        }
        for(int i=0;i<Traffic.ROUTES.length;i++)survey("traffic lane "+i,Traffic.ROUTES[i],0);
        survey("bypass",new Routes.Line(163,0,-133).to(163,-70).points(),0);
    }

    static void gates(){
        Drive d=new Drive();
        for(int id=0;id<=6;id++)for(int model=0;model<3;model++){
            d.event(id,model,false);
            for(int i=0;i<d.count;i++){
                Car car=d.cars[i];
                int n=0;
                for(int j=0;j<d.count;j++)if(i!=j)d.others[n++]=d.cars[j];
                check(car.clear(d.world,d.others,n),"Spawn "+id+"/"+model+" car "+i+" at "+car.x+","+car.z);
            }
            if(model!=2)continue;
            Race race=d.race;
            for(int i=0;i<race.size;i++){
                Race.Gate g=race.gates[i];
                String tag=id+" gate "+i+" "+g.name+" at "+g.x+","+g.z;
                check(w.sample(g.x,g.z,g.y+.65,ground)&&ground.deck==g.deck&&
                    abs(ground.y-g.y)<.65,tag+" deck/height");
                check(g.dx*g.dx+g.dz*g.dz==1 && g.half>van.width*.5,tag+" aperture");
                place(tag,g.x,ground.y,g.z,atan2(g.dx,-g.dz));
                Pose before=new Pose();
                van.x=g.x-g.dx;van.z=g.z-g.dz;before.capture(van);
                van.x=g.x+g.dx;van.z=g.z+g.dz;
                check(g.crosses(before,van),tag+" rejected");
                before.capture(van);
                van.x=g.x-g.dx;van.z=g.z-g.dz;
                check(!g.crosses(before,van),tag+" wrong way accepted");
            }
            if(race.parking){
                place("bay "+id,race.bx,0,race.bz,id==1?PI/2:id==2?-PI/2:PI);
                check(race.inside(van),"Van outside bay "+id);
            }
        }
        for(int x=-180;x<=180;x+=5)survey("quay bay "+x,
            new Routes.Line(x,0,63).to(x,74).points(),0);
        for(int x=-160;x<=-135;x+=5)survey("dock bay "+x,
            new Routes.Line(x,0,-114).to(x,-127).points(),0);
    }
    /** Compare the packed render vertices with the eight world-space collider corners. */
    static void meshes(){
        Batch batch=new Batch(100);
        for(World.Solid s:w.solids){
            batch.clear();
            batch.solid(s);
            double c=cos(s.yaw),t=sin(s.yaw);
            int corners=0;
            for(int i=0;i<batch.nv;i++){
                int k=i*16;
                double x=batch.vertices.getFloat(k)-s.x,y=batch.vertices.getFloat(k+4),
                    z=batch.vertices.getFloat(k+8)-s.z;
                double across=x*c+z*t,ahead=x*t-z*c;
                if(abs(abs(across)-s.width*.5)<.00004&&abs(abs(ahead)-s.length*.5)<.00004&&
                    min(abs(y-s.top),abs(y-s.bottom))<.00004)
                    corners|=1<<((across>0?1:0)+(ahead>0?2:0)+(y>(s.bottom+s.top)*.5?4:0));
            }
            check(corners==255,s.name+" mesh #"+s.id+" at "+s.x+","+s.z);
        }
        for(World.Road r:w.roads){
            batch.clear();batch.road(r);
            for(int i=0;i<r.x.length;i++)check(
                abs(batch.vertices.getFloat(16*i)-r.x[i])<.00004&&
                abs(batch.vertices.getFloat(16*i+4)-r.y[i])<.00004&&
                abs(batch.vertices.getFloat(16*i+8)-r.z[i])<.00004,
                r.name+" surface #"+r.id+" vertex at "+r.x[i]+","+r.z[i]);
        }
    }
    static void dynamicGeometry(){
        Batch direct=new Batch(14000),stream=new Batch(14000,true);
        for(int model=0;model<3;model++){
            direct.clear();stream.clear();
            Car c=new Car(model);
            c.place(0,0,0,0);
            check(c.align(w),"car placement");
            Pose pose=new Pose();pose.capture(c);
            for(int i=0;i<9;i++){
                c.steer=.05*i;c.spin=.7*i;
                pose.draw(direct,c,.75,0xf4b849,true);
                pose.draw(stream,c,.75,0xf4b849,true);
                if(i==0){
                    // The glass and body must terminate below the sheet-metal roof.
                    for(int j=0;j<72;j++)
                        check(stream.nv>j&&direct.vertices.getFloat(16*j+4)<c.y+c.height-.03,
                            "coincident roof at vertex "+j+" car "+model);
                }
            }
            Harbor.gate(direct,new Race(1,false),false);
            Harbor.gate(stream,new Race(1,false),false);
            stream.publish(false);stream.publish(true);
            check(direct.nv==stream.nv&&direct.nf==stream.nf&&direct.nl==stream.nl,"buffer length");
            for(int j=0;j<direct.nv*16;j+=4)check(direct.vertices.getInt(j)==stream.vertices.getInt(j),"vertex "+j);
            for(int j=0;j<direct.nf;j++)check(direct.faces.get(j)==stream.faces.get(j),"face "+j);
            for(int j=0;j<direct.nl;j++)check(direct.lines.get(j)==stream.lines.get(j),"line "+j);
        }
        for(World.Sign sign:w.signs){direct.clear();Harbor.sign(direct,sign);check(direct.nv<2000,sign.text);}
        for(World.Solid s:w.solids){
            direct.clear();Harbor.detail(direct,s);
            check(direct.nv<2000,"detail chunk capacity "+s.name+" "+direct.nv);
        }
    }
    public static void main(String[] args){
        dynamicGeometry();
        network();routes();gates();meshes();
        System.out.printf(Locale.ROOT,"solids=%d surfaces=%d stripes=%d placements=%d max_height_error_m=%.4f max_grade=%.4f%n",
            w.solids.size(),w.roads.size(),w.marks.size(),placements,maxHeightError,maxGrade);
    }
}
