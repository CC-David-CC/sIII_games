package com.ksu.phonegames.game42;

import static java.lang.Math.*;

final class Drive implements FixedClock.Step {
    static final int ROAD=0,WIRE=1,COLLISION=2,FINISHED=3;
    static final String[] MODES={"road","wire","collision","finished"};
    final World world=new World();
    final Ghost ghost=new Ghost();
    final Chase cam=new Chase();
    final FixedClock clock=new FixedClock();
    final Car[] cars=new Car[9];
    final Pose[] last=new Pose[9];
    final Car[] others=new Car[8];
    final Car[] saved=new Car[24];
    final Controls controls=new Controls();
    final Traffic[] drivers=new Traffic[9];
    long seed;
    int queue;
    void traffic(long seed){
        this.seed=seed;count=1;
        for(int i=1;i<9;i++){drivers[i]=new Traffic(i,seed,this);count++;}
    }
    int count=1,model,mode=FINISHED,flags,head,history;
    long ticks,simUs;
    int screen; // 0 drive, 1 pause, 2 inspect
    boolean through,overlay;
    Car player;
    double blend=1;
    Drive(){
        for(int i=0;i<last.length;i++)last[i]=new Pose();
        garage(0);
    }
    Race race=new Race(0,false);
    void event(int id,int type,boolean practice){
        if(id==1)start(type,-170,0,45,PI*.5);
        else if(id==2)start(type,-175,0,27,PI*.5);
        else garage(type);
        if(id>=5 && !practice)traffic(42);
        race=new Race(id,practice);
        if(id!=0&&!practice)ghost.start(player);
    }
    void garage(int type){
        start(type,world.startX,world.startY,world.startZ,world.startYaw);
    }
    void start(int type,double x,double y,double z,double yaw){
        model=type;race=new Race(0,false);ticks=0;seed=0;
        ghost.clear();
        for(int i=0;i<saved.length;i++)saved[i]=new Car(model);
        count=1;
        player=cars[0]=new Car(type);
        player.place(x,y,z,yaw);player.align(world);
        head=history=0;
        remember();
        resetView();page(0);
    }
    void resetView(){
        cam.reset(world,player);
        for(int i=0;i<count;i++)last[i].capture(cars[i]);
        blend=1;
    }
    void page(int s){
        screen=s;clock.reset();controls.clear();controls.reverse=clock.active.reverse=player.reverse;blend=1;
    }
    void remember(){
        Car copy=saved[head];
        copy.place(player.x,player.y,player.z,player.yaw);
        copy.deck=player.deck;
        history=min(history+1,saved.length);head=(head+1)%saved.length;
    }
    boolean recover(){
        for(int i=min(2,history-1);i<history;i++){
            Car a=saved[(head+saved.length-i-1)%saved.length];
            int deck=a.deck;
            if(!a.align(world))continue;
            for(int j=1;j<count;j++)others[j-1]=cars[j];
            if(a.deck!=deck || !a.clear(world,others,count-1))continue;
            player.place(a.x,a.y,a.z,a.yaw);
            player.align(world);
            head=(head+saved.length-i)%saved.length;history-=i;
            race.invalidate("Recovered");resetView();page(0);
            return true;
        }
        return false;
    }
    void pump(long ns){
        if(screen!=0)return;
        long prev=clock.dropped;clock.pump(ns,this);if(clock.dropped>prev&&race.started)race.invalidate("Clock stall");blend=clock.alpha();
    }
    interface InputStream { void sample(Drive d, Controls command); }
    InputStream feed;
    final Controls streamed=new Controls();
    public void advance(Controls input){
        if(race.done)return;
        if(feed!=null){
            feed.sample(this,streamed);
            input=streamed;
            controls.copy(input);
        }
        if(race.id!=0&&!race.started&&input.gas<=.02)return;
        ticks++;
        for(int i=0;i<count;i++)last[i].capture(cars[i]);
        input.apply(player);
        boolean air=player.airtime>0;
        queue=0;
        for(int i=1;i<count;i++){
            if(ticks%3==1)drivers[i].tick(cars,count,i);
            if(drivers[i].waiting && abs(cars[i].speed())<2)queue++;
        }
        if(queue>0)flags|=2;
        Car.step(world,cars,count);
        Car p=player;
        race.step(last[0],p);
        if(race.id!=0&&!race.practice)ghost.sample(p,ticks);
        cam.update(world,p,input.look,false);
        if(ticks%24==0 && p.airtime==0 && p.contacts==0 && abs(p.slip)<.7 &&
                p.supported[0]&&p.supported[1]&&p.supported[2]&&p.supported[3])remember();
        flags|=(p.brake>.75?1:0)|(p.airtime>0?4:air?8:0)|(p.hand>.2?64:0)|(p.reverse?128:0)|
            (abs(p.steering)>.18?256:0)|(p.gas>.1?512:0);
        for(int i=0;i<p.contacts;i++)flags|=p.contactId[i]<0?32:16;
        if(p.y< -15)recover();
    }
}
