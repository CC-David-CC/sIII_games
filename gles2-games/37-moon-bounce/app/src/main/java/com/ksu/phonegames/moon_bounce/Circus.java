package com.ksu.phonegames.moon_bounce;

import java.io.Serializable;

/** All contact positions are measured at a mouse's feet. */
final class Circus implements Serializable{
    private static final long serialVersionUID=1;
    static final int READY=0,FLY=1,BOW=2,RETRY=3;
    static final int PLANK=441,ARM=58,RISE=17,FEET=PLANK-RISE;
    static final double STEP=1./120,SWING=.20;
    static final String[] NAMES={"First flight","Cookie waltz","Pinwheel","Ribbon run","Starlight swing","Grand finale"};
    static final String[] ROUTES={"22132","132031","0232412","40214302","312041304","0413230142"};
    static final int[] TEMPO={1880,1740,1630,1550,1460,1400};
    final int level;
    final boolean gentle;
    int state,index,hearts=3,side=-1,stars,sweets,bestChain,chain,misses;
    double center=180,dest=180,clock,phase,origin=122,glow;
    boolean rescue;
    private transient int steeringSide;
    Circus(int level,boolean gentle){this.level=level;this.gentle=gentle;}
    int count(){return ROUTES[level].length();}
    int totalStars(){return (count()+1)/2;}
    boolean star(){return index%2==0;}
    int target(){
        return 92+44*(ROUTES[level].charAt(Math.min(index,count()-1))-'0')+side*ARM;
    }
    double seat(){return center+side*ARM;}
    double gap(){return Math.abs(target()-seat());}
    double reach(){return gentle?44:32;}
    boolean aligned(){return gap()<=reach();}
    double sweetReach(){return gentle?reach():20;}
    boolean perfect(){return gap()<=sweetReach();}
    double span(){
        if(rescue)return gentle?1.95:1.35;
        if(gentle)return 2.22;
        int swing=(level>=3 && index%3==2)?-170:level>=4 && index%3==1?120:0;
        return (TEMPO[level]+swing)/1000.;
    }
    double height(){
        if(rescue)return 143;
        if(level==0)return 213;
        if(level==1)return star()?242:170;
        if(level==2)return 231;
        return index%3==2?158:index%3==1?260:211;
    }
    double bend(){
        if(level<2 || rescue)return 0;
        if(level==3)return index%3==1?-side*38:0;
        return -side*(level>=4?68:39);
    }
    double u(){return Math.max(0,Math.min(1,(phase-SWING)/span()));}
    double tilt(){return rescue || state==READY?side:side*(2*Math.min(1,phase/SWING)-1);}
    double x(double u){return origin+(target()-origin)*u+4*bend()*u*(1-u);}
    double y(double u){return FEET-4*height()*u*(1-u);}
    double feet(){return phase<SWING && !rescue?PLANK-tilt()*side*RISE:y(u());}
    double airX(){return phase<SWING && !rescue?seat():x(u());}
    void begin(){
        if(state!=READY)return;
        state=FLY;
        phase=SWING; // First mouse is already on the high seat.
    }
    void steer(double fingerX){
        begin();
        if(state!=FLY)return;
        steeringSide=side;
        dest=Math.max(85,Math.min(275,fingerX-side*ARM));
    }
    void release(double fingerX){
        // Android may deliver the final motion only in ACTION_UP. If a catch
        // swapped seats under a stationary finger, keep the new pivot still.
        if(steeringSide==side)steer(fingerX);
        steeringSide=0;
    }
    void cancel(){
        steeringSide=0;
        dest=center;
    }
    void advance(double dt){
        if(state!=FLY)return;
        clock+=dt;
        while(state==FLY && clock>=STEP){clock-=STEP;step();}
    }
    private void step(){
        double limit=STEP*(gentle?260:320);
        center+=Math.max(-limit,Math.min(limit,dest-center));
        glow=Math.max(0,glow-STEP);
        if(phase<SWING && !rescue)origin=seat();
        phase+=STEP;
        if(phase<SWING+span())return;
        if(!aligned()){
            misses++;chain=0;
            if(!gentle && --hearts==0){state=RETRY;return;}
            // A springy safety cloud relaunches the same mouse.
            rescue=true;origin=target();phase=SWING;
            return;
        }
        if(star())stars++;
        else if(perfect())sweets++;
        chain++;
        bestChain=Math.max(bestChain,chain);
        glow=.44;
        index++;
        if(index==count()){state=BOW;return;}
        side=-side;phase=0;origin=seat();rescue=false;
    }
}
