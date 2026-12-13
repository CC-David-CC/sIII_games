package com.ksu.phonegames.pocket_band;
import java.util.*;
import java.io.*;

public class BandTest {
    static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
    static Band saved(Band b)throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        new ObjectOutputStream(out).writeObject(b);
        return (Band)new ObjectInputStream(new ByteArrayInputStream(out.toByteArray())).readObject();
    }
    static List<Integer> play(Band b,int size,int frames){
        ArrayList<Integer> events=new ArrayList<>();
        while(events.size()<size){
            int result=b.advance(frames);
            if(result!=0)events.add(result);
        }
        return events;
    }
    public static void main(String[] args)throws Exception{
        Band duet=new Band();
        duet.press(3);
        duet.pick(0);
        duet.press(1);
        check(duet.count()==2 && duet.note(0,0)==3 && duet.note(0,1)==1,
                "Tapping the current player must not overwrite the first beat");
        duet.pick(1);
        duet.press(4);
        check(duet.note(1,0)==4 && duet.count()==3,"Second player starts on beat one");
        duet.pick(2);
        duet.play();
        check(duet.advance(0)==(Band.bit(0,3)|Band.bit(1,4)),"Silent player waits");
        check(duet.advance(duet.beatMs())==Band.bit(0,1),"Only Bells play on beat two");
        Band b=new Band();
        check(!b.load("")&&!b.load(null),"invalid");
        for(int voice=0;voice<3;voice++){
            b.pick(voice);b.select(0);
            for(int i=0;i<8;i++){
                b.advance(75);check(!b.playing&&b.cursor==i,"wait forever");
                b.press((i+voice)%6);
            }
            check(b.playing&&!b.armed,"loop on wrap");
        }
        String full=b.encode();
        check(!b.load(full.substring(0,25)+"x")&&b.encode().equals(full),"bad tail");
        Band copy=new Band();check(copy.load(full)&&copy.encode().equals(full),"round trip");
        List<Integer> expected=play(b,64,17);
        for(int i=0;i<64;i++)check(expected.get(i)==(Band.bit(0,i%8%6)|Band.bit(1,(i%8+1)%6)|Band.bit(2,(i%8+2)%6)),"harmony");
        for(int tempo=0;tempo<3;tempo++){
            copy.tempo=tempo;copy.stop();copy.play();
            check(play(copy,64,73).equals(expected),"frame schedule");
        }
        b.stop();b.play();b.advance(0);b.record();b.press(5);check(b.note(2,0)==5,"overdub now");
        for(int j=0;j<4;j++)b.advance(70);
        b.press(4);check(b.note(2,1)==4,"overdub next");
        b.undo();b.undo();check(b.encode().equals(full),"undo");
        b.erase();check(b.count()==0&&b.undo()&&b.encode().equals(full),"erase");
        for(int i=0;i<Band.SONGS.length;i++){
            for(int attempt=0;attempt<2;attempt++){
                b.challenge(i);
                if(attempt==1)b.demo();
                StringBuilder heard=new StringBuilder();
                for(int frame=0;frame<300&&b.playing;frame++){
                    if(frame==10)b=saved(b);
                    int mask=b.advance(33);
                    if(mask!=0)heard.append(Integer.numberOfTrailingZeros(mask)%6);
                }
                check(heard.toString().equals(Band.SONGS[i].replace("-","")),"demo");
                check(b.mode==Band.COPY,"turn");
                if(attempt==1){
                    int next=b.wanted();check(b.press((next+1)%6)==-1&&b.wanted()==next,"gentle retry");
                }
                for(char ch:heard.toString().toCharArray())b.press(ch-'0');
                check(b.medal()==2-attempt&&b.encode().equals(full),"solved");
                b.takeHome();
                for(int k=0;k<8;k++)check(b.note(i%3,k)==Math.max(-1,Band.SONGS[i].charAt(k)-48),"import rests");
                check(b.undo()&&b.encode().equals(full),"undo lesson");
            }
        }
        Random r=new Random(49);
        for(int i=0;i<1000;i++){
            b.pick(r.nextInt(3));b.select(r.nextInt(8));
            if(i%7==0)b.rest();else b.press(i%6);
            check(b.history.size()<=32&&b.count()<=24,"bounded");
        }
        System.out.println("3 tracks, 3 tempos, 9 patterns, quantization, save, silence, rehearsal and 1000 edits passed");
    }
}
