package com.ksu.phonegames.whistle_woods;

import java.util.ArrayList;
import java.util.Arrays;
import java.io.Serializable;

/** A single empty position and orthogonal slides. Each rail has two ports,
 * numbered clockwise from north. The animals wait on fixed squares. */
final class Woods implements Serializable {
    private static final long serialVersionUID=1;
    static final int[] DELTA={-4,1,4,-1};
    static final int[] MASK={0,10,5,3,6,12,9,0};
    static final int TREE=7;
    static final class Level{
        final long initial;
        final int start,goal,fixed,animalMask,par;
        final int[] animals;
        Level(String diagram,int start,int goal,int par,int... animals){
            long z=0;
            int lock=0,pets=0;
            for(int k=0;k<16;k++){
                char c=diagram.charAt(k);
                int kind=".abcdefx".indexOf(Character.toLowerCase(c));
                if(kind<0)throw new IllegalArgumentException();
                z|=(long)kind<<(4*k);
                if(Character.isUpperCase(c))lock|=1<<k;
            }
            for(int k:animals)pets|=1<<k;
            this.initial=z;this.start=start;this.goal=goal;this.par=par;
            this.animals=animals;fixed=lock;animalMask=pets;
        }
        int trace(long z,int[] path){
            int k=start,side=3,n=0,seen=0;
            while(k>=0 && (seen&(1<<k))==0){
                int m=MASK[kind(z,k)];
                if((m&(1<<side))==0)break;
                seen|=1<<k;
                if(path!=null)path[n]=k;
                n++;
                int exit=Integer.numberOfTrailingZeros(m^(1<<side));
                if(k==goal && exit==1)return (seen&animalMask)==animalMask?n:-n;
                k=neighbor(k,exit);
                side=exit^2;
            }
            return 0;
        }
        boolean movable(long z,int k){
            return k>=0 && k<16 && (fixed&(1<<k))==0 && adjacent(k,hole(z));
        }
    }
    static final Level[] LEVELS={
        new Level("XaXXA.AAXXXXXXXX",4,7,1,6),
        new Level("XfaXA.aAXXXXXXXX",4,7,2,5),
        new Level("XXXXAd.AXefXXcfX",4,7,3,9),
        new Level("Xa.aXadeAfcaXXXX",8,11,4,5,10),
        new Level("daaXb.aAcbdXAFXX",12,7,5,9,6),
        new Level("eafXfd.AfcfXXXXX",4,7,6,5,10),
        new Level("XdaeXacaA.faXXXX",8,3,7,10,1),
        new Level("Xa.XXdfAXdaXAdfX",12,7,8,9,6),
        new Level(".aaXdfeXcaaAXXXX",0,11,10,1,5,9),
        new Level("ecXXa.XXfaAAdfXX",0,11,12,1,4,8),
        new Level("afaAae.XadcXXXXX",8,3,14,1,5,10),
        new Level("XfedAf.dXbffXCAA",4,15,16,1,10,13)
    };
    static int kind(long z,int k){return (int)(z>>>(4*k))&15;}
    static int hole(long z){
        for(int i=0;i<16;i++)if(kind(z,i)==0)return i;
        throw new IllegalStateException("No empty square");
    }
    static int neighbor(int k,int d){
        int n=k+DELTA[d];
        return n<0 || n>=16 || (d==1 && k%4==3) || (d==3 && k%4==0)?-1:n;
    }
    static boolean adjacent(int k,int j){
        return Math.abs(k%4-j%4)+Math.abs(k/4-j/4)==1;
    }
    static long slide(long z,int k,int gap){
        long piece=kind(z,k);
        return z^(piece<<(4*k))^(piece<<(4*gap));
    }

    final int level;
    final ArrayList<Long> undo=new ArrayList<>();
    long board;
    int hints;
    Woods(int level){this.level=level;board=spec().initial;}
    Level spec(){return LEVELS[level];}
    int moves(){return undo.size();}
    int status(){return spec().trace(board,null);}
    boolean move(int k){
        if(status()>0 || !spec().movable(board,k))return false;
        undo.add(board);
        board=slide(board,k,hole(board));
        return true;
    }
    boolean back(){
        if(undo.isEmpty())return false;
        board=undo.remove(undo.size()-1);
        return true;
    }

    /** First move of a shortest solution. All released boards have at
     * most 15,120 reachable states. Scratch memory belongs to the worker. */
    static final class Search{
        private final long[] seen=new long[32768],queue=new long[16384];
        private final int[] first=new int[16384];
        private boolean add(long z){
            long hash=z*0x9e3779b97f4a7c15L;
            int slot=(int)(hash>>>49);
            while(seen[slot]!=0){
                if(seen[slot]==z)return false;
                slot=(slot+1)&32767;
            }
            seen[slot]=z;
            return true;
        }
        int hint(Level spec,long start){
            if(spec.trace(start,null)>0)return -1;
            Arrays.fill(seen,0);
            add(start);
            queue[0]=start;
            int end=1;
            for(int i=0;i<end;i++){
                long z=queue[i];
                int gap=hole(z);
                for(int j=0;j<4;j++){
                    int k=neighbor(gap,j);
                    if(k<0 || (spec.fixed&(1<<k))!=0)continue;
                    long next=slide(z,k,gap);
                    if(!add(next))continue;
                    int move=i==0?k:first[i];
                    if(spec.trace(next,null)>0)return move;
                    first[end]=move;
                    queue[end++]=next;
                }
            }
            return -1;
        }
    }
}
