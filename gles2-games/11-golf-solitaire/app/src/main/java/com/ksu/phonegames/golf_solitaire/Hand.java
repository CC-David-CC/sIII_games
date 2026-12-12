package com.ksu.phonegames.golf_solitaire;

import java.io.Serializable;
import java.util.Arrays;
import java.util.Random;

/** Seven columns, a queue of face-down cards and a discard stack.
 * A distinct card id identifies both suit and rank. Each source string
 * lists covered cards first, then a seed discard, then stock in draw order. */
final class Hand implements Serializable {
    private static final long serialVersionUID=1;
    static final int DRAW=7, RANDOM=6, LESSON=7;
    static final int PLAY=0, WON=1, EMPTY=2;
    static final String RANKS="A23456789TJQK";
    static final String[] HOLES={
        "4567 3456 2345 9TJQ 89TJ 789T KQJT 5 6J9QK3AK627AA284QK3827A",
        "4 6 78 5432A KQJT9 KJ975 QT864 5 27JT7A3JT2953KAQ4K6A398682Q",
        "67 89 56 TJQK 4567 9TJQ 3456 5 8TQ7K22893T38JK42A3A9A74AKQJ2",
        "9578T 463AK Q75Q4 22J75 TKAQK 3KJ65 6Q872 4 386T2T94J8AAJ399",
        "AA28K 6QT29 9T457 2785Q KJ833 KJA56 7TK76 J 4249396QQ4T58JA3",
        "28468 7AJJ7 Q64A6 4Q95T 89T59 K3AJJ QKT23 Q 9K458375A2K2736T",
        null,
        "986 K 432 765 T J Q 5 A"
    };
    static final int[] PAR={3,5,5,10,12,13};
    final int hole;
    final int[][] piles=new int[7][];
    final int[] sizes=new int[7];
    final int[] stock;
    final int[] discard=new int[52];
    final int[] history=new int[52];
    int left,draws,steps;
    boolean guided;

    Hand(int hole,Random rng){
        this.hole=hole;
        if(hole==RANDOM){
            int[] deck=new int[52];
            for(int i=0;i<52;i++)deck[i]=i;
            for(int i=51;i>0;i--){
                int j=rng.nextInt(i+1);
                int temp=deck[i];deck[i]=deck[j];deck[j]=temp;
            }
            for(int i=0;i<7;i++)piles[i]=Arrays.copyOfRange(deck,i*5,i*5+5);
            discard[0]=deck[35];
            stock=Arrays.copyOfRange(deck,36,52);
        }else{
            String[] ranks=HOLES[hole].split(" ");
            int[] used=new int[13];
            for(int i=0;i<7;i++)piles[i]=convert(ranks[i],used);
            discard[0]=convert(ranks[7],used)[0];
            stock=convert(ranks[8],used);
        }
        reset();
    }
    private static int[] convert(String ranks,int[] used){
        int[] cards=new int[ranks.length()];
        for(int i=0;i<cards.length;i++){
            int rank=RANKS.indexOf(ranks.charAt(i));
            if(rank<0 || used[rank]>=4)throw new IllegalArgumentException("Invalid deck");
            cards[i]=rank+13*((used[rank]++ + rank)%4);
        }
        return cards;
    }
    void reset(){
        steps=draws=left=0;
        guided=false;
        for(int i=0;i<7;i++){
            sizes[i]=piles[i].length;
            left+=sizes[i];
        }
    }
    int remaining(){return stock.length-draws;}
    int top(){return discard[steps];}
    int exposed(int i){return piles[i][sizes[i]-1];}
    boolean legal(int i){
        return i==DRAW?remaining()>0:i>=0 && i<7 && sizes[i]>0 &&
            Math.abs(exposed(i)%13-top()%13)==1;
    }
    int hint(){
        for(int i=0;i<7;i++)if(legal(i))return i;
        return remaining()>0?DRAW:-1;
    }
    int state(){return left==0?WON:hint()<0?EMPTY:PLAY;}
    boolean play(int i){
        if(left==0 || !legal(i))return false;
        history[steps++]=i;
        if(i==DRAW)discard[steps]=stock[draws++];
        else{
            discard[steps]=piles[i][--sizes[i]];
            left--;
        }
        return true;
    }
    boolean undo(){
        if(steps==0)return false;
        int i=history[--steps];
        if(i==DRAW)draws--;
        else{sizes[i]++;left++;}
        return true;
    }
    int streak(){
        int count=0;
        for(int i=steps-1;i>=0 && history[i]!=DRAW;i--)count++;
        return count;
    }
}
