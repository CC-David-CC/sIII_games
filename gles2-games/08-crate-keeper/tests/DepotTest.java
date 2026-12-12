package com.ksu.phonegames.crate_keeper;

import java.nio.file.*;

public class DepotTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static Depot room(int i)throws Exception{
        return new Depot(i,Files.readAllBytes(Paths.get("app/src/main/assets/room"+i+".bin")));
    }
    public static void main(String[]args)throws Exception{
        for(int i=0;i<9;i++){
            Depot d=room(i);
            int start=d.keeper;
            while(d.distance()>0){
                int n=d.distance();
                check(d.walk(d.hint()) && d.distance()==n-1);
                check(d.undo() && d.distance()==n);
                check(d.redo() && d.distance()==n-1);
            }
            check(d.moves==d.par && d.placed()==2);
            while(d.undo()){}
            check(d.keeper==start && d.moves==0);
        }
        Depot d=room(0);
        d.walk(1);d.walk(2);
        check(d.placed()==1 && !d.walk(2) && d.moves==2);
        check(d.undo() && d.placed()==0 && d.walk(3) && !d.redo());
        d.walk(2);d.walk(1);d.walk(1);
        check(d.distance()<0 && d.undo() && d.distance()>0);
        check(!d.recover() && d.redo() && d.distance()<0);
        int jam=d.moves;
        check(d.walk(3)&&d.walk(1)&&d.distance()<0);
        check(d.recover() && d.distance()>0 && d.moves==jam-1);
        check(d.redo()&&d.redo()&&d.redo()&&d.distance()<0);
        for(int i=0;i<4096;i++)check(d.walk(i%2==0?3:1));
        int trapped=d.keeper, moves=d.moves;
        check(!d.recover() && d.distance()<0 && d.keeper==trapped && d.moves==moves);
        d=room(0);
        for(int i=0;i<10000;i++)check(d.walk(i%2==0?1:3));
        int count=0;while(d.undo())count++;
        check(count==4095 && d.moves==5905);
        System.out.println("Rooms, optimal routes, push, blocked move, deadlock, undo and redo passed");
    }
}
