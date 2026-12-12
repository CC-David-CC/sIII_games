package com.ksu.phonegames.word_trail;

import java.io.Serializable;
import java.util.Arrays;

final class Trail implements Serializable {
    private static final long serialVersionUID=1;
    static final String[] GRIDS={"ACETDOGSKBANOPTZ","BEATOTNEPDTGZQMK","STARUDNENPGSDKQT",
        "GATEONDSREPYWHMB","IERIFNSTIIOSPNRM","WRHAEEWASRNKTSOI","TRTROULRTEEADRKE",
        "ARPENAOLMRCARLEF","ATULMDOCTRLIOSAN","IISLTUMKDGMARIEP","XOAIFBDRBTRGRIEU","RMAMPESCRTEOETRF"};
    static final String[] WORDS={"ACE DOG BAT","BEAN TOP ANT","STAR SUN RAN","GATE GONE ORE",
        "MOSS PINE FERN","WREN HAWK NEST","LAKE TROUT REED","ACORN MAPLE LEAF",
        "RAIN CLOUD STORM","PEAK RIDGE SUMMIT","FOX BADGER RABBIT","FOREST CAMPER STREAM"};
    static final String[] NAMES={"Trailhead","Footbridge","Sunrise","Old gate","Understory","Birdsong",
        "Still water","Autumn","Thunderhead","High country","Paw prints","Base camp"};
    static final int FOUND=1,DUPLICATE=2,OTHER=3,JUMP=4,REUSE=5,OUTSIDE=6;
    final int stage;
    final boolean practice;
    final String grid;
    final String[] targets;
    final int[] path=new int[16];
    final boolean[] found=new boolean[3];
    int count,length,error,misses;
    long elapsed;
    boolean assisted;
    Trail(int stage,boolean practice){
        this.stage=stage;this.practice=practice;
        grid=GRIDS[stage];
        targets=WORDS[stage].split(" ");
    }
    static int x(int cell){return 60+80*(cell%4);}
    static int y(int cell){return 211+80*(cell/4);}
    static boolean adjacent(int a,int b){
        return Math.max(Math.abs(a/4-b/4),Math.abs(a%4-b%4))==1;
    }
    static int cell(float x,float y){
        if(x<20 || y<171 || x>=340 || y>=491)return -1;
        return (int)((x-20)/80)+4*(int)((y-171)/80);
    }
    void clear(){length=error=0;}
    boolean begin(float x,float y){
        clear();
        int i=cell(x,y);
        if(i<0)return false;
        path[length++]=i;
        return true;
    }
    boolean move(float x,float y){
        if(length==0 || error!=0)return false;
        int i=cell(x,y);
        if(i<0){
            if(x<8 || x>=352 || y<159 || y>=503)error=OUTSIDE;
            return false;
        }
        if(i==path[length-1])return false;
        float dx=x-x(i),dy=y-y(i);
        if(dx*dx+dy*dy>33*33)return false;
        if(!adjacent(path[length-1],i)){error=JUMP;return true;}
        if(length>=2 && path[length-2]==i){length--;return true;}
        for(int j=0;j<length;j++)if(path[j]==i){error=REUSE;return true;}
        path[length++]=i;
        return true;
    }
    String text(){
        StringBuilder result=new StringBuilder(length);
        for(int i=0;i<length;i++)result.append(grid.charAt(path[i]));
        return result.toString();
    }
    int release(float x,float y){
        move(x,y);
        int last=cell(x,y);
        if(length==0 || last<0)error=OUTSIDE;
        else if(last!=path[length-1] && error==0)error=JUMP;
        int result=error;
        if(result==0){
            int i=Arrays.asList(targets).indexOf(text());
            if(i<0)result=OTHER;
            else if(found[i])result=DUPLICATE;
            else{found[i]=true;count++;result=FOUND;}
        }
        if(result>2)misses++;
        clear();
        return result;
    }
    int[] hint(){
        for(int i=0;i<3;i++)if(!found[i]){
            int[] result=new int[targets[i].length()];
            if(find(targets[i],result,0,0))return result;
        }
        return new int[0];
    }
    private boolean find(String word,int[] route,int i,int seen){
        if(i==word.length())return true;
        for(int j=0;j<16;j++)if((seen&(1<<j))==0 && grid.charAt(j)==word.charAt(i)
            && (i==0 || adjacent(route[i-1],j))){
            route[i]=j;
            if(find(word,route,i+1,seen|(1<<j)))return true;
        }
        return false;
    }
}
