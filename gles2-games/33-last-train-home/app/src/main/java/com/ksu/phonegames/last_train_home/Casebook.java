package com.ksu.phonegames.last_train_home;

import java.io.*;
import java.util.*;

/** Plain-text dossier. The first six exhibits are open, then each
 * deduction unlocks one follow-up before the final accusation. */
final class Casebook {
    final String[] header,ending;
    final String[][] question=new String[3][];
    final String[][] files=new String[9][],round=new String[4][];
    private static String[] read(BufferedReader r) throws IOException {
        String line=r.readLine();
        if(line==null)throw new EOFException();
        return line.split("\\|");
    }
    Casebook(InputStream input) throws IOException {
        try(BufferedReader r=new BufferedReader(new InputStreamReader(input,"UTF-8"))){
            header=read(r);
            for(int j=0;j<files.length;j++)files[j]=read(r);
            for(int j=0;j<round.length;j++)round[j]=read(r);
            ending=read(r);
            for(int j=0;j<3;j++)question[j]=read(r);
        }
    }
    static final int NO_MATCH=0,LINK=1,WRONG_PERSON=2,PROVEN=3,ASK=4,RETHINK=5;
    static class Progress {
        int step,pins,hints,errors,choice=-1,seen,history;
        boolean medal;
        Progress(String saved){
            if(saved.isEmpty())return;
            String[] p=saved.split(",");
            step=Integer.parseInt(p[0]);pins=Integer.parseInt(p[1]);
            hints=Integer.parseInt(p[2]);errors=Integer.parseInt(p[3]);
            choice=Integer.parseInt(p[4]);seen=Integer.parseInt(p[5]);
            history=Integer.parseInt(p[6]);medal="1".equals(p[7]);
        }
        String save(){
            return step+","+pins+","+hints+","+errors+","+choice+","+seen+","+history+","+(medal?1:0);
        }
        int count(){return Math.min(9,6+step);}
        boolean pinned(int i){return (pins&(1<<i))!=0;}
        boolean visited(int i){return (seen&(1<<i))!=0;}
        boolean toggle(int i){
            if(i<0 || i>=count() || step>=4 || !pinned(i) && full())return false;
            pins^=1<<i;
            return true;
        }
        boolean full(){return Integer.bitCount(pins)==2;}
        void restart(){
            step=pins=hints=errors=seen=0;choice=-1;
        }
        boolean resolve(int c){
            if(step!=4 || c<0 || c>1 || choice!=-1)return false;
            choice=c;history|=1<<c;
            medal|=hints==0;
            return true;
        }
    }
    int submit(Progress p,int answer){
        if(p.step>=4 || !p.full())return NO_MATCH;
        String pair=round[p.step][0];
        boolean match=p.pinned(pair.charAt(0)-'0') && p.pinned(pair.charAt(1)-'0');
        if(!match){p.errors++;return NO_MATCH;}
        if(p.step<3){
            if(answer==-1)return ASK;
            if(!question[p.step][4].equals(Integer.toString(answer))){
                p.errors++;return RETHINK;
            }
        }
        if(p.step==3 && !ending[0].equals(Integer.toString(answer))){
            p.errors++;
            return WRONG_PERSON;
        }
        p.pins=0;
        return ++p.step==4?PROVEN:LINK;
    }
}
