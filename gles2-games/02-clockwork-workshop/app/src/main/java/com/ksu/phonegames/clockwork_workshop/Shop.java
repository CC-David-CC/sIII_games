package com.ksu.phonegames.clockwork_workshop;

import java.io.Serializable;

final class Shop implements Serializable {
    private static final long serialVersionUID=1L;
    static final String[] TITLES={"Station clock","Night train","Pocket watch","Town bell","Grand orrery"};
    static final int[] GEARS={12,18,24,30,36};
    static final int[] SPRINGS={0,1,2,2,3};
    static final int[] FACES={0,0,0,1,2};
    int level,balance,sent,tier,springs,faces,strokes,perfect;
    boolean doubleDie,complete;
    double partial,elapsed;
    int needed() {return GEARS[level]-sent;}
    int springGoal(){return SPRINGS[level];}
    int faceGoal(){return FACES[level];}
    int pressCost(){return tier==0?5:8;}
    boolean ready(){return balance>=needed() && springs>=springGoal() && faces>=faceGoal();}
    boolean bonus(){return Math.abs((elapsed%1.5)-.75)<.16;}
    void tick(double seconds){
        if(complete || seconds<=0)return;
        elapsed+=seconds;
        partial+=seconds*tier;
        int made=(int)(partial+1e-9);
        partial=Math.max(0,partial-made);
        add(made);
    }
    private void add(int gears){
        balance=(int)Math.min(Integer.MAX_VALUE,(long)balance+gears);
    }
    int craft(){
        if(complete)return 0;
        int made=doubleDie?2:1;
        if(level>0 && bonus()){
            made++;
            perfect++;
        }
        strokes++;
        add(made);
        return made;
    }
    String press(){
        if(complete)return "Shift closed";
        if(tier>=3)return "Press at maximum speed";
        if(level==0 && tier>0)return "Upgrade from shift 2";
        if(balance<pressCost())return "Make "+(pressCost()-balance)+" more gears";
        balance-=pressCost();
        tier++;
        return null;
    }
    String die(){
        if(complete || level<2)return "Opens in shift 3";
        if(doubleDie)return "Double die installed";
        if(balance<12)return "Need 12 gears for a double die";
        balance-=12;
        doubleDie=true;
        return null;
    }
    String wind(){
        if(complete || springs>=springGoal())return "All springs ready";
        if(balance<3)return "A spring needs 3 gears";
        balance-=3;
        springs++;
        return null;
    }
    String face(){
        if(complete || faces>=faceGoal())return "All dials ready";
        if(balance<4)return "A dial needs 4 gears";
        balance-=4;
        faces++;
        return null;
    }
    String deliver(){
        if(complete)return "Already delivered";
        // Keep parts reusable while building the order. Never silently
        // spend the last few gears when an assembly is still missing.
        if(springs<springGoal())return "Wind "+(springGoal()-springs)+" more spring(s)";
        if(faces<faceGoal())return "Assemble "+(faceGoal()-faces)+" more dial(s)";
        if(balance<needed())return "Make "+(needed()-balance)+" more gears";
        balance-=needed();
        sent=GEARS[level];
        complete=true;
        return null;
    }
    void next(){
        if(!complete || level==4)return;
        level++;
        sent=springs=faces=strokes=perfect=0;
        complete=false;
        elapsed=0;
    }
}
