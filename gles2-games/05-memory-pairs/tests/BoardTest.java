package com.ksu.phonegames.memory_pairs;
import java.util.Random;
import java.io.*;

public class BoardTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception {
        Random r=new Random(213);
        for(int level=0;level<3;level++)for(int seed=0;seed<3000;seed++){
            Board b=new Board(level,seed%3,r);
            if(b.mode==2){check(b.pick(0)==0);b.tick(4);}
            int n=b.deck.length;
            int j=1;
            while(b.deck[j]==b.deck[0])j++;
            check(b.pick(0)==1 && b.pick(0)==0 && b.pick(j)==3);
            check(b.pick(n-1)==0 && b.turns==1);
            b.tick(.8);check(b.pick(n-1)==0);
            if(seed<3){
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                new ObjectOutputStream(bytes).writeObject(b);
                b=(Board)new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray())).readObject();
                check(b.first==0 && b.second==j && b.pick(n-1)==0);
            }
            b.tick(1);
            if(b.mode==2 && seed%2==0){
                for(int k=1;k<3+level;k++){
                    check(b.pick(0)==1 && b.pick(j)==3);b.tick(1);
                }
                check(!b.won && b.finished && b.air()==0 && b.pick(0)==0);
                continue;
            }
            for(int i=0;i<n;i++)if(!b.found[i]){
                check(b.pick(i)==1);
                b.peek();b.tick(3);
                for(int k=i+1;k<n;k++)if(b.deck[k]==b.deck[i]){
                    check(b.pick(k)==2);b.tick(.5);
                    check(b.pick(i)==0 && b.face(k));
                }
            }
            check(b.finished && b.won && b.turns==n/2+1 && b.longest==n/2);
        }
        System.out.println("9000 deals passed");
    }
}
