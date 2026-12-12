package com.ksu.phonegames.paint_puddle;

import java.util.Arrays;
import java.util.Random;

public final class PuddleTest {
    static void ok(boolean b){if(!b)throw new AssertionError();}
    static void mix(Puddle a,int target,String path,String left){
        if(left.length()>0){
            for(int i=0;i<left.length();i++)mix(a,target,path+left.charAt(i),
                    left.substring(0,i)+left.substring(i+1));
            return;
        }
        a.choose(target);
        ok(!a.pour(-1) && !a.pour(5));
        for(int i=0;i<path.length();i++){
            ok(!a.complete() && a.missing().length()==path.length()-i);
            ok(a.pour(path.charAt(i)-'0'));
        }
        ok(a.won() && !a.pour(1) && a.result()==target && a.color()==Puddle.PAINT[5+target]);
        ok(a.sticker==target+1 && a.paint==target+5 && a.custom==a.paint);
    }
    public static void main(String[] args){
        Puddle a=new Puddle();
        a.cycleStamp();a.cycleStamp();ok(a.sticker==0);
        for(int i=0;i<12;i++){
            a.choose(i);
            for(int j=0;j<Puddle.RECIPE[i].length();j++)ok(a.pour(0));
            ok(a.complete() && !a.won() && a.attempts==1 && (a.solved&(1<<i))==0);
            mix(a,i,"",Puddle.RECIPE[i]);
        }
        ok(a.solved==4095);
        int seen=0;
        for(int i=0;i<13;i++){a.cycleStamp();seen|=1<<a.sticker;}
        ok(seen==8191);
        Puddle b=new Puddle();
        b.recover(11,a.solved,3,15,7,11,"21",3);
        ok(b.attempts==3 && b.pour(0) && b.won() && b.solved==4095);
        b.recover(123,-1,654,-1,555,456,"not a drop",0);
        ok(b.drops.equals("") && b.paint==16);
        Random random=new Random(46);
        Puddle.Sheet page=a.page;
        ok(!page.mark(-1,0,1,2,3,true));
        ok(!page.mark(23,0,1,2,3,false));
        ok(page.mark(33,0,1,2,3,true));
        ok(!page.mark(60,0,1,2,3,false));
        ok(page.undo() && page.size==0 && !page.undo());
        int[] counts=new int[1000];
        for(int i=0;i<counts.length;i++){
            int color=random.nextInt(17),tool=random.nextInt(4),stamp=random.nextInt(13);
            counts[i]=page.size;
            for(int j=0;j<24;j++){
                page.mark(random.nextInt(331),random.nextInt(325),color,tool,stamp,j==0);
            }
        }
        byte[] encoded=page.pack();
        ok(b.page.load(encoded) && b.page.strokes==counts.length && Arrays.equals(encoded,b.page.pack()));
        ok(!b.page.load(Arrays.copyOf(encoded,encoded.length-1)));
        encoded[100]^=1;
        ok(!b.page.load(encoded) && Arrays.equals(page.pack(),b.page.pack()));
        for(int i=counts.length-1;i>=0;i--)ok(b.page.undo() && b.page.size==counts[i]);
        while(page.size<Puddle.Sheet.MAX)ok(page.mark(330,324,3,0,1,true));
        ok(!page.mark(80,80,3,0,1,true) && b.page.load(page.pack()));
        ok(b.page.undo() && b.page.mark(0,0,7,1,0,true));
        System.out.println("12 mixes in all orders, 13 stamps, 1000 undo boundaries and capacity passed");
    }
}
