package com.ksu.phonegames.tile_town;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;

final class Town implements Serializable {
    private static final long serialVersionUID=1;
    static final int EMPTY=0,ROAD=1,HOME=2,PARK=3,HALL=4,WATER=5,ROCK=6;
    static final int PLAY=0,WON=1,LOST=2;
    static final int[] PRICE={0,4,10,6};
    static final int[] START={34,34,36,42,42};
    static final int[] CAP={8,9,9,10,12};
    static final int[] REQUIRED={3,3,4,3,4};
    static final int[] PAR={2,3,3,3,3};
    static final int[] HALLS={40,38,67,49,40};
    static final int[][] NB=new int[90][];
    static {
        for(int k=0;k<90;k++){
            int[] a=new int[4];int n=0;
            if(k%9>0)a[n++]=k-1;
            if(k%9<8)a[n++]=k+1;
            if(k>=9)a[n++]=k-9;
            if(k<81)a[n++]=k+9;
            NB[k]=Arrays.copyOf(a,n);
        }
    }
    final int site,hall,cap,need;
    final boolean practice;
    final int[] grid=new int[90],queue=new int[90];
    final boolean[] linked=new boolean[90];
    int days,coins,used,state,homes,parks;
    boolean extra;
    private final ArrayList<Integer> log=new ArrayList<>();
    Town(int i,boolean practice){
        site=i;this.practice=practice;
        hall=HALLS[i];need=REQUIRED[i];cap=CAP[i];coins=START[i];
        grid[hall]=HALL;
        for(int k=0;k<90;k++){
            int x=k%9,y=k/9;
            if(i==1 && x==6 && y!=4 && y!=5 ||
               i==3 && (y==4 || y==6) && x!=2 && x!=6 ||
               i==4 && x==7 && (y<3 || y>5))grid[k]=WATER;
            if(i==2 && (k==40 || k==30 || k==32 || k==47 || k==51) ||
               i==4 && (k==20 || k==60))grid[k]=ROCK;
        }
        recompute();
    }
    private void recompute(){
        Arrays.fill(linked,false);
        queue[0]=hall;linked[hall]=true;
        int last=1;
        boolean north=false,south=false;
        for(int j=0;j<last;j++)for(int n:NB[queue[j]])if(!linked[n] && grid[n]==ROAD){
            queue[last++]=n;linked[n]=true;
            if(n/9<4)north=true;
            if(n/9>6)south=true;
        }
        homes=0;parks=0;
        boolean east=false,pair=false;
        for(int i=0;i<grid.length;i++)if(grid[i]==HOME){
            for(int n:NB[i])if(grid[n]==ROAD && linked[n]){
                linked[i]=true;homes++;
                if(i%9>6)east=true;
                break;
            }
        }
        int firstPark=-1,firstHome=-1;
        for(int i=0;i<grid.length;i++)if(grid[i]==HOME && linked[i]){
            for(int n:NB[i]){
                if(grid[n]==HOME && linked[n])pair=true;
                if(grid[n]==PARK){
                    linked[n]=true;
                    if(firstPark<0){firstPark=n;firstHome=i;parks=1;}
                    else if(n!=firstPark && i!=firstHome)parks=2;
                }
            }
        }
        // If the first home has two parks and a second home shares only
        // the first park, assign that home to the first and swap.
        if(parks==1 && site==4){
            boolean otherPark=false,otherHome=false;
            for(int n:NB[firstHome])if(n!=firstPark && grid[n]==PARK)otherPark=true;
            for(int n:NB[firstPark])if(n!=firstHome && grid[n]==HOME && linked[n])otherHome=true;
            if(otherPark && otherHome)parks=2;
        }
        extra=site==0 || site==1 && east || site==2 && pair ||
              site==3 && north && south || site==4 && coins>=10;
    }
    int income(){return homes*6;}
    boolean ready(){return homes>=need && parks>=(site==4?2:1) && extra;}
    boolean canBuild(int k,int tool){
        return state==PLAY && k>=0 && k<90 && grid[k]==0 && tool>=1 && tool<=3 &&
            (practice || used<4 && coins>=PRICE[tool]);
    }
    boolean build(int k,int tool){
        if(!canBuild(k,tool))return false;
        log.add(k);
        if(!practice){coins-=PRICE[tool];used++;}
        grid[k]=tool;
        recompute();
        return true;
    }
    // The ghost and the final build use exactly the same connectivity.
    int preview(int k,int tool){return preview(k,tool,null);}
    int preview(int k,int tool,boolean[] connections){
        if(!canBuild(k,tool))return -1;
        grid[k]=tool;recompute();
        int result=linked[k]?homes:-1;
        if(connections!=null)System.arraycopy(linked,0,connections,0,linked.length);
        grid[k]=0;recompute();
        return result;
    }
    boolean endDay(){
        if(state!=PLAY || practice)return false;
        log.add(-used-1);
        boolean goal=ready();
        days++;
        coins+=income();
        used=0;
        recompute();
        if(goal)state=WON;
        else if(days>=cap)state=LOST;
        return true;
    }
    boolean undo(){
        if(state!=PLAY || log.isEmpty())return false;
        int k=log.remove(log.size()-1);
        if(k<0){
            days--;
            used=-k-1;
            coins-=income();
        }else{
            if(!practice){used--;coins+=PRICE[grid[k]];}
            grid[k]=EMPTY;
        }
        recompute();
        return true;
    }

    // A free build has no day endings or demolition. Replaying the at most
    // 89 placements also restores Undo and derives links from the actual map.
    String draft(int tool){
        if(!practice || tool<ROAD || tool>PARK)throw new IllegalArgumentException();
        StringBuilder raw=new StringBuilder("1").append(site).append(tool);
        for(int k:log)raw.append(k/10).append(k%10).append(grid[k]);
        return raw+"."+checksum(raw.toString());
    }
    private static String checksum(String raw){
        java.util.zip.CRC32 crc=new java.util.zip.CRC32();
        crc.update(raw.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        return Long.toHexString(crc.getValue());
    }
    static final class Draft {
        final Town town;
        final int tool;
        Draft(Town town,int tool){this.town=town;this.tool=tool;}
    }
    static Draft openDraft(int site,String value){
        if(value==null||site<0||site>=HALLS.length||value.length()>279)return null;
        int dot=value.indexOf('.');
        if(dot<3||dot%3!=0||!value.substring(dot+1).equals(checksum(value.substring(0,dot))))return null;
        for(int i=0;i<dot;i++)if(value.charAt(i)<'0'||value.charAt(i)>'9')return null;
        int tool=value.charAt(2)-'0';
        if(value.charAt(0)!='1'||value.charAt(1)-'0'!=site||tool<ROAD||tool>PARK)return null;
        Town t=new Town(site,true);
        for(int i=3;i<dot;i+=3){
            int k=(value.charAt(i)-'0')*10+value.charAt(i+1)-'0';
            if(!t.build(k,value.charAt(i+2)-'0'))return null;
        }
        return new Draft(t,tool);
    }
}
