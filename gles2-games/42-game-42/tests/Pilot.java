package com.ksu.phonegames.game42;

import java.util.ArrayList;
import static java.lang.Math.*;

/** Test driver. Observes the car, road and traffic. Only outputs Controls. */
final class Pilot {
    static final int SAMPLE=9;
    static final class Path {
        final double[][] line;
        final double[] s;
        final double[] target;
        final double total;
        final double[] p=new double[3],l=new double[3],r=new double[3];
        boolean reverse;
        boolean yield=true;
        final boolean stop;
        double progress,offset;
        Path(double[][] line,double maximum,double corner,double decel,boolean stop){
            this.line=line;this.stop=stop;
            s=new double[line.length];
            for(int i=1;i<s.length;i++){
                double[] a=line[i-1],b=line[i];
                s[i]=s[i-1]+hypot(a[0]-b[0],a[2]-b[2]);
                if(s[i]<=s[i-1]+1e-6)throw new IllegalArgumentException("Repeated waypoint #"+i);
            }
            total=s[s.length-1];
            target=new double[(int)ceil(total)+1];
            for(int i=target.length-1;i>=0;i--){
                at(i,p);at(i-4,l);at(i+4,r);
                double ax=p[0]-l[0],az=p[2]-l[2],bx=r[0]-p[0],bz=r[2]-p[2];
                double k=2*abs(ax*bz-bx*az)/max(1,hypot(ax,az)*hypot(bx,bz)*hypot(ax+bx,az+bz));
                double limit=sqrt(corner/(k+.0003));
                target[i]=min(maximum,limit);
                if(i<target.length-1)target[i]=min(target[i],sqrt(target[i+1]*target[i+1]+2*decel));
            }
        }
        void at(double distance,double[] out){
            int i=0,j=line.length-1;
            while(j-i>1){int m=(i+j)/2;if(distance<s[m])j=m;else i=m;}
            double f=(distance-s[i])/(s[j]-s[i]);
            for(int k=0;k<3;k++)out[k]=line[i][k]+f*(line[j][k]-line[i][k]);
        }
        void observe(Car car){
            double best=Double.MAX_VALUE,value=progress;
            for(int i=1;i<line.length;i++){
                if(s[i-1]>progress+20)break;
                if(s[i]<progress-6)continue;
                double[] a=line[i-1],b=line[i];
                double dx=b[0]-a[0],dz=b[2]-a[2];
                double t=max(0,min(1,((car.x-a[0])*dx+(car.z-a[2])*dz)/(dx*dx+dz*dz)));
                double d=hypot(car.x-a[0]-t*dx,car.z-a[2]-t*dz);
                if(d<best){best=d;value=s[i-1]+t*(s[i]-s[i-1]);}
            }
            offset=best;progress=value;
        }
        Path backwards(){reverse=true;return this;}
        Path pass(){yield=false;return this;}
    }
    final ArrayList<Path> plans=new ArrayList<>();
    final Controls control=new Controls();
    int part,held,tick;
    boolean done;
    double pace=1.09;
    double corner=5.2,stopping=4.75,cruise=29;
    int interval=SAMPLE;
    Pilot(int model){
        if(model==1){corner=5;stopping=5.4;cruise=31;}
        if(model==2){corner=4.5;stopping=4;cruise=26;}
    }
    Path add(double[][] line,double max,boolean stop){
        Path path=new Path(line,max,corner,stopping,stop);
        plans.add(path);
        return path;
    }
    static double clip(double x,double min,double max){return max(min,min(x,max));}
    static double quant(double x,double amount){return round(x*amount)/amount;}
    static double[][] reversed(double[][] line){return Routes.shift(line,0,true);}
    static Routes.Line start(double x,double z){return new Routes.Line(x,0,z);}
    static Routes.Line aroundTower(){
        return start(0,0).follow(Routes.HIGH)
            .arc(-12,-250,-90).arc(-12,-274,90)
            .to(-24,-288).arc(0,-288,180).to(24,-274).arc(0,-274,90);
    }
    static double[][] lane(double[][] line,double offset){
        double[][] points=Routes.shift(line,offset,false);
        for(int i=0;i<line.length;i++){
            if(abs(line[i][0])<5 && line[i][2]>-28){
                double f=max(0,min(1,-line[i][2]/28));
                points[i][0]=line[i][0]+f*(points[i][0]-line[i][0]);
                points[i][2]=line[i][2]+f*(points[i][2]-line[i][2]);
            }
        }
        return points;
    }
    static Pilot event(int id,int model){
        Pilot p=new Pilot(model);
        if(id==1){
            p.add(start(-170,45).to(-72,45).points(),30,true);
        }else if(id==2){
            Routes.Line slalom=start(-175,27);
            for(int x=-173;x<=-25;x+=2){
                double k=(x+150)*PI/25;
                double delta=x<-150?-4*.5*(1+cos(k)):-4*cos(k);
                slalom.point(x,0,27+delta);
            }
            for(int j=1;j<=12;j++)slalom.point(-25+3*j,0,31+10*(1-cos(PI*j/12)));
            slalom.to(18,51).arc(18,39,-180).to(-17,27);
            p.add(slalom.points(),13,true);
            p.add(start(-17,27).to(-7,27).points(),4,true).backwards();
        }else if(id==3){
            p.add(aroundTower().follow(reversed(Routes.LOW)).points(),p.cruise,false);
        }else if(id==4){
            p.add(Routes.LOW,p.cruise,false);
        }else if(id==5){
            p.add(lane(aroundTower().follow(reversed(Routes.EXPRESS)).points(),2.35),p.cruise,true);
        }else if(id==6){
            p.add(lane(aroundTower().follow(reversed(Routes.LOW)).points(),2.35),p.cruise,true);
        }else throw new IllegalArgumentException("Event "+id);
        return p;
    }
    Path plan(){return plans.get(part);}
    /** Match tire travel, not the script clock, when a car must wait for traffic. */
    Controls command(Drive d){
        if(done){control.set(0,0,1,0,d.player.reverse,false);return control;}
        if(tick++%interval!=0)return control;
        Path path=plan();
        Car a=d.player;
        path.observe(a);
        double direction=path.reverse?-1:1;
        double v=a.speed()*direction, remaining=path.total-path.progress;
        if(path.stop && remaining<.45 && abs(v)<.2 || !path.stop && remaining<1.5){
            held++;
            if(!path.stop || held>=4){
                if(part+1==plans.size())done=true;
                else {part++;held=0;}
            }
            if(path.stop)control.set(0,0,1,0,path.reverse,false);
            return control;
        }else held=0;

        double look=max(4.0,2.6+abs(v)*.51);
        path.at(path.progress+look,path.p);
        double dx=path.p[0]-a.x,dz=path.p[2]-a.z;
        double sn=sin(a.yaw),cs=cos(a.yaw);
        double side=dx*cs+dz*sn, fwd=(dx*sn-dz*cs)*direction;
        double curvature=2*side/max(6,fwd*fwd+side*side);
        double lock=a.model==0?.57:a.model==1?.61:.548;
        double steer=atan(a.wheelbase*curvature)*(1+v*v/155)/lock;
        if(fwd<-.5)steer=copySign(1,side);
        double target=path.target[(int)min(path.target.length-1,path.progress+max(1,v*.18))]*pace;
        if(path.stop){
            double stopping=remaining-max(0,v)*.12;
            target=min(target,sqrt(max(0,2*this.stopping*stopping)));
            if(remaining<1.6)target=min(target,remaining*1.9);
        }
        if(path.yield){
            for(int i=1;i<d.count;i++){
                Car b=d.cars[i];
                if(abs(a.y-b.y)>2.2)continue;
                double x=b.x-a.x,z=b.z-a.z;
                double across=x*cs+z*sn,ahead=(x*sn-z*cs)*direction;
                if(ahead<1 || ahead>48)continue;
                double approach=direction*(b.vx*sn-b.vz*cs);
                double gap=ahead-(a.length+b.length)*.5;
                double lateral=b.vx*cs+b.vz*sn;
                double eta=clip(ahead/max(v,3),0,1.8);
                if(abs(across)<2.25 || abs(across+lateral*eta)<2.75&&abs(lateral)>1.5){
                    double limit=sqrt(max(0,10*(gap-1.8)+max(0,approach)*max(0,approach)));
                    target=min(target,gap>2.2?limit:0);
                }
            }
        }
        double error=target-v;
        double gas=clip(.08+.46*error,0,1),brake=clip(-.41*error,0,1);
        if(target<.12){gas=0;brake=1;}
        control.set(quant(steer,50),quant(gas,25),quant(brake,25),0,path.reverse,false);
        return control;
    }
}
