package com.ksu.phonegames.sudoku;

import java.util.*;
import java.io.*;

/** Recreate the bundled puzzles off-device with seed 51. */
public final class MakeBook {
    private static final Random rng = new Random(51);
    private static int[] shuffle(int n) {
        int[] values = new int[n];
        for(int i=0;i<n;i++) {
            int j = rng.nextInt(i+1);
            values[i]=values[j];
            values[j]=i;
        }
        return values;
    }
    private static int[] order(int n, int span) {
        int[] result = new int[n];
        int p=0;
        for (int g : shuffle(n/span)) for(int j : shuffle(span)) result[p++] = span*g+j;
        return result;
    }
    private static String grid(int n, int[] a) {
        StringBuilder s = new StringBuilder();
        for(int d : a) s.append(d < 0 ? '.' : Puzzle.SYMBOLS.charAt(d));
        return s.toString();
    }
    private static String generate(int id) {
        int n = Puzzle.sizeFor(id), h = (n==16 ? 4 : 2), w=n/h;
        int tier = id / Puzzle.PER_LEVEL % 3;
        int[] digits=shuffle(n), row=order(n,h), col=order(n,w);
        int[] a = new int[n*n];
        for (int i=0;i<a.length;i++) {
            int r=row[i/n], c=col[i%n];
            a[i]=digits[(r*w+r/h+c)%n];
        }
        // Swap balanced 2-by-2 rectangles to break up regular cyclic patterns.
        for(int k=0;k<4*n*n*n;k++){
            int r=rng.nextInt(n), s=rng.nextInt(n), c=rng.nextInt(n), d=rng.nextInt(n);
            if(r==s || c==d || (r/h!=s/h && c/w!=d/w))continue;
            int x=r*n+c,y=r*n+d,z=s*n+c,t=s*n+d;
            if(a[x]==a[t] && a[y]==a[z]){
                int tmp=a[x];a[x]=a[t]=a[y];a[y]=a[z]=tmp;
            }
        }
        Puzzle base = new Puzzle(id,grid(n,a));
        int target = new int[][]{{12,18,23},{33,48,59},{83,116,146}}[id/90][tier];
        int removed=0, hidden=0;
        for(int i:shuffle(n*n)){
            int old=a[i];
            a[i]=-1;
            int[] tryGrid=a.clone();
            int count=0,forced=0;
            while(count<=removed) {
                Puzzle.Step step=base.step(tryGrid);
                if(step==null)break;
                if(!step.reason.equals("cell"))forced++;
                tryGrid[step.cell]=step.digit;
                count++;
            }
            if(count!=removed+1) a[i]=old;
            else {
                hidden=forced;
                if(++removed==target)break;
            }
        }
        if(removed<target-1 || (tier==2 && hidden==0))return null;
        return grid(n,a);
    }
    public static void main(String[] args) throws Exception {
        try(PrintWriter out=new PrintWriter(args[0],"UTF-8")) {
            Set<String> used=new HashSet<>();
            for(int id=0;id<Puzzle.COUNT;id++){
                for(int k=0;;k++) {
                    if(k==500)throw new IllegalStateException("generation failed "+id);
                    String s=generate(id);
                    if(s!=null && used.add(s)) {
                        new Puzzle(id,s);
                        out.println(s);
                        break;
                    }
                }
                if(id%30==29)System.out.println(id+1);
            }
        }
    }
}
