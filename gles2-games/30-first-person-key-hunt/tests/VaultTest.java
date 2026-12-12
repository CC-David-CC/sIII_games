package com.ksu.phonegames.fp_key_hunt;
import java.util.*;
import java.io.*;

public class VaultTest {
    static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    static String path(Vault g,int goal){
        int[] dist=g.room().distance(goal);
        StringBuilder route=new StringBuilder();
        while(!g.won && dist[g.tile()]>(goal==g.room().door?1:0)){
            int t=g.tile();
            check(dist[t]<999,"unreachable "+g.stage+" to "+goal);
            int i=0;
            while(dist[t+Vault.DIR[i]]>=dist[t])i++;
            int button=(4+i-g.heading())%4;
            route.append("URDL".charAt(button));
            g.stride(button);
            for(int n=0;n<42;n++){
                g.tick(0,0);
                check(!g.blocked(g.x,g.z),"penetration");
            }
            check(g.tile()==t+Vault.DIR[i],"stuck");
        }
        return route.toString();
    }
    // Exercise the actual analog walk/look inputs between waypoint centers.
    // Update intent only every 150 ms, adding stick error and yaw drift.
    static void analog(Vault g,int goal,Random rng){
        int[] dist=g.room().distance(goal);
        for(int leg=0;leg<80&&!g.won;leg++){
            int t=g.tile();
            int next=t;
            if(dist[t]>(goal==g.room().door?1:0))
                for(int d:Vault.DIR)if(dist[t+d]<dist[t]){next=t+d;break;}
            double tx=next%12+.5,tz=next/12+.5;
            g.beginStick();
            for(int k=0;k<16&&!g.won;k++){
                double x=tx-g.x,z=tz-g.z;
                if(Math.hypot(x,z)<.09)break;
                double yawDelta=Math.IEEEremainder(Math.atan2(x,-z)-g.angle,2*Math.PI);
                double turn=Math.min(.45,Math.max(-.45,yawDelta))+.08*(rng.nextDouble()-.5);
                double a=g.assisted?g.stickAngle:g.angle+.5*turn;
                double right=(x*Math.cos(a)+z*Math.sin(a))*1.8+.20*(rng.nextDouble()-.5);
                double forward=(x*Math.sin(a)-z*Math.cos(a))*1.8+.20*(rng.nextDouble()-.5);
                for(int j=0;j<18;j++){
                    if(!g.assisted)g.look(turn/18);
                    g.tick(right,forward);
                    check(!g.blocked(g.x,g.z),"analog wall");
                }
            }
            if(next==goal||g.won)return;
        }
    }
    public static void main(String[] args)throws Exception{
        Random random=new Random(30);
        Vault aim=new Vault(0,false);
        aim.beginStick();
        double old=aim.angle;
        for(int i=0;i<360;i++){
            aim.tick(1,0);
            check(aim.angle>=old && aim.angle-old<=7*Vault.DT+1e-8,"smooth yaw");
            old=aim.angle;
        }
        check(aim.heading()==1 && aim.x>9 && Math.abs(aim.z-10.5)<.001,"right stays east");
        aim.beginStick();
        for(int i=0;i<180;i++)aim.tick(-1,0);
        check(aim.heading()==0&&aim.z<9,"new gesture faces north");
        aim.look(Math.PI*.5);
        check(aim.heading()==1,"look at rest");
        aim=new Vault(0,false);
        aim.assisted=false;
        aim.beginStick();
        for(int i=0;i<60;i++)aim.tick(1,0);
        check(aim.heading()==0&&aim.x>8,"free strafe");
        for(int i=0;i<6;i++){
            Vault.Room r=Vault.ROOMS[i];
            Vault g=new Vault(i,false);
            String lock=path(g,r.door);
            System.out.println(r.name+" door "+lock+" "+g.locked);
            if(!g.key){
                check(g.locked&&!g.won,"locked exit");
                for(int n=0;n<120;n++)g.tick(Integer.compare(r.door%12,g.tile()%12),Integer.compare(g.tile()/12,r.door/12));
                check(!g.won&&!g.blocked(g.x,g.z),"door collision");
            }
            g=new Vault(i,false);
            String detour=path(g,r.gem);
            String key=path(g,r.key);
            check(g.gem&&g.key,"detour");
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            new ObjectOutputStream(out).writeObject(g);
            g=(Vault)new ObjectInputStream(new ByteArrayInputStream(out.toByteArray())).readObject();
            String exit=path(g,r.door);
            System.out.println("Crystal "+detour+" key "+key+" exit "+exit);
            check(g.gem&&g.key&&g.won,"exit");
            for(int repetition=0;repetition<100;repetition++){
                Vault analog=new Vault(i,false);
                analog.assisted=repetition%2==0;
                analog(analog,r.gem,random);
                analog(analog,r.key,random);
                analog(analog,r.door,random);
                check(analog.won && analog.gem,"analog route "+i+" at "+analog.tile()+" key="+analog.key+" won="+analog.won+" gem="+analog.gem+" x="+analog.x+" z="+analog.z);
            }
            g=new Vault(i,true);
            g.turn(1);
            for(int k=0;k<100;k++)g.tick(0,0);
            check(g.heading()==1,"turn");
            for(int n=0;n<100&&!g.won;n++){
                int step=g.hint();
                check(step>=0,"guide");
                g.stride(step);
                for(int k=0;k<50;k++)g.tick(0,0);
            }
            check(g.won,"guided route");
            g=new Vault(i,false);
            for(int k=0;k<1000;k++){
                g.look(random.nextDouble()*2-1);
                for(int j=0;j<60;j++){
                    g.tick(.5,1);
                    check(!g.blocked(g.x,g.z),"wall");
                }
                if(g.won)g=new Vault(i,false);
            }
        }
        System.out.println("300 auto + 300 free look noisy analog routes, key, guide, crystals, locked doors, restore and 360,000 walk/turn ticks passed");
    }
}
