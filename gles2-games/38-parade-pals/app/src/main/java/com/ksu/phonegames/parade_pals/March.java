package com.ksu.phonegames.parade_pals;

import java.io.Serializable;

/** The leader demonstrates each phrase once. Only its echo is scored. */
final class March implements Serializable {
    static final long serialVersionUID=1;
    static final class Song {
        final String name;
        final int beat,root;
        final String[] phrases;
        Song(String name,int beat,int root,String... phrases){
            this.name=name;this.beat=beat;this.root=root;this.phrases=phrases;
        }
    }
    static final Song[] SONGS={
        new Song("Duckling Day",920,60,"01","10","00","11"),
        new Song("Apple Picnic",790,65,"02","12","21","20"),
        new Song("Puddle Polka",720,62,"001","210","120","012"),
        new Song("Cloud Carnival",640,67,"0103","2310","3232","1230"),
        new Song("Firefly Fair",565,64,"0123","2101","3032","1231","3210")
    };
    static final int[] SCALE={0,4,7,12};
    final int level,beat,width,count,end,window;
    final boolean practice;
    final int[] symbols,centers,grade;
    int playhead,settled,hits,perfect,misses,wrong;
    boolean waiting,done;
    March(int level,boolean practice){
        this.level=level;this.practice=practice;
        Song s=song();
        beat=practice?s.beat*5/4:s.beat;
        window=beat*43/100;
        width=s.phrases[0].length();
        count=width*s.phrases.length;
        symbols=new int[count];
        centers=new int[count];
        grade=new int[count];
        for(int i=0;i<count;i++){
            symbols[i]=s.phrases[i/width].charAt(i%width)-'0';
            centers[i]=(4+i+width*(1+i/width))*beat;
        }
        end=centers[count-1]+beat+350;
    }
    Song song(){return SONGS[level];}
    int beatIndex(){
        // Bring up each target when its whole scoring window opens. Keep
        // the band's own count-in close to the sound of the instruments.
        int next=(playhead+window)/beat-4;
        if(next>=0 && next<2*count && (next/width)%2==1)return next;
        return Math.min(2*count-1,(playhead+beat/6)/beat-4);
    }
    boolean accepting(int i){
        return i==settled && i<count && (waiting||Math.abs(playhead-centers[i])<=window);
    }
    boolean echo(){return beatIndex()>=0 && (beatIndex()/width)%2==1;}
    int phrase(){return Math.max(0,beatIndex())/(2*width);}
    int index(){return phrase()*width+Math.max(0,beatIndex())%width;}
    int stars(){return hits*10>=9*count?3:hits*4>=3*count?2:hits*2>=count?1:0;}
    void advance(int ms){
        if(waiting||done)return;
        playhead=Math.min(end,Math.max(ms,playhead));
        while(settled<count){
            if(practice){
                if(playhead>=centers[settled]){
                    waiting=true;
                    playhead=centers[settled];
                }
                return;
            }
            if(playhead<=centers[settled]+window+75)return;
            grade[settled++]=-1;
            misses++;
        }
        if(playhead>=end)done=true;
    }
    // One answer per beat. In rehearsal a mistake leaves the prompt active.
    int tap(int pad,int ms){
        if(pad<0||pad>=4||done||settled==count)return 0;
        int late=waiting?0:ms-centers[settled];
        if(late < -window || late>window)return 0;
        if(pad!=symbols[settled]){
            wrong++;
            if(!practice){grade[settled++]=-1;misses++;}
            return -1;
        }
        int value=Math.abs(late)<=beat/5?2:1;
        if(value==2)perfect++;
        hits++;
        grade[settled++]=value;
        waiting=false;
        return value;
    }
}
