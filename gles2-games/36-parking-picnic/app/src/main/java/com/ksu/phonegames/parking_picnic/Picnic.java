package com.ksu.phonegames.parking_picnic;

import java.io.Serializable;
import java.util.*;

/** The position of a vehicle is its first cell along its fixed row or column.
 * Three bits encode that position. Each gesture costs one move. */
final class Picnic implements Serializable {
    private static final long serialVersionUID=1;
    static final int N=6;
    static final class Lot{
        final int par,count;
        final int[] base,step,size;
        final long[] masks;
        final long initial,bushes;
        Lot(int par,String diagram){
            this.par=par;
            if(diagram.length()!=36)throw new IllegalArgumentException(diagram);
            int n=0;
            long walls=0,z=0;
            for(int k=0;k<36;k++){
                char c=diagram.charAt(k);
                if(c=='#')walls|=1L<<k;
                if(c>='A')n=Math.max(n,c-'A'+1);
            }
            this.count=n;bushes=walls;
            base=new int[n];step=new int[n];size=new int[n];masks=new long[n];
            for(int i=0;i<n;i++){
                int first=diagram.indexOf('A'+i);
                step[i]=diagram.indexOf('A'+i,first+1)==first+1?1:N;
                int pos=axis(first,i);
                base[i]=first-step[i]*pos;
                for(int a=first;a<36 && diagram.charAt(a)=='A'+i;a+=step[i]){
                    masks[i]|=1L<<(a-first);
                    size[i]++;
                }
                if(size[i]<2 || size[i]>3 || pos+size[i]>N)throw new IllegalArgumentException(diagram);
                z|=(long)pos<<(3*i);
            }
            initial=z;
        }
        int axis(int cell,int i){return step[i]==1?cell%N:cell/N;}
        int cell(long z,int i){return base[i]+step[i]*position(z,i);}
        long occupied(long z){
            long mask=bushes;
            for(int i=0;i<count;i++)mask|=masks[i]<<cell(z,i);
            return mask;
        }
        int at(long z,int k){
            if(k<0 || k>=36)return -1;
            for(int i=0;i<count;i++)if(((masks[i]<<cell(z,i))&(1L<<k))!=0)return i;
            return -1;
        }
        int limit(long z,int i,int dir,long occupied){
            int p=position(z,i);
            while(p+dir>=0 && p+dir+size[i]<=N){
                int target=dir<0?p-1:p+size[i];
                if((occupied & (1L<<(base[i]+target*step[i])))!=0)break;
                p+=dir;
            }
            return p;
        }
        int clamp(long z,int i,int requested){
            int p=position(z,i);
            if(requested==p)return p;
            int edge=limit(z,i,requested<p?-1:1,occupied(z));
            return requested<p?Math.max(edge,requested):Math.min(edge,requested);
        }
    }
    static final Lot[] LEVELS={
        // BOARDS
        new Lot(1,"....BB......AA.....#....CC...D.....D"),
        new Lot(2,".......#..BB.........C..AA.C.....C.."),
        new Lot(3,"...#.C....BCAA..BC......#.D....#D..."),
        new Lot(4,"...#EE........C...AACBD...CBD#......"),
        new Lot(5,".EE.BB..CGG.AACH.....H..IFFDD.I....."),
        new Lot(6,".#JJB.HH..B.AADFEICCDFEI.#.FE....GG."),
        new Lot(7,"BG##..BG.EEE..AADC.FF.DCHHI.DK#.IJJK"),
        new Lot(8,"BBB#..F..HIIF#.HGG..AAD..CC.D.KKJJEE"),
        new Lot(9,"..DC..AADCJ...G.JFIEG..FIEHHBB..KKK."),
        new Lot(10,"E.#..JE..HHJ.FFFGI..C.GIAAC...BBB.DD"),
        new Lot(11,"...D..H..DGGHIIDCC....B...AAB.EEEFF."),
        new Lot(12,"H..E..H..EGGHCCDDI.AAFBI...FBI....B."),
        new Lot(14,"....CC#GG.D.AA..D.HHFFD.#I.EEE.IBBJJ"),
        new Lot(16,".EIID.#E..D.AAC.H...C.H...FGH...FGBB"),
        new Lot(18,"JJK.IIB.KGGHBDDD.H...FEEAA.F.C...F.C"),
        new Lot(20,"..EB....EBHH...BF...AAFIGCCCDIG...DI")
    };
    static int position(long z,int i){return (int)(z>>>(3*i))&7;}
    static long shifted(long z,int i,int pos){
        return z ^ ((long)(position(z,i)^pos)<<(3*i));
    }
    static boolean solved(long z){return position(z,0)==4;}
    static int pack(int i,int p){return (i<<3)|p;}
    final int index;
    final ArrayList<Long> history=new ArrayList<>();
    long board;
    int hints;
    Picnic(int i){index=i;board=lot().initial;}
    Lot lot(){return LEVELS[index];}
    int moves(){return history.size();}
    boolean move(int i,int position){
        if(i<0 || i>=lot().count || solved(board) || position==position(board,i) ||
            lot().clamp(board,i,position)!=position)return false;
        history.add(board);
        board=shifted(board,i,position);
        return true;
    }
    boolean undo(){
        if(history.isEmpty())return false;
        board=history.remove(history.size()-1);
        return true;
    }

    static final class Solver{
        private final long[] queue=new long[32768],keys=new long[65536];
        private final int[] first=new int[32768];
        private boolean add(long z){
            int k=(int)((z*0x9e3779b97f4a7c15L)>>>48);
            while(keys[k]!=0){
                if(keys[k]==z+1)return false;
                k=(k+1)&65535;
            }
            keys[k]=z+1;
            return true;
        }
        int hint(Lot lot,long start){
            if(solved(start))return -1;
            Arrays.fill(keys,0L);
            add(start);queue[0]=start;
            int end=1;
            for(int q=0;q<end;q++){
                long b=queue[q];
                long mask=lot.occupied(b);
                for(int i=0;i<lot.count;i++)for(int dir=-1;dir<=1;dir+=2){
                    int edge=lot.limit(b,i,dir,mask);
                    for(int p=position(b,i);p!=edge;){
                        p+=dir;
                        long next=shifted(b,i,p);
                        if(!add(next))continue;
                        int action=q==0?pack(i,p):first[q];
                        if(solved(next))return action;
                        first[end]=action;queue[end++]=next;
                    }
                }
            }
            return -1;
        }
    }
}
