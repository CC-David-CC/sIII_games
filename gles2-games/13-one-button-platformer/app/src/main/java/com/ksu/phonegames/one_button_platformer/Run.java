package com.ksu.phonegames.one_button_platformer;

import java.io.Serializable;

/** World units are logical pixels. One tick advances one pixel at 120 Hz.
 * A free jump has a 96 px apex at tick 60 and returns to its height on tick 120.
 * The player's boots span 14 px. World Y increases down the screen. */
final class Run implements Serializable {
    private static final long serialVersionUID = 1;
    static final int JUMP=0, DROP=1, FLOWER=2, GOAL=3;
    static final int RUNNING=0, SAFE=1, SHORT=2, MISSED=3;
    static final int HOP=1, BOUNCE=2, LAND=4, SUN=8;
    static final int HALF=7, HEIGHT=26, GRACE=12, BUFFER=15, CUE=38;
    static final int GUIDE=17;
    static final double G=96.0/1800, JUMP_SPEED=-3.2;

    static double jumpHeight(int tick){
        return JUMP_SPEED*tick+G*.5*tick*tick;
    }

    static final class Island {
        final int left,right,top,kind;
        Island(int x,int width,int y,int k){
            left=x;right=x+width;top=y;kind=k;
        }
        int sunX(){return right+(kind==FLOWER?65:43);}
        int sunY(){return top-(kind==FLOWER?181:128);}
    }
    static final class Course {
        final String name,lesson;
        final Island[] islands;
        final int finish,available;
        // Each group describes a ledge top, width, exit type and gap.
        Course(String name,String lesson,int... spec){
            this.name=name;this.lesson=lesson;
            islands=new Island[spec.length/4];
            int x=0,count=0;
            for(int i=0;i<islands.length;i++){
                Island p=new Island(x,spec[4*i+1],spec[4*i],spec[4*i+2]);
                islands[i]=p;
                if(p.kind==JUMP || p.kind==FLOWER)count++;
                x=p.right+spec[4*i+3];
            }
            available=count;
            finish=islands[islands.length-1].right-48;
        }
    }
    static final Course[] COURSES={
        new Course("Copper Pass","Tap once in the striped zone.",
            394,330,JUMP,54, 394,276,GOAL,0),
        new Course("Cloud Steps","Jump up three sunny terraces.",
            428,278,JUMP,55, 390,205,JUMP,58, 350,196,JUMP,60, 316,210,GOAL,0),
        new Course("Larch Ridge","A long drop needs a little patience.",
            410,260,JUMP,54, 352,188,JUMP,81, 418,196,JUMP,57,
            368,170,JUMP,80, 426,194,GOAL,0),
        new Course("Blue Hollow","Walk off blue edges. Jump at stripes.",
            328,258,DROP,35, 385,178,JUMP,64, 355,170,DROP,38, 420,170,JUMP,60,
            382,168,JUMP,62, 344,182,GOAL,0),
        new Course("Bloom Bay","Pink flowers launch you automatically.",
            416,272,FLOWER,114, 366,190,JUMP,58, 328,195,DROP,36,
            410,162,FLOWER,119, 382,185,JUMP,68, 389,200,GOAL,0),
        new Course("Lantern Peak","Mix jumps, walk-offs and flowers.",
            435,260,JUMP,59, 390,165,FLOWER,112, 338,175,DROP,39,
            414,157,JUMP,58, 360,165,JUMP,84, 425,172,FLOWER,116,
            368,172,JUMP,61, 328,200,GOAL,0)
    };

    final int level;
    final boolean practice;
    int x,platform,grace,buffer,events,suns,mask,jumps,bounces,state;
    int lastSafe,checkpointMask,checkpointCount;
    double feet,vy;
    boolean grounded=true,leapt;

    Run(int level,boolean practice){
        this.level=level;
        this.practice=practice;
        feet=current().top;
    }
    Course course(){return COURSES[level];}
    Island current(){return course().islands[platform];}
    int remaining(){return current().right-x;}
    boolean ready(){return grounded || grace>0;}
    boolean cue(){return ready() && current().kind==JUMP && remaining()<=CUE;}

    void retry(){
        platform=practice?lastSafe:0;
        if(!practice){lastSafe=checkpointMask=checkpointCount=0;}
        x=current().left;
        feet=current().top;
        vy=0;
        grounded=true;
        leapt=false;
        grace=buffer=events=jumps=bounces=state=0;
        mask=checkpointMask;
        suns=checkpointCount;
    }
    void tap(){
        if(state!=RUNNING)return;
        if(ready())launch(false);
        else buffer=BUFFER;
    }
    private void launch(boolean spring){
        leapt=true;
        vy=spring?-4.08:JUMP_SPEED;
        grounded=false;
        grace=buffer=0;
        if(spring){bounces++;events|=BOUNCE;}
        else{jumps++;events|=HOP;}
    }
    private void land(int i){
        platform=i;
        grounded=true;
        leapt=false;
        feet=current().top;
        vy=0;
        grace=0;
        events|=LAND;
        if(i>lastSafe){
            lastSafe=i;
            checkpointMask=mask;
            checkpointCount=suns;
        }
        if(buffer>0)launch(false);
    }
    private void collect(Island p){
        if(p.kind!=JUMP && p.kind!=FLOWER || (mask&(1<<platform))!=0)return;
        int dx=Math.max(0,Math.abs(x-p.sunX())-HALF);
        double dy=Math.max(0,Math.max(feet-HEIGHT-p.sunY(),p.sunY()-feet));
        if(dx*dx+dy*dy<=100){
            mask|=1<<platform;
            suns++;
            events|=SUN;
        }
    }
    void step(){
        if(state!=RUNNING)return;
        Island p=current();
        x++;
        if(grounded && p.kind==FLOWER && x>=p.right-12)launch(true);
        if(grounded && x-HALF>p.right){
            grounded=false;
            grace=GRACE;
        }else if(grace>0)grace--;
        if(!grounded){
            double old=feet;
            feet+=vy+G*.5;
            vy+=G;
            collect(p);
            if(vy>=0 && old<=p.top && feet>=p.top-1e-7 && x-HALF<=p.right)land(platform);
            if(!grounded && platform+1<course().islands.length){
                Island next=course().islands[platform+1];
                // The leading foot can meet a side before the center reaches it.
                if(x+HALF>=next.left && feet>=next.top-1e-7){
                    if(vy>=0 && old<=next.top+1e-7){
                        land(platform+1);
                    }else{
                        x=next.left-HALF;
                        state=leapt?SHORT:MISSED;
                        return;
                    }
                }
            }
            if(buffer>0)buffer--;
        }
        if(feet>492){
            state=MISSED;
        }else if(grounded && current().kind==GOAL && x>=course().finish){
            state=SAFE;
        }
    }
}
