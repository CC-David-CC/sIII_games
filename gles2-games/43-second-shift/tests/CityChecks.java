package com.ksu.phonegames.game42;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import static java.lang.Math.*;

/** Real physics, scheduling, shipped policies, save codec and in-game outbox. */
public final class CityChecks {
    static byte[] weights;
    static PolicyBank bank(){return PolicyBank.read(weights);}
    static City fresh(){return new City(bank());}
    static void run(City c,int n){for(int j=0;j<n;j++)c.step();}
    static void seats(City c){
        boolean[] occupied=new boolean[64];
        for(int v=0;v<24;v++)for(int seat=0;seat<2;seat++){
            int id=(seat==0?c.driver:c.passenger)[v];if(id<0)continue;
            Person p=c.people[id];
            assert !occupied[id]&&p.car==v&&p.seat==seat&&c.service[v]==0;
            assert p.deck==c.cars[v].deck&&p.x==c.cars[v].x;
            occupied[id]=true;
        }
        for(Person p:c.people)assert occupied[p.id]==(p.car>=0);
    }
    static City roundTrip(City c){
        seats(c);byte[] bytes=c.save();City d=City.restore(bank(),bytes);
        assert Arrays.equals(bytes,d.save()):"snapshot drift";
        bytes[bytes.length-1]^=1;
        try{City.restore(bank(),bytes);throw new AssertionError("checksum");}catch(IllegalArgumentException expected){}
        seats(d);return d;
    }
    static void delivery(){
        City c=fresh();Person p=c.people[0];c.walkZ=-1;run(c,43);c.walkZ=0;c.interact();
        run(c,5);assert p.door==13&&p.car<0;City d=roundTrip(c);
        run(c,16);run(d,16);assert Arrays.equals(c.save(),d.save());assert p.car==0;
        c.controls.gas=1;run(c,200);c.interact();assert p.door==0;
        c.controls.set(0,0,1,0,false,false);run(c,125);
        c.act();assert c.completed&&c.score==100:c.notice;
        c.nextShift();assert c.completedMask==1&&c.shift==1;
        byte[] start=c.save();run(c,12);City branch=c.replay(1);
        assert branch.tick==c.shiftStart&&branch.shift==1&&branch.player==1&&c.player==0;
        assert branch.cars[0].z==City.restore(bank(),start).cars[0].z;
        c.interact();run(c,18);seats(c);assert p.car<0;roundTrip(c);
        System.out.printf("Opening: delivered and exited at (%.2f,%.2f). Alternate role tick %d%n",p.x,p.z,branch.tick);
    }
    static void crossing(){
        City c=fresh();c.board(0,0,0);Car a=c.cars[0];
        c.controls.set(0,.65,0,0,false,false);
        boolean high=false;
        for(int i=0;i<1300;i++){
            c.step();
            if(a.z< -145){
                assert a.y>6&&a.deck!=c.cars[3].deck;high=true;break;
            }
        }
        assert high:"upper deck missed";
        c.controls.set(0,0,1,0,false,false);run(c,260);
        c.interact();run(c,20);assert c.people[0].car<0&&c.people[0].y>6;
        c.interact();run(c,20);assert c.people[0].car==0;
        roundTrip(c);
        // Same planar location downstairs is safe. An invalid landing must keep ownership.
        Car low=c.cars[3];Person v=c.people[4];double x=low.x,z=low.z;
        low.place(1000,0,1000,0);assert !c.leave(v)&&v.car==3&&c.driver[3]==4;
        low.place(x,0,z,Math.PI/2);assert c.leave(v)&&v.y<1;seats(c);
        System.out.printf("Stacked decks: upper y=%.2f; lower y=%.2f; blocked exit retained seat%n",a.y,v.y);
    }
    static void roleIsolation(){
        City x=fresh(),y=fresh();
        // Same observer, same physically local history. Perturb a distant, unrelated walker.
        y.people[60].workX+=4;y.people[60].remember(0,"TOLD","Boat late");
        for(int t=0;t<240;t++){
            x.step();y.step();
            for(int id:new int[]{1,25,65}){
                assert Arrays.equals(x.policies.observe(id).copy(),y.policies.observe(id).copy());
                assert Arrays.equals(x.policies.scores(id),y.policies.scores(id));
            }
        }
        delayedCorrection(fresh(),fresh(),1);
        byte[] swapped=weights.clone();
        int size=PolicyBank.PARAM*4, a=PolicyBank.HEADER+size, b=a+size;
        for(int k=0;k<size;k++){
            byte v=swapped[a+k];swapped[a+k]=swapped[b+k];swapped[b+k]=v;
        }
        System.arraycopy(PolicyBank.digest(swapped,swapped.length-32),0,swapped,swapped.length-32,32);
        assert !Arrays.equals(swapped,weights);
        delayedCorrection(new City(PolicyBank.read(swapped)),new City(PolicyBank.read(swapped)),2);
    }
    static void delayedCorrection(City x,City y,int policy){
        run(x,240);run(y,240);
        // Identical official correction, different personal delivery time.
        assert x.corrected&&y.corrected;
        y.correctAt+=600;
        for(int j=0;j<730;j++){
            boolean same=x.people[1].informed<0;
            x.step();y.step();
            if(same&&x.people[1].informed<0){
                assert x.cars[1].x==y.cars[1].x&&x.cars[1].z==y.cars[1].z;
                assert Arrays.equals(x.policies.observe(1).copy(),y.policies.observe(1).copy());
                assert Arrays.equals(x.policies.scores(1),y.policies.scores(1));
            }
        }
        assert x.people[1].informed>=0&&y.people[1].informed>x.people[1].informed;
        assert x.cars[1].x>18&&x.cars[1].y<1&&y.cars[1].y>3;
        System.out.printf("Officer policy %d receipts %d vs %d; resulting decks y=%.2f vs %.2f%n",
            policy,x.people[1].informed,y.people[1].informed,x.cars[1].y,y.cars[1].y);
    }
    static void intake(){
        City c=fresh();
        run(c,90);assert c.stage>=2&&c.crash>=0;
        List<Ledger.Change> records=c.ledger.drain();
        City d=roundTrip(c);
        for(int t=0;t<2550;t++){
            c.step();d.step();
            if(t%120==0){seats(c);assert Arrays.equals(c.save(),d.save()):"reload diverged "+t;}
        }
        assert c.stage==7&&c.corrected&&c.secondDone;
        records.addAll(c.ledger.drain());
        String[] steps={"SOURCE","ASSIGN","ACK","CORRECT","ARRIVE","CLEAR","CLOSE","DRAFT","SUBMIT","RETURN","SUBMIT","APPROVE","PUBLISH"};
        int n=0,source=-1;
        Set<Integer> speakers=new HashSet<>();
        for(Ledger.Change r:records)if(r.incident==1){
            if(r.kind.equals("SOURCE"))source=r.actor;
            if(r.kind.equals("CALLER"))speakers.add(r.actor);
            if(n<steps.length&&r.kind.equals(steps[n]))n++;
        }
        assert n==steps.length&&source>=0&&!speakers.contains(source)&&!speakers.isEmpty();
        boolean collision=false;
        for(int i=0;i<c.history.size;i++)if(c.history.tick(i)==c.crash){
            collision=true;assert c.history.car(i,4)==3;
            assert c.history.detail(i,4).contains("SAW");
            assert c.history.detail(i,67).contains("Driver 4");
        }
        assert collision;
        c.nextShift();assert c.history.size==0;
        City next=roundTrip(c);assert next.stage==7&&next.bulletin.equals(c.bulletin);
        System.out.println("Live call "+String.join(" > ",steps)+"; "+(speakers.size()+1)+" speakers; resume byte-identical");
    }
    // Deliberately short placement fixtures. These check the objective gates, NPC
    // interactions and consequences, not whether a human can drive to every stop.
    static void park(City c,int v,double x,double y,double z){
        Car a=c.cars[v];a.place(x,y,z,0);assert a.align(c.world):"invalid fixture";
        if(c.driver[v]>=0)c.aboard(c.people[c.driver[v]]);
        if(c.passenger[v]>=0)c.aboard(c.people[c.passenger[v]]);
        c.goals();
    }
    static void complete(City c){
        assert c.completed:"shift "+(c.shift+1)+"  "+c.task()+" / "+c.notice;
        roundTrip(c);
        if(c.shift<11)c.nextShift();
    }
    static void campaign(){
        City c=fresh();c.board(0,0,0);run(c,2400);
        assert c.stage==7;park(c,0,0,0,-42);c.act();complete(c);
        assert c.people[25].memory().contains("Parts arrived");
        run(c,1150);
        Person dev=c.people[25];
        park(c,0,dev.x+2,0,dev.z);c.act();run(c,19);
        assert c.passenger[0]==25&&c.mission==1:c.notice;
        park(c,0,42,0,0);c.act();run(c,20);assert dev.car<0;complete(c);
        park(c,0,3,0,-150);c.act();assert c.statement;complete(c);
        assert c.player==3&&c.stage==1;
        c.act();assert c.stage==2;run(c,135);c.act();assert c.corrected;complete(c);
        park(c,0,78,0,-58);c.act();complete(c);
        c.interact();run(c,18);c.act();assert c.hail>=0;
        int hailed=c.hail;
        run(c,120);Car taxi=c.cars[hailed];
        for(int i=0;i<600&&abs(taxi.speed())>.1;i++)c.step();
        assert abs(taxi.speed())<.55:taxi.speed();
        Person courier=c.people[0];assert courier.car<0:c.notice;
        courier.x=taxi.x-1.55*taxi.fz;courier.z=taxi.z+1.55*taxi.fx;courier.y=taxi.y;
        c.interact();run(c,18);assert courier.seat==1:c.notice;
        run(c,120);c.interact();run(c,140);
        if(courier.car>=0){c.interact();run(c,18);}
        assert courier.car<0&&c.ride==hailed;
        c.board(0,0,0);park(c,0,-42,0,0);
        c.act();complete(c);
        assert c.player==1;
        for(int i=0;i<60&&c.stage<2;i++)c.step();
        if(c.stage==2)c.act();
        park(c,1,0,0,-151);
        for(int i=0;i<4&&!c.completed;i++)c.act();
        complete(c);
        Person florist=c.people[5];park(c,florist.car,-42,0,-50);park(c,1,-36,0,-50);
        c.act();assert c.follow==5;c.act();complete(c);
        for(int i=0;i<3&&!c.completed;i++)c.act();
        assert c.stage==7;complete(c);
        park(c,0,-4,0,2);c.wear[0]=32;c.act();
        assert c.service[0]>0&&c.driver[0]==-1;
        assert roundTrip(c).service[0]==c.service[0];
        try{c.board(0,0,0);throw new AssertionError("service");}catch(IllegalStateException expected){}
        run(c,3601);assert c.service[0]==0&&c.wear[0]==0;
        courier.x=dev.x;courier.z=dev.z;courier.y=dev.y;c.act();
        assert c.mission==2;
        courier.x=c.cars[0].x+1.7;courier.z=c.cars[0].z;
        c.interact();run(c,18);complete(c);
        park(c,0,0,12,-250);c.act();complete(c);
        c.role(1);park(c,1,0,0,0);c.act();complete(c);
        assert c.completedMask==4095;
        System.out.printf("Twelve objective fixtures %03x, score %d, callback case %d%n",c.completedMask,c.score,c.incident);
    }
    static void swaps(){
        City c=fresh();
        // Two trained policies crossing the identical starting pose on empty apron.
        // Preserve both wear and memory through the transfer and a second handoff.
        int compact=15,van=14;
        assert c.cars[compact].model==0&&c.cars[van].model==2;
        c.wear[van]=37;c.people[30].remember(5,"TOLD","Late ferry");
        double[] travelled=new double[4];
        for(int k=0;k<4;k++){
            int id=30+k/2,v=k%2==0?compact:van;
            park(c,v,150,0,38);
            c.board(id,v,0);
            for(int j=0;j<90;j++){
                c.gap[v]=32;c.turn[v]=0;c.look[v]=8;c.cruise[v]=7;
                if(j%10==0)c.decide(c.people[id]);
                if(j%3==0)c.motor(v);
                Car.step(c.world,new Car[]{c.cars[v]},1);
                c.aboard(c.people[id]);
            }
            travelled[k]=38-c.cars[v].z;
            park(c,v,150,0,38);
            assert c.leave(c.people[id]);park(c,v,160+5*(v%2),0,38);
        }
        assert c.wear[van]==37&&c.wear[compact]==0;
        assert c.people[30].memory().contains("Late ferry")&&c.people[31].count==0;
        assert travelled[0]>travelled[1]&&travelled[2]>travelled[3];
        assert travelled[0]==travelled[2]&&travelled[1]==travelled[3];
        System.out.println("Compact/van metres for drivers 30,31 "+Arrays.toString(travelled));
    }
    static void streetDetails(){
        City c=fresh();
        Car a=c.cars[1],copy=new Car(a.model);
        a.reverse=true;a.hand=1;a.brake=.75;c.stage=3;
        c.history.record(c);
        a.reverse=false;a.hand=a.brake=0;c.stage=5;
        c.history.record(c);
        c.history.place(0,1,copy);
        assert copy.reverse&&copy.hand==1&&copy.brake==.75&&c.history.responding(0,1);
        assert c.history.detail(0,65).contains("Reverse");
        c.history.place(1,1,copy);
        assert !copy.reverse&&copy.hand==0&&copy.brake==0&&!c.history.responding(1,1);
        c.shift=1;
        assert c.approach(2,0).contains("car");
        c.board(0,0,0);
        assert c.approach(4,0).contains("Park");
        assert c.approach(3,0).contains("Pick up");
        assert c.approach(2,-7).contains("below");
        c=fresh();
        park(c,0,0,0,70);
        assert c.clearBehind(c.cars[0]);
        Car compact=c.cars[0];
        compact.place(0,0,119,0);
        assert !c.clearBehind(compact);
        for(int side:new int[]{-1,1}){
            c=fresh();
            park(c,0,0,0,70);
            Person p=c.people[31];
            p.x=4*side;p.y=0;p.z=70;p.workX=-p.x;p.workZ=70;p.leg=p.rest=0;
            boolean passed=false;
            for(int i=0;i<840&&p.leg==0;i++){
                c.pedestrian(p);
                assert !StreetSpace.touches(c.cars[0],p.x,p.z-70,0,-1,StreetSpace.R);
                passed|=Math.abs(p.z-70)>2;
            }
            assert passed&&p.leg==1:"Walker stuck at parked car";
            p.x=0;p.z=73;
            assert !c.clearBehind(c.cars[0]);
        }
    }
    public static void main(String[] args)throws Exception{
        weights=Files.readAllBytes(Paths.get("app/src/main/assets/city.nn"));
        delivery();crossing();roleIsolation();intake();campaign();swaps();streetDetails();
    }
}
