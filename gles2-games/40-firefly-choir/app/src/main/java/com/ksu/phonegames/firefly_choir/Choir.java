package com.ksu.phonegames.firefly_choir;

/** A duet is a recording handed to a second player. No time limits. */
final class Choir implements java.io.Serializable {
    private static final long serialVersionUID=5719351098731156443L;
    static final int FREE=0,ECHO=1,PATTERN=2,DUET=3;
    static final String[] ECHOES={"0","2","01","33","120","302","0123","2032","10023","32102","023210","231013","3022013","20231031","103221032"};
    static final String[] LOOPS={"01","32","12","001","232","110","012","303","210","0221","3012","3132","02113","23301","32100"};
    private static final String[] PATTERNS=new String[LOOPS.length];
    static {for(int i=0;i<LOOPS.length;i++)PATTERNS[i]=LOOPS[i]+LOOPS[i];}
    static boolean validTune(String s){
        if(s==null || s.length()>12)return false;
        for(int j=0;j<s.length();j++)if(s.charAt(j)<'0'||s.charAt(j)>'3')return false;
        return true;
    }
    String song="";
    int mode,level,index,misses;
    boolean listening,slow,done,replayed;
    int cursor;
    double wait;
    String challenge(){
        switch(mode){
            case ECHO:return ECHOES[level];
            case PATTERN:return PATTERNS[level];
            default:return song;
        }
    }
    void open(int m,int l){
        mode=m;level=l;index=misses=0;done=replayed=listening=false;
        if(m==PATTERN)index=challenge().length()-1;
        if(m!=FREE)listen(false);
    }
    void listen(boolean hint){
        if(challenge().isEmpty())return;
        cursor=0;wait=.45;listening=true;
        if(hint && mode!=FREE && !done)replayed=true;
    }
    /** Emit a single note for simultaneous light and sound. */
    int tick(double dt){
        if(!listening)return -1;
        wait-=dt;
        if(wait>0)return -1;
        String s=challenge();
        int limit=s.length()-(mode==PATTERN && !done?1:0);
        if(cursor==limit){listening=false;return -1;}
        wait+=slow?.99:.64;
        return s.charAt(cursor++)-'0';
    }
    int press(int note){
        if(listening || done || note<0 || note>3)return 0;
        if(mode==FREE){
            if(song.length()==12)song=song.substring(1);
            song+=note;
            return 1;
        }
        String s=challenge();
        if(note!=s.charAt(index)-'0'){misses++;return -1;}
        index++;
        done=index==s.length();
        return done?2:1;
    }
    int rating(){return !done?0:misses==0 && !replayed?2:1;}
}
