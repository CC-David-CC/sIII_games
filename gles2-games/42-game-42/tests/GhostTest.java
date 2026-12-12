package com.ksu.phonegames.game42;

import static java.lang.Math.*;

/** Production scoring and display replay in an independent drive. */
public final class GhostTest {
    static void medalAndGhost(int event,int car)throws Exception{
        Drive reference=new Drive();
        reference.event(event,car,false);
        Pilot pilot=Pilot.event(event,car);
        while(!reference.race.done && reference.ticks<9000)
            reference.advance(pilot.command(reference));
        int result=reference.race.total();
        assert reference.race.done&&!reference.race.practice&&reference.race.penalty==0;
        assert Medals.rank(event,car,result)==3:"gold "+event+" car "+car;
        for(int i=1;i<=3;i++){
            int target=Medals.target(event,car,i);
            assert Medals.rank(event,car,target)==i;
            assert Medals.rank(event,car,target+1)==i-1;
        }
        byte[] data=reference.ghost.save(event,car,result);
        Guide guide=new Guide();
        Drive replay=new Drive();
        replay.event(event,car,false);
        Ghost ghost=replay.ghost;
        assert !ghost.load(data,event,car,result+1);
        assert !ghost.load(data,event+1,car,result);
        assert !ghost.load(data,event,(car+1)%3,result);
        data[8]^=1;
        assert !ghost.load(data,event,car,result);
        data[8]^=1;
        data[43]^=1;
        assert !ghost.load(data,event,car,result);
        data[43]^=1;
        assert ghost.load(data,event,car,result);
        Batch batch=new Batch(256);
        pilot=Pilot.event(event,car);
        for(int t=0;t<result;t++){
            if(t%6==0){
                long before=Tape.hash(replay);
                guide.update(replay.player,replay.race);
                assert Double.isFinite(guide.x+guide.z)&&!guide.label.isEmpty();
                batch.clear();
                ghost.draw(batch,t);
                Car c=replay.player;
                assert batch.nv>0 && abs(batch.x0-c.x)<.01 && abs(batch.y0-c.y)<.01 &&
                        abs(batch.z0-c.z)<.01 : "drift "+event+"/"+car+" at "+t;
                assert Tape.hash(replay)==before;
            }
            replay.advance(pilot.command(replay));
        }
        assert Tape.hash(replay)==Tape.hash(reference);
        batch.clear();ghost.visible=false;ghost.draw(batch,0);
        assert batch.nv==0;
        ghost.visible=true;ghost.draw(batch,result+1);
        assert batch.nv==0;
        replay.event(event,car,true);
        assert !ghost.ready();
        System.out.printf("%d,%d,%d,%d,%d,%d,%d%n",event,car,result,
                Medals.target(event,car,1)/60,Medals.target(event,car,2)/60,
                Medals.target(event,car,3)/60,data.length);
    }
    static void longRecording()throws Exception{
        Car c=new Car(0);Ghost ghost=new Ghost();ghost.start(c);
        for(int t=1;t<=120000;t++){
            c.x=150*sin(t*.001);
            ghost.sample(c,t);
        }
        byte[] data=ghost.save(1,0,120000);
        assert data.length<=49188;
        assert ghost.load(data,1,0,120000);
        Batch b=new Batch(256);
        ghost.draw(b,42000);assert abs(b.x0-150*sin(42))<.02;
    }
    public static void main(String[] args)throws Exception{
        longRecording();
        System.out.println("event,car,clean_ticks,bronze_s,silver_s,gold_s,ghost_bytes");
        for(int car=0;car<3;car++)for(int id=1;id<=6;id++)medalAndGhost(id,car);
    }
}
