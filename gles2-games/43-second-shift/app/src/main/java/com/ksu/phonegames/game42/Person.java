package com.ksu.phonegames.game42;

/** A stable citizen. Identity and recollections stay here when a seat changes. */
final class Person {
    private static final String[] NAMES=("Kit Nia Ivo Mina Ro Cal Jun Bea Reed Jae Tess Gale Luca Mia Arun Lia Otto Paz Ash Mae Leo Pip Eve Felix Yas Dev Sid Noa Tali Art Jo Remi Elio Suri Ellis Ira Kai River Mo Arden Max Lin Sam Hugo Sol Tia Rune Vic Olive Rae Flynn Nat Joy Ali Alma Cam Dia Indy Ren Lou Fin Maeve Lea Ari").split(" ");
    final int id;
    final String name, job;
    int car=-1,seat=-1,deck,action,door,doorCar=-1,doorSeat=-1;
    int due, rest, leg, assigned=-1, seen=-1, told=-1, informed=-1, lastAction, reports;
    double x,y,z,yaw,pace,homeX,homeZ,workX,workZ,stress;
    boolean near=true;
    String goal="Go to work", reason="";
    final String[] memories=new String[8];
    int count;
    Person(int i){
        id=i; name=NAMES[i];
        job=i==0?"Courier":i<=2?"Patrol":i==3?"Dispatch":i==4?"Van driver":i==5?"Florist":i==6?"Taxi":
            i==25?"Mechanic":i==26?"Supervisor":new String[]{"Ferry crew","Porter","Baker","Dockhand","Clerk","Loader"}[i%6];
    }
    String memory(){return count==0?"No statement":memories[(count-1)&7];}
    void remember(int tick,String kind,String text){memories[count++&7]=tick/60+"s "+kind+" / "+text;}
}
