package com.ksu.phonegames.pocket_band;

import java.io.Serializable;
import java.util.ArrayDeque;
import java.util.Arrays;

/** Three parallel eight-beat tracks. Silence is independent on every track.
 * Playback events are a bit per voice and note, never indices into Android resources. */
final class Band implements Serializable {
    private static final long serialVersionUID=1L;
    static final int STUDIO=0,SHOW=1,COPY=2,BOW=3;
    static final int[] TEMPO={570,410,290};
    static final String[] SONGS={"0-0-2---","1-3-1-3-","023-32--","0-235-3-","44-224-0","5-310132","121-343-","00422451","53025310"};
    static final String[] NAMES={"Hello","Tiptoe","Seashell","Sail away","Bubble pop","Waves","Sand dance","High tide","Treasure"};
    static final int TRACKS=3,BEATS=8,NOTES=6;
    final byte[] tracks=new byte[TRACKS*BEATS];
    final ArrayDeque<byte[]> history=new ArrayDeque<>();
    int mode,lesson,voice,tempo=1,cursor,shown=-1,step,mistakes,plays;
    boolean playing,armed=true;
    double wait;
    Band(){Arrays.fill(tracks,(byte)-1);}
    int instrument(){return mode==STUDIO?voice:lesson%TRACKS;}
    static int bit(int voice,int note){return 1<<(voice*NOTES+note);}
    int note(int lane,int beat){return tracks[lane*BEATS+beat];}
    int score(int beat){return mode==STUDIO?note(voice,beat):Math.max(-1,SONGS[lesson].charAt(beat)-'0');}
    int beatMs(){return TEMPO[tempo];}
    int wanted(){return mode==COPY?score(cursor):-1;}
    int count(){
        int n=0;
        for(byte x:tracks)if(x>=0)n++;
        return n;
    }
    boolean hasPart(int track){
        for(int beat=0;beat<BEATS;beat++)if(note(track,beat)>=0)return true;
        return false;
    }
    String encode(){
        StringBuilder s=new StringBuilder("B1");
        for(byte x:tracks)s.append((char)('a'+1+x));
        return s.toString();
    }
    boolean load(String payload){
        if(payload==null||payload.length()!=tracks.length+2||!payload.startsWith("B1"))return false;
        byte[] data=new byte[tracks.length];
        for(int i=0;i<data.length;i++){
            int v=payload.charAt(2+i)-'b';
            if(v< -1||v>=NOTES)return false;
            data[i]=(byte)v;
        }
        System.arraycopy(data,0,tracks,0,tracks.length);
        history.clear();studio();armed=count()==0;
        return true;
    }
    private void remember(){
        if(history.size()==32)history.removeFirst();
        history.addLast(tracks.clone());
    }
    boolean undo(){
        if(mode!=STUDIO||history.isEmpty())return false;
        byte[] old=history.removeLast();
        for(int i=0;i<tracks.length;i++)if(tracks[i]!=old[i]){
            voice=i/BEATS;cursor=i%BEATS;break;
        }
        System.arraycopy(old,0,tracks,0,tracks.length);
        stop();return true;
    }
    void erase(){
        if(mode!=STUDIO)return;
        stop();
        if(count()>0)remember();
        Arrays.fill(tracks,(byte)-1);
        cursor=0;armed=true;
    }
    void studio(){
        stop();mode=STUDIO;cursor=0;armed=count()==0;
    }
    void pick(int track){
        if(mode!=STUDIO||track<0||track>=TRACKS||track==voice)return;
        voice=track;
        if(!playing)cursor=0;
    }
    void select(int beat){
        if(mode!=STUDIO||beat<0||beat>=BEATS)return;
        stop();armed=true;cursor=beat;
    }
    void record(){if(mode==STUDIO)armed=!armed;}
    void tempo(){
        double fraction=wait/beatMs();
        tempo=(tempo+1)%TEMPO.length;
        wait=fraction*beatMs();
    }
    void stop(){playing=false;shown=-1;step=0;wait=0;}
    void play(){
        if(mode!=STUDIO)return;
        if(playing){stop();return;}
        if(count()==0)return;
        armed=false;playing=true;shown=-1;step=0;wait=0;
    }
    void challenge(int n){
        if(n<0||n>=SONGS.length)return;
        lesson=n;mistakes=plays=0;demo();
    }
    void demo(){
        mode=SHOW;playing=true;armed=false;cursor=step=0;shown=-1;wait=320;plays++;
    }
    void takeHome(){
        if(mode!=BOW)return;
        remember();voice=instrument();
        for(int i=0;i<BEATS;i++)tracks[voice*BEATS+i]=(byte)Math.max(-1,score(i));
        studio();
    }
    /** Update by active milliseconds. The renderer submits at most 80 ms. */
    int advance(double ms){
        if(!playing||ms<0||!Double.isFinite(ms))return 0;
        wait-=ms;
        if(wait>1e-7)return 0;
        if(mode==SHOW&&step==BEATS){
            stop();mode=COPY;cursor=0;skip();return 0;
        }
        shown=step++;
        wait+=beatMs();
        if(mode==SHOW)return score(shown)<0?0:bit(instrument(),score(shown));
        if(step==BEATS)step=0;
        int sound=0;
        for(int v=0;v<TRACKS;v++){
            int n=note(v,shown);
            if(n>=0)sound|=bit(v,n);
        }
        return sound;
    }
    private void skip(){while(cursor<BEATS&&score(cursor)<0)cursor++;}
    private void write(int n){
        // In a running loop snap to the nearest beat. A stopped recorder
        // never advances on a clock. Each touch places one note or rest.
        int beat=playing?(shown>=0&&wait*2>=beatMs()?shown:step):cursor;
        int i=voice*BEATS+beat;
        if(tracks[i]!=n){remember();tracks[i]=(byte)n;}
        cursor=(beat+1)%BEATS;
        if(!playing&&cursor==0){armed=false;play();}
    }
    void rest(){if(mode==STUDIO&&(armed||!playing))write(-1);}
    int press(int n){
        if(n<0||n>=NOTES||mode==SHOW||mode==BOW)return 0;
        if(mode==STUDIO){
            if(armed)write(n);
            return 1;
        }
        if(n!=wanted()){mistakes++;return -1;}
        cursor++;skip();
        if(cursor==BEATS){mode=BOW;return 2;}
        return 1;
    }
    int medal(){return mode!=BOW?0:(mistakes==0&&plays==1?2:1);}
}
