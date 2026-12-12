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
            String[] fields=saved.split(",",-1);
            if(fields.length!=8)return;
            int[] a=new int[8];
            try{
                for(int j=0;j<a.length;j++)a[j]=Integer.parseInt(fields[j]);
            }catch(NumberFormatException ex){return;}
            if(a[0]<0 || a[0]>4 || a[3]<0 || a[4]<-1 || a[4]>1 ||
                a[6]<0 || a[6]>3 || a[7]<0 || a[7]>1)return;
            int available=1<<Math.min(9,6+a[0]);
            if(a[1]<0 || a[1]>=available || Integer.bitCount(a[1])>2 ||
                a[5]<0 || a[5]>=available || a[2]<0 || a[2]>=16)return;
            if(a[0]==4 && a[1]!=0 || a[4]>=0 && (a[0]!=4 || (a[6]&(1<<a[4]))==0))return;
            step=a[0];pins=a[1];hints=a[2];errors=a[3];
            choice=a[4];seen=a[5];history=a[6];medal=a[7]==1;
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
