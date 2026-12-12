package com.ksu.phonegames.pocket_pet;

public class PetTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        for(int i=0;i<6;i++)for(int lag=0;lag<=200;lag+=10){
            Pet p=new Pet(i);
            for(int n=0;n<100 && p.task()!=Pet.DREAM;n++){
                int task=p.task();
                if(task==Pet.YARN){
                    for(int j=0;j<500 && Math.abs(p.yarn()-p.target())>p.radius();j++)p.tick(.016);
                    p.tick(lag*.001);
                }
                int input=task==Pet.FOOD?p.snack():task+2;
                int result=p.act(input);
                if(result<0){p.tick(.25);continue;}
                check(result==1 && p.act(input)==0);
                p.tick(.33);
                Pet r=Pet.restore(p.pack());
                check(r.pack().equals(p.pack()));
                r.tick(6);
                p=r;
            }
            check(p.task()==Pet.DREAM && p.energy==100);
        }
        for(int day=0;day<6;day++){
            Pet dayPet=new Pet(day);
            for(int i=0;i<3;i++){
                int x=dayPet.windowX();
                check(x>=86 && x<=274);
                check(!dayPet.spot(x,168) && dayPet.spot(x,109));
                check(!dayPet.spot(x,109));
                dayPet=Pet.restore(dayPet.pack());
                check(dayPet.sightings==i+1 && dayPet.misses==0 && dayPet.step==0);
            }
            check(!dayPet.spot(dayPet.windowX(),109));
        }
        check(Pet.restore("4,1,2,51,62,0.0,0.0").day==4);
        for(String damage:new String[]{"4,1,", "x,1,2,51,62,0.0,0.0", "90,1,2,51,62,0.0,0.0", "4,1,2,51,62,NaN,0.0"})
            check(Pet.restore(damage).day==0);
        Pet p=new Pet(0);
        check(p.act(1)==-1 && p.step==0);
        System.out.println("126 days passed, including mid-action restoration");
    }
}
