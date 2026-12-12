package com.ksu.phonegames.game42;

import static java.lang.Math.*;
import static com.ksu.phonegames.game42.Pilot.*;

/** A test driver for a continuous practice run, starting from the normal garage.
 * Only reads public driving state and emits ordinary analog inputs. */
final class Workload {
    final Pilot p=new Pilot(0);
    int ticks,graze;
    Workload(Drive d){
        // Garage, bridge, tower loop, west coast and waterfront approach (120 s).
        Routes.Line warm=start(0,0).follow(Routes.HIGH)
            .arc(-12,-250,-90).arc(-12,-274,90)
            .to(-24,-288).arc(0,-288,180).to(24,-274).arc(0,-274,90)
            .to(-200,-250).arc(-200,-230,-90)
            .to(-220,63).arc(-178,63,-90).to(-155,105);
        p.add(lane(warm.points(),2.4),8.73,false).pass();
        for(int round=0;round<3;round++)loop();
    }
    private void loop(){
        // Minute 1. Sprint east, stop at the waterfront and return via the wet strip.
        p.add(start(-155,105).to(181,105).points(),36,true);
        p.add(start(181,105).arc(181,83,-180).to(21,61).arc(21,40,90).to(0,27).points(),6.40,false);

        // Minute 2. Mix with cross traffic and slow to walking pace by the fork.
        Path city=p.add(start(0,27).to(0,22).arc(15,22,90).to(69,7).arc(69,-8,-90)
            .to(84,-37.6).arc(69,-37.6,-90).to(-69,-52.6).arc(-69,-37.6,-90)
            .to(-84,-8).arc(-69,-8,-90).to(-10,7).arc(-10,-8,-90)
            .to(5,-70).points(),13,false).pass();
        for(int i=0;i<city.target.length;i++){
            city.at(i,city.p);
            if(city.p[2]<-51 && city.p[0]>-69 && city.p[0]<69 && city.p[2]>-55)city.target[i]=6.5;
            if(city.p[2]<-51 && city.p[2]>-55 && abs(city.p[0]-5)<3.5)city.target[i]=1.0;
        }

        // Minute 3. Clear the crest, descend both hairpins, take the dock jump.
        Routes.Line ridge=start(5,-70).to(5,-227).arc(-18,-227,-90)
            .to(-139,-250).arc(-139,-236,-90)
            .follow(reversed(Routes.BENDS)).to(128,-150).arc(128,-130,90)
            .to(148,-74);
        Path hills=p.add(ridge.points(),30,false).pass();
        for(int i=0;i<hills.target.length;i++)hills.target[i]=min(hills.target[i],sqrt(max(60,55+7*(hills.total-i))));

        // Minute 4. Return via the side of the jump, reverse in the tunnel and
        // take the offset service lane leading into the alley.
        p.add(start(148,-74).to(148,-64).arc(156,-64,-180).to(164,-132.5).arc(144,-132.5,-90).to(43,-152.5).to(16,-155.5).to(-55,-155)
            .to(-94,-155).points(),20,true);
        p.add(start(-94,-155).to(-76,-155).points(),5,true).backwards();
        Path alley=p.add(start(-76,-155).to(-92,-155).arc(-92,-150,-180)
            .to(-64,-145).to(-21,-147).to(16,-147).arc(16,-135,90).to(28,-62)
            .arc(42,-62,-60).arc(28,-37.7513,60).to(42,-19).points(),17,false).pass();
        for(int i=0;i<alley.target.length;i++)alley.target[i]=min(alley.target[i],sqrt(max(64,60+10*(alley.total-i))));

        // Minute 5. Graze passing traffic and the ferry wall. Handbrake left.
        Path finish=p.add(start(42,-19).to(42,-14).arc(28,-14,90).to(21,1.2)
            .to(15,2.3).to(-18,2.3).to(-40,.20).to(-46,.20).to(-62,12).to(-85,17).to(-108,14.5).to(-155,14.5)
            .arc(-155,44.5,-90).to(-185,79).arc(-159,79,-90)
            .to(-155,105).points(),8.5,false).pass();
        for(int i=0;i<105;i++)finish.target[i]=3.35;
    }
    void control(Drive d,Controls cmd){
        // Eight paths per lap, indexed by progress. Regulate speed on the
        // approach to the start so small waits at junctions do not accumulate.
        int k=(p.part-1)%8;
        p.stopping=k==0?6.5:4.75;
        p.pace=k==3?1.195:1;
        if(k==7 && p.plan().progress>=115){
            double left=120+300*((p.part+7)/8)-ticks/60.;
            if(left>4)p.pace=clip((p.plan().total-p.plan().progress)/(left-.45)/8.5,.7,1.45);
        }
        cmd.copy(p.command(d));
        if(k==7 && d.player.x< -154 && d.player.x> -157 && d.player.z<18){cmd.hand=1;cmd.steer=-1;}
        if(k==7&&d.player.x<24&&d.player.x>-48){
            if(graze==0 && ticks%9==0)for(int i=1;i<d.count;i++){
                Car b=d.cars[i];
                double gap=d.player.x-b.x;
                if(b.vx>2 && b.z>0 && b.z<6 && gap>1.8&&gap<5.1)graze=20;
            }
            if(graze>0){cmd.steer=-1;graze--;}
        }
        if (p.done) cmd.set(0, .1, 0, 0, false, false);
        ticks++;
    }
}
