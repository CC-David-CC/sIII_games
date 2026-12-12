package com.ksu.phonegames.pocket_pet;

final class Pet {
    static final int FOOD=0, YARN=1, PAT=2, BED=3, SLEEP=4, DREAM=5;
    static final String[] DAYS={"First hello","Picnic","Zoomies","Rainy day","Moon bounce","Sleepover"};
    static final String[] SNACK={"Fish","Chicken","Treat"};
    // Meal, catch, and head scratch. Each entry consumes one interaction.
    static final String[] TASKS={"0112","002112","111022","22011012","01110112","20110211102"};
    int day, step, misses, hunger, energy;
    double clock, animation;
    Pet(int day){
        this.day=day;
        hunger=day==1?88:56;
        energy=day==2?100:82;
    }
    int task(){
        if(step>=TASKS[day].length()+2)return DREAM;
        if(step>TASKS[day].length())return SLEEP;
        if(step==TASKS[day].length())return BED;
        return TASKS[day].charAt(step)-'0';
    }
    int snack(){return (day+step*2)%3;}
    double yarn(){
        double wave=clock*(1.15+day*.18);
        return 180+126*Math.sin(wave+(day>=4?.27*Math.sin(2*wave):0));
    }
    double target(){return day<2?180:step%2==0?124:236;}
    int radius(){return 55-3*day+Math.min(25,misses*5);}
    int stars(){return misses==0?3:misses<=3?2:1;}
    void tick(double dt){
        if(task()==DREAM)return;
        if(animation>0){
            animation=Math.max(0,animation-dt);
            if(animation==0){
                if(task()==SLEEP)energy=100;
                step++;
                clock=0;
            }
        }else clock+=dt;
    }
    // 0 locked, -1 recoverable miss, 1 successful interaction
    int act(int input){
        int t=task();
        if(animation>0 || t>=SLEEP)return 0;
        if(t==FOOD && input!=snack() || t==YARN && (input!=3 || Math.abs(yarn()-target())>radius())){
            misses++;
            return -1;
        }
        if(t==PAT && input!=4 || t==BED && input!=5)return 0;
        animation=.68;
        if(t==FOOD)hunger=Math.max(0,hunger-42);
        if(t==YARN){energy=Math.max(5,energy-13);hunger+=5;}
        if(t==PAT)energy=Math.max(5,energy-9);
        if(t==BED){step++;animation=5;}
        return 1;
    }
    String pack(){
        return day+","+step+","+misses+","+hunger+","+energy+","+clock+","+animation;
    }
    static Pet restore(String data){
        if(data==null)return new Pet(0);
        String[] a=data.split(",");
        Pet p=new Pet(Integer.parseInt(a[0]));
        p.step=Integer.parseInt(a[1]);
        p.misses=Integer.parseInt(a[2]);
        p.hunger=Integer.parseInt(a[3]);
        p.energy=Integer.parseInt(a[4]);
        p.clock=Double.parseDouble(a[5]);
        p.animation=Double.parseDouble(a[6]);
        return p;
    }
}
