package com.ksu.phonegames.keeper41;

import java.security.MessageDigest;
import java.util.Arrays;

public final class Discovery {
    static void advance(Session s,int target){
        while(s.world.tick<target&&!s.world.won)s.advance();
    }
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        Session s=new Session(2);
        Room r=s.room;
        int w=r.index("W"),sh=r.index("S");
        check(s.order(r.nodes[w].cell));
        advance(s,90);
        check(s.world.actors[0].blocked==sh&&s.world.actors[0].cell==r.cell(4,2));
        check(s.keep()==1);
        byte[] data=s.tapes[1].bytes();
        StringBuilder hash=new StringBuilder();
        for(byte b:MessageDigest.getInstance("SHA-256").digest(data))hash.append(String.format("%02x",b&255));
        System.out.println("W at tick 0, cut at tick 90, SHA-256 "+hash);
        for(int support:new int[]{0,90,-1}){
            s.retry();s.start();
            int waited=0,first=-1;
            while(s.world.tick<900&&!s.world.won){
                if(s.world.tick==support)s.order(r.cell(1,3));
                if(first>=0&&s.world.tick==first+12)s.order(r.exit);
                s.advance();
                if(s.world.actors[1].blocked==sh)waited++;
                if(s.world.occupied[w]&&first<0)first=s.world.tick;
            }
            System.out.println("Plate order "+support+", blocked ticks "+waited+", winch first worked "+first+
                ", live win "+s.world.won+" at "+s.world.tick);
            check(Arrays.equals(data,s.tapes[1].bytes()));
            if(support==0)check(waited==0&&first==72&&s.world.tick==144);
            if(support==90)check(waited==66&&first==138&&s.world.tick==210);
            if(support<0)check(waited==864&&first==-1&&s.world.timeout&&s.world.actors[1].blocked==sh);
            check(s.world.won==(support>=0)&&s.world.occupied[w]==s.world.won&&s.world.power[w]==s.world.won);
            check(!s.world.power[sh]);
        }
    }
}
