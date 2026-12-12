package com.ksu.phonegames.game42;

import android.os.SystemClock;
import java.io.File;

/** Instrumentation-only control workload. No pose writes. Resets to another
 * clean save at a repeat boundary. The clock, renderer and writer stay live. */
final class ShiftRun {
    final ShiftTour t;
    final Shift d;
    final Perf perf;
    City c;
    int phase;
    ShiftRun(ShiftTour t){this.t=t;d=t.drive;perf=t.dash.getScene().getPerf();}
    private void input(double gas,double brake,boolean reverse){
        d.getInput().set(0,gas,brake,0,reverse,false);
        d.getClock().input(System.nanoTime(),d.getInput());
    }
    private void role(int id){
        c.role(id);d.setFootY(0);d.setFootX(0);input(0,0,false);
    }
    private void control(double s){
        Person p=c.people[c.player];
        Car compact=c.cars[0];
        switch(phase){
            case 0: d.setHeading(Math.PI);phase++;break;
            case 1: if(s>2){d.setHeading(0);d.setFootY(1);phase++;}break;
            case 2: if(p.z<2.65){d.setFootY(0);c.interact();phase++;}break;
            case 3: if(p.car==0){input(1,0,false);phase++;}break;
            case 4: if(compact.z< -25){input(0,1,false);phase++;}break;
            case 5: if(Math.abs(compact.speed())<.1){c.act();phase++;}break;
            case 6: if(s>11){input(.84,0,false);phase++;}break;
            case 7: if(compact.z< -224||s>32){input(0,1,false);phase++;}break;
            case 8: if(Math.abs(compact.speed())<.2){
                    c.interact();phase++;
                }break;
            case 9: if(c.stage>=4&&c.shift==0&&p.car<0){
                    while(c.shift<7)c.nextShift();
                    if(c.stage==4)c.act();if(c.stage==5)c.act();c.act();
                    perf.event("FOLLOW "+c.follow+" "+c.notice);
                    role(5);input(.55,0,false);
                }
                if(s>36){role(4);input(.43,0,false);phase++;}break;
            case 10: if(s>41){input(0,1,false);phase++;}break;
            case 11: if(s>46){role(48);d.setFootX(.4);phase++;}break;
            case 12: if(s>49){role(3);c.act();phase++;}break;
            case 13: if(s>53){role(1);c.act();phase++;}break;
            case 14: if(s>56){role(25);phase++;}break;
            case 15: if(s>60){role(0);while(c.shift!=2)c.nextShift();role(48);c.act();phase++;}break;
            case 16: if(s>64){c.nextShift();phase++;}break;
            case 17: if(s>68){c.act();phase++;}break;
            case 18: if(s>73){c.nextShift();role(35);d.setFootY(.36);phase++;}break;
            case 19: if(s>81){role(25);d.setFootY(-.24);phase++;}break;
            case 20: if(s>89){role(3);c.act();phase++;}break;
            case 21: if(s>94){c.nextShift();c.nextShift();phase++;}break;
            case 22: if(s>97){c.act();role(50);phase++;}break;
            case 23: if(s>113){role(1);c.act();phase++;}break;
            case 24: if(s>117){c.act();role(3);phase++;}break;
            case 25: if(s>122){c.act();c.nextShift();c.act();phase++;}break;
            case 26: if(s>124){role(5);input(.65,0,false);phase++;}break;
            case 27: if(s>131){input(0,1,false);phase++;}break;
            case 28: if(s>135){c.act();role(1);phase++;}break;
            case 29: if(s>141){role(25);phase++;}break;
            default:
                // Inspect successive moving residents. A human takeover always
                // suspends their policy. Return control after each brief ride.
                int segment=(int)((s-142)/9);
                if(segment>=0&&phase==30+segment){
                    int who=segment%2==0?28+segment%16:6+segment%8;
                    role(who);
                    if(c.people[who].car>=0)input(.15,0,false);
                    else {d.setFootX(segment%4==0?.44:-.44);d.setFootY(.15);}
                    phase++;
                }
                if(s>292&&c.player!=25){role(25);d.setFootX(.35);}
        }
    }
    void run()throws Exception{
        boolean shortRun=t.marked("short");
        boolean simple=t.marked("simple");
        if(t.marked("flat"))d.setQuality(0);
        if(t.marked("shops"))d.setQuality(1);
        if(t.marked("art")){
            d.getCity().role(25);
            for(int q=0;q<=2;q++){
                d.setQuality(q);d.getCam().reset(d.getWorld(),d.getPlayer());
                d.reset();t.dash.getGl().requestRender();SystemClock.sleep(750);t.shot("quality"+q);
            }
            return;
        }
        CityStore[] stores=new CityStore[4];
        City[] starts=new City[4];
        for(int i=0;i<4;i++){
            stores[i]=new CityStore(t.inst.getTargetContext(),10+i,"trial.db");
            stores[i].load(simple?null:d.getModels());
            starts[i]=new City(simple?new PolicyBank():d.getModels().current());
            if(t.marked("sparse")){
                for(int j=6;j<14;j++)starts[i].leave(starts[i].people[j]);
            }
        }
        d.getStore().close();
        int previous=-1,prior=-1;
        synchronized(d){d.setStore(stores[0]);d.setCity(starts[0]);}
        t.tap(180,414);
        long start=SystemClock.elapsedRealtime();perf.start();
        while(true){
            double s=(SystemClock.elapsedRealtime()-start)*.001;
            if(s>(shortRun?65:1024))break;
            int round=s<120?0:Math.min(3,1+(int)((s-120)/300));
            synchronized(d){
                if(previous!=round){
                    if(previous>=0)d.persist();
                    d.setCity(c=starts[round]);d.setStore(stores[round]);phase=0;
                    previous=round;
                }
                control(round==0?s:s-120-(round-1)*300);
                if(phase!=prior){
                    perf.event("SHIFT "+round+" "+phase+" "+c.tick+" "+c.player+" "+c.stage+" "+c.follow+" "+c.pursuit+" "+c.notice);
                    prior=phase;
                }
                if(d.getStore().getError()!=null)throw new AssertionError(d.getStore().getError());
            }
            SystemClock.sleep(38);
        }
        perf.end();
        for(int i=0;i<4;i++)if(i!=previous)stores[i].close();
    }
}
