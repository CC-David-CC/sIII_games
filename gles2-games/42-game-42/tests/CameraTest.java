package com.ksu.phonegames.game42;

import static java.lang.Math.*;

/** Reconstruct Scene's interpolated eye and near rectangle at S3 aspect.
 * Geometric point tests use the authored dimensions, independently of Chase.cast. */
public final class CameraTest {
    static final World.Solid[] local=new World.Solid[256];
    static final World.Hit road=new World.Hit();
    static int frames,points;
    static double minimum=Double.MAX_VALUE;
    static void verify(World w,Chase a){
        for(int frame=1;frame<=4;frame++){
            double t=frame*.25;
            double x=Pose.mix(a.px,a.x,t),y=Pose.mix(a.py,a.y,t),z=Pose.mix(a.pz,a.z,t);
            double dx=Pose.mix(a.ptx,a.tx,t)-x,dy=Pose.mix(a.pty,a.ty,t)-y,dz=Pose.mix(a.ptz,a.tz,t)-z;
            double flat=hypot(dx,dz),len=hypot(flat,dy);
            assert flat>8 && len<18;
            double rx=-dz/flat,rz=dx/flat,ux=-dx*dy/(flat*len),uy=flat/len,uz=-dz*dy/(flat*len);
            int n=w.query(x,z,1,local);
            frames++;
            for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
                double near=.18,v=near*tan(toRadians(39)),u=v*16/9;
                double px=x+near*dx/len+i*u*rx+j*v*ux;
                double py=y+near*dy/len+j*v*uy;
                double pz=z+near*dz/len+i*u*rz+j*v*uz;
                assert !w.sample(px,pz,py+.1,road)||py>road.y;
                for(int k=0;k<n;k++){
                    World.Solid b=local[k];
                    double c=cos(b.yaw),s=sin(b.yaw);
                    double r=abs((px-b.x)*c+(pz-b.z)*s)-.5*b.width;
                    double f=abs((px-b.x)*s-(pz-b.z)*c)-.5*b.length;
                    double h=max(py-b.top,b.bottom-py);
                    double margin=max(max(r,f),h);
                    assert margin>0:"near plane in "+b.name+" at "+px+","+py+","+pz+" fraction="+t;
                    minimum=min(minimum,margin);
                }
                points++;
            }
        }
    }
    static World floor(){
        World w=new World(true);
        w.flat("floor",0,0,-100,-100,100,100,0);return w;
    }
    static void backing(int model){
        World w=floor();
        w.box("rear",World.WALL,0,11,0,30,.3,0,10);
        Car a=new Car(model);Chase camera=new Chase();
        camera.reset(w,a);
        double before=camera.arm;
        for(int i=0;i<125;i++){
            a.z+=.06;
            camera.update(w,a,false,false);
            verify(w,camera);
            assert camera.arm<=before+.0001;
            before=camera.arm;
        }
        assert camera.arm<3.2;
        a.reverse=true;
        for(int i=0;i<90;i++){
            a.vz=i%2==0?-.9:-.5; // Gear engaged, briefly rolling downhill.
            double prev=camera.back;
            camera.update(w,a,false,false);
            assert camera.back>=prev && camera.back-prev<.55:"reverse view oscillation";
            verify(w,camera);
        }
        assert camera.back==PI && camera.z<a.z-6;
        a.reverse=false;
        for(int i=0;i<90;i++){camera.update(w,a,false,false);verify(w,camera);}
        assert camera.back==0 && camera.z>a.z;
    }
    static void alley(int model){
        World w=floor();
        for(int s:new int[]{-1,1})w.box("alley",World.WALL,s*1.7,0,0,.25,30,0,9);
        w.box("low beam",World.DECK,0,0,0,5,1,2.45,5);
        Car a=new Car(model);a.z=10;a.vz=-10;
        Chase camera=new Chase();camera.reset(w,a);
        boolean beam=false,wall=false;
        for(int i=0;i<320;i++){
            double prev=camera.arm;
            a.z-=.125;
            camera.update(w,a,i>=125&&i<=190,false);
            verify(w,camera);
            if(camera.blocked>=0){
                if(camera.blocked==2)beam=true;else wall=true;
            }
            assert camera.arm<=prev+.086*(camera.desired-prev)+.01;
        }
        assert wall&&beam && camera.arm>camera.desired-.02;
    }
    static void posts(){
        // A thin angled pillar may be clear at both simulation ticks and
        // still intersect the interpolated near rectangle during look-back.
        for(int i=0;i<96;i++){
            double angle=(i+.5)*PI/96;
            World w=floor();
            w.box("angled post",World.PILLAR,-7.1*sin(angle),7.1*cos(angle),PI/4,.3,.3,0,8);
            Car a=new Car(2);Chase camera=new Chase();camera.reset(w,a);
            for(int j=0;j<20;j++){
                camera.update(w,a,true,false);
                verify(w,camera);
            }
        }
    }
    static void spin(int model){
        World w=floor();
        w.box("post",World.PILLAR,-3,6,PI/6,.48,.48,0,6);
        Car a=new Car(model);Chase camera=new Chase();camera.reset(w,a);
        for(int i=0;i<220;i++){
            a.yawRate=i<90?4:0;
            a.yaw=Chase.wrap(a.yaw+a.yawRate/60);
            a.reverse=i>=90;
            camera.update(w,a,false,false);verify(w,camera);
        }
        assert abs(Chase.wrap(camera.heading-a.yaw))<.001 && camera.back==PI;
    }
    static void city(int model){
        Drive d=new Drive();
        for(int route=0;route<=1;route++){
            if(route==0)d.start(model,0,0,-40,0);
            else d.start(model,10,0,-150,-PI/2);
            Controls c=new Controls();c.gas=.8;
            int t=0;
            while((route==0?d.player.z> -245:d.player.x> -97)&&t++<1200){
                d.advance(c);verify(d.world,d.cam);
                assert d.player.contacts==0;
            }
            assert t<1200;
        }
    }
    public static void main(String[] args){
        posts();
        for(int model=0;model<3;model++){
            backing(model);alley(model);spin(model);city(model);
        }
        System.out.println("camera,frames="+frames+",near_samples="+points+",min_solid_margin_m="+minimum);
    }
}
