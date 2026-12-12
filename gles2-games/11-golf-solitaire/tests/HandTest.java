package com.ksu.phonegames.golf_solitaire;
import java.util.*;

public class HandTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    private static void unique(Hand h){
        int[] seen=new int[52];
        for(int i=0;i<7;i++)for(int n=0;n<h.sizes[i];n++)seen[h.piles[i][n]]++;
        for(int i=h.draws;i<h.stock.length;i++)seen[h.stock[i]]++;
        for(int i=0;i<=h.steps;i++)seen[h.discard[i]]++;
        for(int n:seen)check(n==1);
    }
    // Independent search over legal steps. Current column heights, stock
    // index and discard rank determine all reachable future plays.
    private static boolean solve(Hand h,Set<Long> seen){
        if(h.left==0)return true;
        long key=h.draws*13+h.top()%13;
        for(int n:h.sizes)key=key*8+n;
        if(!seen.add(key))return false;
        for(int i=0;i<8;i++){
            if(i==Hand.DRAW && h.draws>=Hand.PAR[h.hole])continue;
            if(!h.play(i))continue;
            unique(h);
            if(solve(h,seen))return true;
            check(h.undo());
        }
        return false;
    }
    public static void main(String[] args){
        Random rng=new Random(11);
        for(int level=0;level<6;level++){
            Hand h=new Hand(level,rng);
            unique(h);
            int cards=h.left;
            check(solve(h,new HashSet<>()) && h.state()==Hand.WON);
            System.out.print("Hole "+(level+1)+"   "+h.draws+" draws   ");
            for(int i=0;i<h.steps;i++)System.out.print(h.history[i]==7?"d":String.valueOf(h.history[i]));
            System.out.println();
            while(h.undo())unique(h);
            check(h.draws==0 && h.left==cards && !h.undo());
            while(h.play(Hand.DRAW)){}
            unique(h);
            while(h.state()==Hand.PLAY)check(h.play(h.hint()));
            check(h.state()==Hand.EMPTY && h.undo());
        }
        Hand lesson=new Hand(Hand.LESSON,rng);
        check(lesson.exposed(0)%13==5 && lesson.top()%13==4);
        check(lesson.play(0) && lesson.exposed(0)%13==7);
        check(lesson.play(7) && !lesson.play(1) && !lesson.play(7));
        check(lesson.state()==Hand.PLAY && lesson.remaining()==0);
        for(int i:new int[]{2,2,2,3,3,3,0,0,4,5,6,1})check(lesson.play(i));
        check(lesson.state()==Hand.WON);
        for(int run=0;run<5000;run++){
            Hand h=new Hand(Hand.RANDOM,rng);
            int seed=h.top();
            for(int turn=0;turn<150;turn++){
                unique(h);
                if(rng.nextInt(5)==0)h.undo();
                else if(h.state()==Hand.PLAY)h.play(rng.nextBoolean()?h.hint():rng.nextInt(8));
                else break;
            }
            h.reset();
            unique(h);
            check(h.top()==seed && h.left==35 && h.remaining()==16);
        }
        System.out.println("5,000 random decks, reset and undo checks passed.");
    }
}
