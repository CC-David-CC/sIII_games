package com.ksu.phonegames.gem_swap;

import java.util.*;
import java.io.*;

public class MineTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static void move(Mine m,int key){
        check(m.request(key/36,key%36));
        for(int k=0;k<2000 && m.stage>0 && m.stage<Mine.WON;k++)m.tick(.016);
        check(m.stage==Mine.READY || m.stage>=Mine.WON);
        check(m.matches(true)==0 && m.recommend()>=0);
    }
    static int randomMove(Mine m, Random rng){
        int key=-1,n=0;
        for(int i=0;i<36;i++)for(int j=i+1;j<=i+6;j+=5)if(Mine.neighbors(i,j)){
            int a=m.cells[i],b=m.cells[j];
            m.cells[i]=b;m.cells[j]=a;
            if(m.matches(false)!=0 && rng.nextInt(++n)==0)key=i*36+j;
            m.cells[i]=a;m.cells[j]=b;
        }
        return key;
    }
    static String play(int level,double noise,int seed){
        Mine m=new Mine(level,false);
        Random r=new Random(seed);
        String path="";
        check(m.matches(false)==0);
        while(m.stage==Mine.READY){
            int k=level==0 && m.moves==0?13*36+14:r.nextDouble()<noise?randomMove(m,r):m.recommend();
            move(m,k);path+=k/36+"-"+k%36+" ";
            check(m.moves<=Mine.BUDGET[level]);
        }
        return (m.stage==Mine.WON?"W ":"L ")+path;
    }
    public static void main(String[] args)throws Exception{
        check(Mine.cell(20,154)==-1 && Mine.cell(18,155)==0 && Mine.cell(342,479)==-1);
        check(!Mine.neighbors(5,6) && !Mine.neighbors(0,7));
        Mine m=new Mine(0,false);
        int[] opening=m.cells.clone();
        move(m,1);
        check(m.moves==0 && Arrays.equals(m.cells,opening));
        check(m.request(13,14) && !m.request(1,2));
        m.tick(.14);
        check(m.stage==Mine.SPARK && !m.request(1,2));
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        new ObjectOutputStream(bytes).writeObject(m);
        Mine restored=(Mine)new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray())).readObject();
        while(m.stage!=Mine.READY)m.tick(.016);
        while(restored.stage!=Mine.READY)restored.tick(.05);
        check(m.moves==1 && m.chain==2 && m.removed==6 && Arrays.equals(m.cells,restored.cells));
        Mine dead=new Mine(7,false);
        for(int i=0;i<36;i++)dead.cells[i]=(i/6+i%6)%3;
        check(dead.recommend()<0 && dead.matches(false)==0);
        dead.stage=Mine.DROP;
        dead.tick(.3);
        check(dead.stage==Mine.DEAL && dead.matches(false)==0 && dead.recommend()>=0 && dead.moves==0);
        for(int i=0;i<36;i++)dead.cells[i]=(i/6+i%6)%3;
        for(int i:new int[]{8,13,14,15,20})dead.cells[i]=4;
        check(Long.bitCount(dead.matches(true))==5);
        dead.cells[12]=4;
        check(Long.bitCount(dead.matches(true))==11);
        String defeat=play(1,1,0);
        check(defeat.startsWith("L"));
        Mine guided=new Mine(1,true);
        Random random=new Random(0);
        for(int j=0;j<12;j++){random.nextDouble();move(guided,randomMove(guided,random));}
        check(guided.stage==Mine.READY);
        for(int i=0;i<8;i++){
            check(play(i,0,0).startsWith("W"));
            int count=0;
            String loss="";
            for(int j=0;j<100;j++)if(play(i,.4,j).startsWith("W"))count++;
            for(int j=0;j<100;j++){
                String trial=play(i,1,j);
                if(trial.startsWith("L")){loss=trial;break;}
            }
            System.out.println(i+" "+play(i,0,0)+"  "+count+"%   "+loss);
        }
    }
}
