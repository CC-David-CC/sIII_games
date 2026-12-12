package com.ksu.phonegames.beat_lanes;

import java.io.Serializable;
import java.util.Arrays;

/** Half-beat notation. A and B are split two-thumb chords. Times in ms. */
final class Chart implements Serializable {
    private static final long serialVersionUID=1;
    static final int TOUR=0, LESSON=1, SLOW=2, SYNC=3;
    static final String[] TITLES={"First steps","Return trip","Twin pulse","Offbeat",
        "Two thumbs","Echoes","Crossfade","Night train"};
    static final String[] TIPS={"One note per second","Follow the direction changes",
        "Short pairs, then a rest","Listen for the gaps","Tap linked notes together",
        "Answer each chord","Alternate thumbs across the gaps","Combine every rhythm"};
    static final int[] PERIOD={1000,840,750,700,750,660,610,560};
    static final String[] SONGS={
        "1-2-3-4-4-3-2-1-",
        "1-2-3-4-3-2-1---4-3-2-1-2-3-4---",
        "12--34--43--21--1-2-34--4-3-21--",
        "1--23-4-4--32-1-1-3--24-2-4--31-",
        "1-3-A---2-4-B---A---B---A-B-A---",
        "A-13B-24A-31B-421-3--24-4-2--31-",
        "13-24-3142-31-24A--B1-3-B--A4-2-",
        "1-2-34--4-3-21--A-13B-24A--B1-3-42-31-24B-42A---"
    };
    final int stage,mode,beat,end,window,offset;
    final int[] times,lanes;
    final byte[] grades;
    final int[] samples=new int[10];
    int missedLanes,early,late,perfect;
    int points,combo,longest,hits,wrong,misses,sampleCount;
    Chart(int stage,int mode,int offset){
        this.stage=stage;this.mode=mode;
        this.offset=mode==SYNC?0:offset;
        beat=mode==LESSON?800:mode==SYNC?1000:mode==SLOW?PERIOD[stage]*3/2:PERIOD[stage];
        window=mode!=TOUR?330:stage<2?300:stage<5?235:205;
        String pattern=mode==LESSON?"1---2---3---4---":mode==SYNC?"2-2-2-2-2-2-2-2-2-2-":SONGS[stage];
        int[] t=new int[pattern.length()*2],l=new int[t.length];
        int count=0;
        for(int i=0;i<pattern.length();i++){
            char c=pattern.charAt(i);
            if(c=='-')continue;
            int time=beat*4+i*beat/2;
            if(c=='A'||c=='B'){
                t[count]=time;l[count++]=c-'A';
                t[count]=time;l[count++]=c-'A'+2;
            }else{
                t[count]=time;l[count++]=c-'1';
            }
        }
        times=Arrays.copyOf(t,count);lanes=Arrays.copyOf(l,count);
        grades=new byte[count];
        end=times[count-1]+1250;
    }
    int accuracy(){return Math.max(0,(points-100*wrong)*100/(times.length*300));}
    boolean passed(){return mode==TOUR && accuracy()>=70;}
    boolean celebration(){
        if(mode==TOUR)return passed();
        return mode!=SYNC && hits==times.length && wrong==0;
    }
    // Tap-to-sound calibration measures the user's timing against this audio
    // device. Shift all visual notes and judgments together, once.
    int chartTime(int playbackMs){return playbackMs-offset;}
    int calibration(){
        if(sampleCount<4)return 0;
        int[] data=Arrays.copyOf(samples,sampleCount);
        Arrays.sort(data);
        return Math.max(-180,Math.min(180,data[sampleCount/2]));
    }
    int tap(int lane,int time){
        int best=-1,distance=Integer.MAX_VALUE;
        for(int i=0;i<times.length;i++){
            if(grades[i]!=0 || (mode!=SYNC && lanes[i]!=lane))continue;
            int dt=Math.abs(times[i]-chartTime(time));
            if(dt<distance){distance=dt;best=i;}
        }
        if(distance>window){
            if(time<times[0]-window+offset)return -2;
            combo=0;wrong++;return -1;
        }
        if(distance<=85)perfect++;
        else if(chartTime(time)<times[best])early++;
        else late++;
        if(mode==SYNC)samples[sampleCount++]=time-times[best];
        int grade=distance<=85?3:distance<=160?2:1;
        grades[best]=(byte)grade;
        points+=grade*100;
        hits++;
        longest=Math.max(longest,++combo);
        return best;
    }
    int advance(int time){
        int lost=-1;
        missedLanes=0;
        for(int i=0;i<times.length;i++){
            // Allow queued touch events to be dispatched after the visual window.
            if(grades[i]==0 && time>times[i]+window+offset+75){
                grades[i]=-1;missedLanes|=1<<lanes[i];misses++;combo=0;lost=i;
            }
        }
        return lost;
    }
}
