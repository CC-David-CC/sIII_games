package com.ksu.phonegames.game42;

import static java.lang.Math.*;

/** Next bearing is estimated from position and elevation. This class has no
 * access to an input object and never advances an event. */
final class Guide {
    double x,z;
    String label;
    static final double[][] BEACON=new Routes.Line(0,0,0).follow(Routes.HIGH)
        .follow(Routes.TOWER).points();
    static final double[][] DOWN=Routes.shift(Routes.LOW,0,true);
    static final double[][] SHORT=Routes.shift(Routes.EXPRESS,0,true);
    static final double[][] SAIL=Routes.shift(Routes.HIGH,0,true);
    static final double[][] COURT=new Routes.Line(-24,12,-282).to(-24,-288)
        .arc(0,-288,180).to(24,-274).arc(0,-274,90).to(-150,-250).points();
    static final double[][] TURN=new Routes.Line(-25,0,31).to(-10,51).to(18,51)
        .arc(18,39,-180).to(-17,27).points();

    void update(Car a,Race race){
        Race.Gate g=race.next();
        x=g==null?race.bx:g.x;
        z=g==null?race.bz:g.z;
        label=g==null?"Park inside":g.name;
        int id=race.id,i=race.index;
        if(g==null && race.hold>0){label="Hold still";return;}
        if(id==2){
            if(i==6)trace(a,TURN,"Loop round",0);
            if(g==null){
                if(!race.backed&&!a.reverse&&a.x>-15){x=-17;label="Pass the bay";}
                else label="Back into bay";
            }
            return;
        }
        if(id<3)return;
        if(id==4){trace(a,Routes.LOW,"Low Road",g==null?12:g.y);return;}
        if(id==5 && i>0){
            if(race.inbound==race.outbound && race.outbound!=0){
                x=0;z=-250;label="Reclimb hill";return;
            }
            if(a.z< -263){trace(a,COURT,"Circle tower",0);return;}
            if(race.outbound==1)trace(a,SHORT,"Express",0);
            else trace(a,SAIL,"Sail Bridge",0);
            return;
        }
        if(i<(id==5?1:2)){
            if(id!=5||race.outbound<=1||a.z< -236)
                trace(a,BEACON,"Sail Bridge",g.y);
            return;
        }
        if(a.z< -263 && i==2)trace(a,COURT,"Circle tower",g.y);
        else trace(a,DOWN,"Follow bends",g==null?0:g.y);
    }
    private void trace(Car a,double[][] line,String hint,double y){
        int nearest=0,end=0;
        double best=1e20,target=1e20;
        for(int i=0;i<line.length;i++){
            double[] p=line[i];
            double gap=hypot(p[0]-a.x,p[2]-a.z)+3*abs(a.y-p[1]);
            if(gap<best){best=gap;nearest=i;}
            double distance=hypot(p[0]-x,p[2]-z)+3*abs(y-p[1]);
            if(distance<target){target=distance;end=i;}
        }
        if(hypot(x-a.x,z-a.z)<20 && abs(y-a.y)<2)return;
        if(nearest>end && target<12)return;
        double look=max(12,min(37,abs(a.speed())*1.25));
        if(best>20)look=5;
        int at=nearest;
        while(at<line.length-1 && look>0){
            if(at==end&&target<12)return;
            double[] p=line[at++],q=line[at];
            look-=hypot(q[0]-p[0],q[2]-p[2]);
        }
        if(at==end&&target<12)return;
        x=line[at][0];z=line[at][2];label=hint;
        if(line==Routes.LOW&&z< -135&&x> -90)label="Under Sail";
        if(line==DOWN && z> -158)label=x< -45?"Tunnel":z< -132?"Under Sail":"To garage";
        if(line==BEACON && z< -202)label="Tower west";
    }
}
