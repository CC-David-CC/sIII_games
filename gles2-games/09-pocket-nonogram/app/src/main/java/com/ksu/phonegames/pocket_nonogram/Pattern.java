package com.ksu.phonegames.pocket_nonogram;

import java.io.Serializable;
import java.util.ArrayDeque;
import java.util.Arrays;

final class Pattern implements Serializable {
    private static final long serialVersionUID=1;
    static final String[] NAMES={"Heart","Little fir","Butterfly","Dancer","Tulip","Sailboat",
        "Mug","Whale","Cabin","Kitten","Umbrella","Space visitor"};
    static final String[][] DESIGNS={
        {"01010","11111","11111","01110","00100"},
        {"00100","01110","00100","11111","00100"},
        {"10110","01101","11011","01101","10110"},
        {"11001","10101","01110","01010","10001"},
        {"101101","111111","011110","001100","101100","011100"},
        {"001000","001100","101110","101111","111111","011110"},
        {"000000","111110","111101","111101","111110","011000"},
        {"000010","011011","111110","101111","111110","011100"},
        {"0001000","0011100","0111110","1111111","0110110","0110110","0110110"},
        {"1000001","1100011","1111111","1011101","1111111","0111110","0011100"},
        {"0001000","0111110","1111111","1011101","0001000","0101000","0111000"},
        {"0100010","0010100","0111110","1101011","1111111","1010101","0100010"}
    };
    final int level,n;
    final int[] truth;
    final int[][] options;
    final String[] clues;
    final byte[] state;
    final byte[] cells;
    final ArrayDeque<byte[]> undo=new ArrayDeque<>();
    int strokes;
    boolean assisted;
    long elapsed;
    Pattern(int level){
        this.level=level;
        n=DESIGNS[level].length;
        cells=new byte[n*n];
        state=new byte[2*n];
        clues=new String[2*n];
        truth=new int[2*n];
        options=new int[2*n][];
        for(int line=0;line<2*n;line++){
            for(int j=0;j<n;j++){
                int i=cell(line,j);
                if(DESIGNS[level][i/n].charAt(i%n)=='1')truth[line]|=1<<j;
            }
            String runs=clue(truth[line]);
            clues[line]=runs;
            int[] buf=new int[1<<n];int size=0;
            for(int mask=0;mask<1<<n;mask++)if(runs.equals(clue(mask)))buf[size++]=mask;
            options[line]=Arrays.copyOf(buf,size);
        }
        update();
    }
    int cell(int line,int j){return line<n?line*n+j:j*n+line-n;}
    private String clue(int mask){
        String s="";
        int k=0;
        for(int j=0;j<=n;j++){
            if((mask&(1<<j))!=0)k++;
            else if(k>0){s+=(s.isEmpty()?"":" ")+k;k=0;}
        }
        return s.isEmpty()?"0":s;
    }
    private int bits(int line,int value){
        int b=0;
        for(int j=0;j<n;j++)if(cells[cell(line,j)]==value)b|=1<<j;
        return b;
    }
    void update(){
        for(int l=0;l<2*n;l++){
            int on=bits(l,1),off=bits(l,2);
            state[l]=-1;
            for(int mask:options[l])if((mask&on)==on && (mask&off)==0){
                state[l]=(byte)(mask==on?1:0);
                break;
            }
        }
    }
    boolean solved(){
        for(int i=0;i<n;i++)if(bits(i,1)!=truth[i])return false;
        return true;
    }
    void commit(byte[] before){
        if(Arrays.equals(cells,before))return;
        if(undo.size()>=200)undo.removeFirst();
        undo.addLast(before);
        strokes++;
        update();
    }
    boolean back(){
        if(undo.isEmpty())return false;
        System.arraycopy(undo.removeLast(),0,cells,0,cells.length);
        update();return true;
    }
    // [line, location, action, count of compatible placements]. Prefer
    // forced fills to optional crosses, with full-width runs first.
    int[] deduction(){
        int[] best=null;
        for(int l=0;l<2*n;l++){
            int on=bits(l,1),off=bits(l,2),all=(1<<n)-1,any=0,count=0;
            for(int m:options[l])if((on&m)==on && (off&m)==0){
                all&=m;any|=m;count++;
            }
            if(count==0)return null;
            for(int j=0;j<n;j++){
                int i=cell(l,j);
                if(cells[i]!=0)continue;
                int type=(all&(1<<j))!=0?1:(any&(1<<j))==0?2:0;
                if(type==0)continue;
                if(best==null || type<best[2] || (type==best[2] && count<best[3]))
                    best=new int[]{l,i,type,count};
            }
        }
        return best;
    }
    int[] help(){
        assisted=true;
        for(int i=0;i<cells.length;i++){
            boolean filled=(truth[i/n]&(1<<(i%n)))!=0;
            if(cells[i]!=0 && (cells[i]==1)!=filled)return new int[]{i/n,i,0,0};
        }
        return deduction();
    }
}
