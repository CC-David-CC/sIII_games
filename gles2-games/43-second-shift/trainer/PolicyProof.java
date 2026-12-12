package com.ksu.phonegames.game42;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import static com.ksu.phonegames.game42.Observation.*;
import static java.lang.Math.*;

final class PolicyProof {
    final byte[] bytes;
    final Path dir;
    static final int BLOCK=4*PolicyBank.PARAM;
    PolicyProof(Path dir)throws Exception{this.dir=dir;bytes=Files.readAllBytes(dir.resolve("city.nn"));}
    static void check(boolean pass,String message){if(!pass)throw new AssertionError(message);}
    static byte[] seal(byte[] data){
        System.arraycopy(PolicyBank.digest(data,data.length-32),0,data,data.length-32,32);
        return data;
    }
    byte[] swap(int a,int b){
        byte[] output=bytes.clone();
        System.arraycopy(bytes,32+BLOCK*a,output,32+BLOCK*b,BLOCK);
        System.arraycopy(bytes,32+BLOCK*b,output,32+BLOCK*a,BLOCK);
        return seal(output);
    }
    void invalid(byte[] b){
        try{
            PolicyBank.read(b);
            throw new AssertionError("invalid update accepted");
        }catch(IllegalArgumentException expected){}
    }
    void vectors()throws Exception{
        PolicyBank bank=PolicyBank.read(bytes);
        float largest=0;
        int n=0;
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(Files.newInputStream(dir.resolve("vectors.bin"))))){
            Controls u=new Controls();
            while(in.available()>0){
                int i=in.readInt(),role=in.readInt();
                Observation o=bank.input(i,role,n++);
                for(int j=0;j<WIDTH;j++)o.x[j]=in.readFloat();
                if(i<64)bank.decide(i);else bank.motion(i,u);
                for(float y:bank.scores(i))largest=max(largest,abs(y-in.readFloat()));
            }
        }
        check(n>=88&&largest<.0001,"Python vector mismatch "+largest);
        System.out.println("Python vs Java vectors="+n+" max raw difference="+largest);
    }
    void adoption()throws Exception{
        Path files=Files.createTempDirectory(dir,"store");
        Path update=files.resolve("update.nn"),pair=files.resolve("policies.pair");
        PolicyStore store=new PolicyStore(files.toFile(),bytes);
        byte[] bad=bytes.clone();bad[100]^=1;
        invalid(bad);invalid(Arrays.copyOf(bytes,100));
        invalid(seal(ByteBuffer.wrap(bytes.clone()).putInt(4,0).array()));
        invalid(seal(ByteBuffer.wrap(bytes.clone()).putInt(20,2).array()));
        invalid(seal(ByteBuffer.wrap(bytes.clone()).putFloat(48,Float.NaN).array()));
        Files.write(update,bad);
        check(store.adopt().generation()==1,"damaged update changed active bank");
        City c=new City(store.current());
        c.people[25].remember(3,"SAW","Car arrived");
        c.stage=3;
        String memory=c.people[25].memory();
        byte[] save=c.save();
        byte[] next=Files.readAllBytes(dir.resolve("update.nn"));
        Files.write(update,next);
        check(store.adopt().generation()==2,"lesson install");
        Files.write(files.resolve("policies.tmp"),Arrays.copyOf(next,77));
        store=new PolicyStore(files.toFile(),bytes);
        check(store.current().generation()==2,"interrupted installation");
        c=City.restore(store.current(),save);
        check(c.people[25].memory().equals(memory)&&c.stage==3,"install changed memory");
        c=City.restore(store.rollback(),c.save());
        check(c.policies.generation()==1&&c.people[25].memory().equals(memory)&&c.stage==3,"rollback changed history");
        check(new PolicyStore(files.toFile(),bytes).current().generation()==1,"rollback durability");
        Files.delete(pair);Files.delete(files);
        System.out.println("Bad length/digest/schema/output count/NaN rejected. Commit, interrupted install, restart and rollback OK");
    }
    void hidden(){
        PolicyBank a=PolicyBank.read(bytes),b=PolicyBank.read(bytes);
        Observation o=a.input(25,WALKER,0);
        float[] before=o.copy();o.set(GAP,0);check(!Arrays.equals(before,o.x),"missing equals measured zero");
        City one=new City(a,500),two=new City(b,500);
        two.people[63].due+=1200;two.people[63].workX+=5;
        two.people[63].remember(0,"TOLD","Delayed shift");
        one=City.restore(a,one.save());two=City.restore(b,two.save());
        for(int t=0;t<600;t++){
            one.step();two.step();
            for(int i:new int[]{25,1,65}){
                check(Arrays.equals(a.observe(i).x,b.observe(i).x),"unrelated state input "+t);
                check(Arrays.equals(a.scores(i),b.scores(i)),"unrelated state proposal "+t);
            }
        }
        System.out.println("Unrelated distant schedule, destination and memory differ. 600 ticks, 3 observers byte identical");
    }

    // Delay one already accepted correction in a second copy of the same world.
    void correction(byte[] model)throws Exception{
        City a=new City(PolicyBank.read(model),43),b=new City(PolicyBank.read(model),43);
        a.role(-1);b.role(-1);
        int first=-1;
        double separation=0;
        String initial="",end="";
        for(int t=0;t<2800;t++){
            if(a.corrected&&first==-1){
                b.correctAt+=900;
                first=t;
            }
            a.step();b.step();
            if(a.people[1].informed<0&&a.stage<=3){
                check(Arrays.equals(a.policies.observe(1).x,b.policies.observe(1).x),"premature response");
                check(Arrays.equals(a.policies.scores(1),b.policies.scores(1)),"premature decision");
            }
            if(a.people[1].informed>=0&&b.people[1].informed<0){
                double delta=City.range(a.people[1],b.cars[1]);
                if(delta>separation){
                    separation=delta;
                    initial=a.people[1].memory()+" | "+b.people[1].memory();
                }
            }
            if(b.people[1].informed>=0){end=b.people[1].memory();break;}
        }
        System.out.printf("Delayed correction offset=900 ticks, %s, later %s, max distance (deck weighted)=%.2f m%n",initial,end,separation);
        check(first>=0&&separation>.01&&!end.isEmpty(),"information did not change route");
    }
    void contribution(){
        byte[] ablate=bytes.clone();
        int k=32+69*BLOCK;
        Arrays.fill(ablate,k,k+BLOCK,(byte)0);
        City a=new City(PolicyBank.read(bytes),43),b=new City(PolicyBank.read(seal(ablate)),43);
        double maxOffset=0;
        for(int t=0;t<300;t++){
            a.step();b.step();maxOffset=max(maxOffset,hypot(a.cars[5].x-b.cars[5].x,a.cars[5].z-b.cars[5].z));
        }
        check(maxOffset>1,"frozen vehicle policy");
        System.out.printf("Zeroed vehicle 5 network only. 5s max trajectory separation %.2f m%n",maxOffset);
        // Replay exactly the same driver observations through other fitted policies.
        int split=0;
        for(int i=0;i<=100;i++){
            int[] votes=new int[15];
            for(int j=4;j<64;j++){
                a.policies.input(j,DRIVER,i).set(GAP,i/10.).set(SPEED,5).set(STRESS,.5).set(DISTANCE,16);
                votes[a.policies.decide(j)]++;
            }
            if(Arrays.stream(votes).max().getAsInt()<60)split++;
        }
        check(split>0,"no learned personalization");
        System.out.println("Matched gap sweep, divergent choices "+split+"/101 among 60 resident policies");
    }
    City swapScene(int driver,int vehicle,double gap,byte[] model){
        City c=new City(PolicyBank.read(model),8833);
        c.role(-1);c.stage=7;
        Car a=c.cars[vehicle];
        if(c.driver[vehicle]>=0)check(c.leave(c.people[c.driver[vehicle]]),"initial driver exit");
        a.place(0,0,105,-PI/2);a.align(c.world);
        Car obstacle=c.cars[23];
        obstacle.place(-gap-(a.length+obstacle.length)*.5,0,105,-PI/2);
        obstacle.align(c.world);
        c.lane[vehicle]=0;c.cruise[vehicle]=8;
        c.board(driver,vehicle,0);
        c.sense(vehicle);
        c.decide(c.people[driver]);
        return c;
    }
    double trip(int driver,int v,double gap,byte[] weights){
        City c=swapScene(driver,v,gap,weights);
        Car a=c.cars[v];
        Person p=c.people[driver];
        int choice=p.action;
        Car[] pair={a,c.cars[23]};
        pair[1].hand=1;
        double oneSecond=0;
        for(;c.tick<180;c.tick++){
            if(c.tick%3==0)c.sense(v);
            if(c.tick%10==0)c.decide(p);
            if(c.tick%3==0)c.motor(v);
            Car.step(c.world,pair,2);
            c.aboard(p);
            if(c.tick==59)oneSecond=a.speed();
        }
        System.out.printf("driver=%d car=%d gap=%.2f initial=%s speed1s=%.3f distance3s=%.3f%n",
            driver,v,gap,action(choice),oneSecond,-a.x);
        return oneSecond;
    }
    void swapDrivers(){
        // A held-out road on the same physical harbor. Reuse City.sense and
        // City.motor by temporarily substituting the coast survey line.
        double[][] original=City.ROUTES[0];
        City.ROUTES[0]=Routes.COAST;
        try{
            int go=-1,yielding=-1;double lo=1000,hi=-1000;
            double gap=4.5;
            for(int i=25;i<64;i++){
                City c=swapScene(i,0,gap,bytes);
                int a=c.people[i].action;
                double diff=c.policies.scores(i)[PROCEED]-c.policies.scores(i)[YIELD];
                if(a==PROCEED&&diff>hi){hi=diff;go=i;}
                if(a==YIELD&&diff<lo){lo=diff;yielding=i;}
            }
            check(go>=0&&yielding>=0,"matched driver contrast");
            System.out.println("Unseen coast road. Same obstacle clearance. Contrasting learned decisions at 4.5 m.");
            double compact=trip(go,0,gap,bytes),van=trip(go,3,gap,bytes);
            double other=trip(yielding,0,gap,bytes);
            trip(yielding,3,gap,bytes);
            System.out.println("Swap driver models only, then car models only, then restore");
            double driverControl=trip(go,0,gap,swap(go,yielding));
            double carControl=trip(go,0,gap,swap(64,67));
            double restored=trip(go,0,gap,bytes);
            check(abs(compact-van)>.01&&abs(compact-other)>.01,"no physical or learned effect");
            check(restored==compact&&driverControl!=compact&&carControl!=compact,"swap equivalence");
        }finally{City.ROUTES[0]=original;}
    }
    public static void main(String[] args)throws Exception{
        Locale.setDefault(Locale.ROOT);
        PolicyProof test=new PolicyProof(Paths.get(args[0]));
        test.hidden();test.contribution();test.swapDrivers();
        test.correction(test.bytes);test.correction(test.swap(1,2));
        if(args.length>1){test.vectors();test.adoption();}
    }
}
