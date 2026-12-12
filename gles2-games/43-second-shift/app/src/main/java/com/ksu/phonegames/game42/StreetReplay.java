package com.ksu.phonegames.game42;

import static com.ksu.phonegames.game42.Observation.*;

/** Bounded samples from the actual run. Text and observations are frozen when sampled.
 * Allocate a page at a time, so host rollouts need not allocate the whole viewer. */
final class StreetReplay {
    static final int LIMIT=600;
    private static final class Sample {
        int tick,stage,version;
        final float[] pose=new float[88*4],request=new float[88*3];
        final byte[] lamps=new byte[24];
        final int[] observed=new int[88];
        final byte[] vehicle=new byte[88],chosen=new byte[88],proposal=new byte[88],second=new byte[88];
        final String[] goal=new String[88],memory=new String[88],reason=new String[88];
    }
    private final Sample[] samples=new Sample[LIMIT];
    private int first;
    int size;
    private Sample sample(int f){if(f<0||f>=size)throw new IllegalArgumentException("Frame");return samples[(first+f)%LIMIT];}
    int tick(int f){return sample(f).tick;}
    float x(int f,int i){return sample(f).pose[i*4];}
    float y(int f,int i){return sample(f).pose[i*4+1];}
    float z(int f,int i){return sample(f).pose[i*4+2];}
    float yaw(int f,int i){return sample(f).pose[i*4+3];}
    int car(int f,int i){return sample(f).vehicle[i];}
    boolean responding(int f,int v){return (sample(f).lamps[v]&4)!=0;}
    void place(int f,int v,Car a){
        Sample s=sample(f);
        int i=64+v,j=i*4;
        a.place(s.pose[j],s.pose[j+1],s.pose[j+2],s.pose[j+3]);
        a.reverse=(s.lamps[v]&1)!=0;
        a.hand=(s.lamps[v]&2)!=0?1:0;
        a.brake=s.request[3*i+2];
        a.gas=s.request[3*i+1];
        a.steering=s.request[3*i];
    }
    void record(City c){
        int slot=(first+size)%LIMIT;
        if(size<LIMIT)size++;else first=(first+1)%LIMIT;
        Sample s=samples[slot];if(s==null)s=samples[slot]=new Sample();
        s.tick=c.tick;s.stage=c.stage;s.version=c.policies.generation();
        for(int i=0;i<88;i++){
            Person p=i<64?c.people[i]:null;
            int v=p==null?i-64:p.car;
            Car a=v<0?null:c.cars[v];
            s.pose[i*4]=(float)(p==null?a.x:p.x);s.pose[i*4+1]=(float)(p==null?a.y:p.y);
            s.pose[i*4+2]=(float)(p==null?a.z:p.z);s.pose[i*4+3]=(float)(p==null?a.yaw:p.yaw);
            s.vehicle[i]=(byte)v;s.observed[i]=c.policies.lastTick(i);
            if(p==null){
                s.chosen[i]=(byte)c.driver[v];
                s.lamps[v]=(byte)((a.reverse?1:0)|(a.hand>.2?2:0)|(c.responding(v)?4:0));
                s.request[3*i]=(float)a.steering;s.request[3*i+1]=(float)a.gas;s.request[3*i+2]=(float)a.brake;
            }else{
                s.goal[i]=p.goal;s.memory[i]=p.memory();s.reason[i]=p.reason;s.chosen[i]=(byte)(i==c.player?-1:p.action);
                float[] scores=c.policies.scores(i);int hi=0,lo=1;
                if(scores[1]>scores[0]){hi=1;lo=0;}
                for(int j=2;j<scores.length;j++)if(scores[j]>scores[hi]){lo=hi;hi=j;}else if(scores[j]>scores[lo])lo=j;
                s.proposal[i]=(byte)hi;s.second[i]=(byte)lo;s.request[i*3]=scores[hi];s.request[i*3+1]=scores[lo];
            }
        }
    }
    private static float shortValue(float f){return Math.round(f*100)/100f;}
    String detail(int f,int i){
        Sample s=sample(f);
        String tag="v"+s.version+" • observed "+s.observed[i]+" • case "+s.stage;
        if(i>=64){
            int d=s.chosen[i];
            return (d<0?"Parked":"Driver "+d+" / "+(s.chosen[d]<0?"Human":action(s.chosen[d])))+
                "\nTurn "+shortValue(s.request[i*3])+" Gas "+shortValue(s.request[i*3+1])+" Brake "+shortValue(s.request[i*3+2])+"\n"+
                ((s.lamps[i-64]&1)!=0?"Reverse":"Drive")+(responding(f,i-64)?" • Lights":"")+" • "+tag;
        }
        String decision=s.chosen[i]<0?"Human":action(s.chosen[i])+" / "+action(s.proposal[i])+" "+shortValue(s.request[i*3])+
            " > "+action(s.second[i])+" "+shortValue(s.request[i*3+1]);
        return s.goal[i]+" • "+decision+"\n"+s.memory[i]+"\n"+tag+(s.reason[i].isEmpty()?"":" • "+s.reason[i]);
    }
}
