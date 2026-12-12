package com.ksu.phonegames.sliding_picture;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public class TrayTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        byte[] table=new byte[362880];
        Arrays.fill(table,(byte)-1);
        Queue<int[]> q=new ArrayDeque<>();
        q.add(new int[]{0,1,2,3,4,5,6,7,8});
        table[0]=0;
        int count=0;
        while(!q.isEmpty()){
            int[] a=q.remove();
            int hole=0;
            while(a[hole]!=8)hole++;
            int d=table[Tray.rank(a)];
            count++;
            for(int i=0;i<9;i++)if(Tray.near(hole,i)){
                int[] b=a.clone();Tray.swap(b,hole,i);
                int id=Tray.rank(b);
                if(table[id]<0){
                    table[id]=(byte)(d+1);q.add(b);
                }
            }
        }
        check(count==181440);
        Path p=Paths.get("app/src/main/assets/steps.bin");
        if(args.length==1 && args[0].equals("--generate"))Files.write(p,table);
        check(Arrays.equals(Files.readAllBytes(p),table));
        Random r=new Random(7);
        for(int level=0;level<3;level++)for(int iter=0;iter<1002;iter++){
            int mode=Math.min(iter,2);
            Tray t=new Tray(level,mode,table,r);
            check(t.par==(mode==0?10+8*level:mode==1?1:4+4*level));
            check(!t.slide(t.gap) && !t.slide(-1) && !t.slide(9) && t.moves==0);
            StringBuilder solution=new StringBuilder();
            while(!t.solved()){
                int pos=t.suggest(table);
                check(t.slide(pos) && t.moves<=t.par);
                solution.append(pos);
            }
            check(t.moves==t.par && !t.slide(7));
            if(mode==0)System.out.println(t.par+" moves "+solution);
        }
        System.out.println(count+" states verified");
    }
}
