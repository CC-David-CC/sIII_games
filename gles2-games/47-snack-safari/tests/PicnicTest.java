package com.ksu.phonegames.snack_safari;

import java.util.*;

public final class PicnicTest {
    static void check(boolean valid){if(!valid)throw new AssertionError();}
    static void verify(Picnic p){
        int total=0;
        int[] counts=new int[3];
        for(int i=0;i<p.used();i++)counts[p.orders[i]]++;
        for(int i=0;i<p.guests;i++){
            total+=p.plate[i];
            check(p.plate[i]>=0 && p.plate[i]<=6 && p.plate[i]==counts[i]);
            check(p.wish[i]>=1 && p.wish[i]<=6);
            if(p.mode==Picnic.SHARE)check(p.wish[i]*p.guests==p.total);
            for(int j=i+1;j<p.guests;j++)check(p.guest[i]!=p.guest[j]);
        }
        check(p.remaining>=0 && total+p.remaining==p.total);
        Picnic q=Picnic.restore(p.pack(),p.completed,p.bonus);
        check(q.pack().equals(p.pack()) && q.completed==p.completed && q.bonus==p.bonus);
        check(Arrays.equals(q.plate,p.plate) && Arrays.equals(q.guest,p.guest));
    }
    static void solve(Picnic p){
        verify(p);
        if(p.mode==Picnic.PICK){
            int match=-1;
            for(int i=0;i<3;i++){
                check(p.baskets[i]>=1 && p.baskets[i]<=6);
                for(int j=i+1;j<3;j++)check(p.baskets[i]!=p.baskets[j]);
                if(p.baskets[i]==p.wish[0])match=i;
                else check(p.pick(i)==Picnic.TRY && !p.won() && p.remaining==p.total);
            }
            verify(p);check(p.pick(match)==Picnic.FEAST);
        }else{
            if(p.mode==Picnic.SHARE){
                for(int i=0;i<p.total;i++){
                    int seat=i/6;
                    if(seat<p.guests)p.give(seat);
                    verify(p);
                }
                check(!p.won() && p.remaining==0 && p.hints);
                check(p.give(0)==Picnic.TRY);
                while(p.used()>0)check(p.undo()==Picnic.BACK);
            }
            check(p.give(-1)==Picnic.NO && p.used()==0);
            if(p.guests>1){
                p.give(1);p.give(0);
                if(!p.won()){
                    check(p.take(1)==Picnic.BACK);
                    check(p.undo()==Picnic.BACK && p.plate[0]==0);
                }
            }
            for(int j=0;j<6;j++)for(int i=0;i<p.guests;i++)if(p.needsFood(i)){
                int result=p.give(i);
                check(result==(p.remaining==0?Picnic.FEAST:Picnic.GIVE));
                verify(p);
            }
        }
        verify(p);
        int stars=p.completed,extra=p.bonus;
        check(p.won() && p.give(0)==Picnic.NO && p.pick(0)==Picnic.NO &&
              p.undo()==Picnic.NO && stars==p.completed && extra==p.bonus);
    }
    public static void main(String[] args){
        Picnic p=new Picnic();
        for(int i=0;i<20;i++){
            p.start(i,0);solve(p);
            check(p.completed==(1<<(i+1))-1);
        }
        int all=p.completed;
        p.start(8,0);p.give(1);
        check(!p.won() && p.give(1)==Picnic.TRY);
        verify(p);
        for(int i=0;i<1500;i++){
            p.another();solve(p);check(p.completed==all && p.bonus==i+1);
        }
        for(String text:new String[]{null,"","1,2,0,0,9,0","1,55,0,0,0,","1,19,0,1,0,8","1,4,0,1,0,00"}){
            Picnic q=Picnic.restore(text,all,5);
            check(q.level==0 && q.remaining==2 && q.completed==all && q.bonus==5);
        }
        System.out.println("20 authored meals and 1500 remixes, wrong baskets, unequal shares and resume passed");
    }
}
