package com.ksu.phonegames.island_tactics;
import java.io.*;
import java.util.*;

public class RaceTest {
    static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    static Race copy(Race r){
        Race s=new Race(r.stage,r.mode);
        s.turn=r.turn;s.side=r.side;s.units=r.units.clone();s.ready=r.ready;
        System.arraycopy(r.history,0,s.history,0,49);
        return s;
    }
    static int[] independent(Race r,int scout){
        int[] dist=new int[36];
        Arrays.fill(dist,99);
        int origin=r.units[scout];
        dist[origin]=0;
        for(int n=0;n<2;n++)for(int i=0;i<36;i++){
            if(dist[i]>=2||i==r.board().home[1-r.side])continue;
            for(int j=0;j<36;j++)if(Math.abs(i%6-j%6)+Math.abs(i/6-j/6)==1 &&
                r.board().cost[j]>0 && r.at(j)<0 && j!=r.board().home[r.side] &&
                (r.armed(r.side)||j!=r.board().home[1-r.side]))
                dist[j]=Math.min(dist[j],dist[i]+r.board().cost[j]);
        }
        for(int i=0;i<36;i++)if(dist[i]>2)dist[i]=0;
        return dist;
    }
    static String find(int stage,int goal){
        Race start=new Race(stage,Race.SOLO);
        ArrayDeque<Race> todo=new ArrayDeque<>();
        Map<Integer,String> paths=new HashMap<>();
        todo.add(start);
        paths.put(start.pack(),"");
        Race.Reach reach=new Race.Reach();
        while(!todo.isEmpty()){
            Race r=todo.remove();
            String route=paths.get(r.pack());
            for(int k=0;k<2;k++){
                r.moves(k,reach);
                for(int t=0;t<36;t++)if(reach.cost[t]>0){
                    Race s=copy(r);
                    check(s.move(k,t),"reachable");
                    String step=route+r.units[k]+"-"+t+" ";
                    if(s.bot())check(s.botMove(),"bot");
                    if(s.outcome==goal)return step;
                    if(s.outcome==Race.PLAY&&!paths.containsKey(s.pack())){
                        paths.put(s.pack(),step);
                        todo.add(s);
                    }
                }
            }
        }
        return null;
    }
    static void randomMoves(int stage)throws Exception{
        Random rng=new Random(stage);
        Race.Reach r=new Race.Reach();
        for(int n=0;n<80;n++){
            Race g=new Race(stage,n%3);
            while(g.outcome==Race.PLAY){
                int[] options=new int[72];
                int count=0;
                for(int j=0;j<4;j++){
                    g.moves(j,r);
                    check(Arrays.equals(r.cost,j/2==g.side?independent(g,j):new int[36]),"cost");
                    for(int t=0;t<36;t++)if(r.cost[t]>0){
                        options[count++]=36*j+t;
                        int v=r.via[t];
                        if(v>=0)check(g.at(v)<0 && g.board().cost[v]==1 && Race.near(g.units[j],v)&&Race.near(t,v),"via");
                    }
                }
                int choice=options[rng.nextInt(count)];
                check(!g.move(-1,0)&&!g.move(0,36)&&!g.move(1,-1),"invalid tap");
                check(g.bot()?g.botMove():g.move(choice/36,choice%36),"legal step");
                check(g.turn<=48,"limit");
            }
            if(n<3){
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                new ObjectOutputStream(out).writeObject(g);
                Race s=(Race)new ObjectInputStream(new ByteArrayInputStream(out.toByteArray())).readObject();
                check(s.pack()==g.pack()&&s.outcome==g.outcome,"restore");
                if(n==Race.PRACTICE){
                    while(s.undo())check(s.pack()==s.history[s.turn]&&s.side==0,"rewind");
                    check(s.turn==0,"start");
                }
                if(n==Race.LOCAL){
                    s.next();
                    check(s.opener==1&&s.side==1&&s.stage==(stage+1)%6,"rotate");
                }
            }
        }
    }
    public static void main(String[] args)throws Exception{
        for(int i=0;i<6;i++){
            Race.Island b=Race.ISLANDS[i];
            int red=Math.min(b.distance(0,b.spawn[0],false),b.distance(0,b.spawn[1],false));
            int blue=Math.min(b.distance(1,b.spawn[2],false),b.distance(1,b.spawn[3],false));
            check(red==blue && red>=8 && red<100,"cost "+i);
            String win=find(i,0);
            System.out.println(i+" distance "+red+" win "+win);
            check(win!=null,"solo impossible");
            Race replay=new Race(i,Race.SOLO);
            for(String action:win.trim().split(" ")){
                String[] a=action.split("-");
                check(replay.move(replay.at(Integer.parseInt(a[0])),Integer.parseInt(a[1])),"replay");
                if(replay.bot())check(replay.botMove(),"reply");
                System.out.print(action+(replay.outcome==Race.PLAY?" "+replay.from+"-"+replay.to+" ":""));
            }
            System.out.println();
            check(replay.outcome==0,"replay win");
            replay.reset(i,0);
            check(replay.score[0]==0 && replay.score[1]==0,"solo retry");
            randomMoves(i);
        }
        System.out.println("loss "+find(0,1));
        Race cup=new Race(0,Race.LOCAL);
        for(String round:new String[]{
            "7-19 28-21 19-31 21-14 31-33 14-2 33-35",
            "29-17 1-3 17-11 3-4 11-5 4-10 5-3 10-16 3-1 16-22 1-0",
            "25-13 10-22 13-1 22-20 1-3 20-25 3-5"}){
            for(String pair:round.split(" ")){
                String[] p=pair.split("-");
                check(cup.move(cup.at(Integer.parseInt(p[0])),Integer.parseInt(p[1])),"cup "+pair);
            }
            check(cup.outcome==cup.opener,"round");
            cup.next();
        }
        check(cup.finished() && cup.score[0]==2 && cup.score[1]==1,"cup");
        Race g=new Race(0,Race.LOCAL);
        for(int k=0;k<2;k++){
            check(g.move(0,8)&&g.move(2,27)&&g.move(0,7)&&g.move(2,28),"cycle");
        }
        check(g.outcome==Race.DRAW&&!g.move(0,8),"draw");
        System.out.println("All maps, bot, practice, independent movement, restoration and draw tests passed");
    }
}
