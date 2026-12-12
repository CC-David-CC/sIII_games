package com.ksu.phonegames.keeper41;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Locale;

/** Host-only reader and trace printer. Every outcome comes from the shipping Loop. */
public final class Replay {
    static String file(String path)throws Exception{
        return Files.readString(Paths.get(path),StandardCharsets.UTF_8);
    }
    static Room room(String id)throws Exception{
        return id.matches("[0-9]+")?Tower.room(Integer.parseInt(id)):Room.parse(file(id));
    }
    static String solution(int floor){
        return String.format(Locale.ROOT,"tests/solutions/%02d.tape",floor);
    }
    static Session read(Room r,String text){
        Session s=new Session(r);
        boolean[] closed=new boolean[4];
        for(String raw:text.split("\n")){
            String line=raw.split("#",2)[0].trim();
            if(line.isEmpty())continue;
            String[] p=line.split("\\s+");
            if(p.length!=3)throw new IllegalArgumentException("Expected slot tick target in "+line);
            int slot=Integer.parseInt(p[0]),tick=Integer.parseInt(p[1]);
            if(slot<0||slot>3||tick<0||tick>Loop.END||closed[slot])
                throw new IllegalArgumentException("Invalid slot, tick or order after cut in "+line);
            Tape t=s.tapes[slot];
            if(t==null){t=s.tapes[slot]=new Tape(r,slot);s.age[s.count++]=slot;}
            int c=-1,job=-1;
            if(p[2].equals("cut")){
                if(slot==0||t.size==0||tick<t.cut)throw new IllegalArgumentException("Invalid cut in "+line);
                t.cut=tick;closed[slot]=true;continue;
            }
            if(!p[2].equals("wait")){
                if(p[2].contains(",")){
                    String[] f=p[2].split(",");
                    int x=Integer.parseInt(f[0]),y=Integer.parseInt(f[1]);
                    if(f.length!=2||x<0||y<0||x>=r.w||y>=r.h)throw new IllegalArgumentException("Outside map "+line);
                    c=r.cell(x,y);
                }else if(p[2].equals("@"))c=r.entry;
                else {
                    Room.Node n=r.nodes[r.index(p[2])];
                    if(n.other>=0||n.kind==Room.RELAY)throw new IllegalArgumentException("Not a station "+p[2]);
                    c=n.cell;
                }
                if(!r.floorCell(c))throw new IllegalArgumentException("Not floor "+line);
                int station=r.at[c];
                if(station>=0&&r.nodes[station].kind==Room.WINCH)job=station;
            }
            if(!t.add(r,tick,c,job))throw new IllegalArgumentException("Invalid order "+line);
        }
        s.world.reset(s.tapes,s.muted);s.start();return s;
    }
    static Session canonical(int floor)throws Exception{
        return read(Tower.room(floor),file(solution(floor)));
    }
    static Loop.Actor actor(Loop w,int slot){
        for(Loop.Actor a:w.actors)if(a.slot==slot)return a;
        throw new AssertionError("Missing actor "+slot);
    }
    static LinkedHashMap<String,String> fields(Loop w){
        LinkedHashMap<String,String> map=new LinkedHashMap<>();
        map.put("room",""+w.room.revision);
        map.put("tick",""+w.tick);
        map.put("won",""+w.won);
        map.put("timeout",""+w.timeout);
        for(int slot=0;slot<4;slot++){
            Loop.Actor a=actor(w,slot);
            String k="keeper"+slot+".";
            map.put(k+"enabled",""+a.enabled);
            map.put(k+"position",""+a.cell);
            map.put(k+"destination",""+a.goal);
            map.put(k+"transit",""+a.to);
            map.put(k+"step",""+a.step);
            map.put(k+"job",""+a.job);
            map.put(k+"blocked",""+a.blocked);
            map.put(k+"mode",""+a.mode);
            map.put(k+"facing",""+a.facing);
            map.put(k+"cursor",""+a.cursor);
        }
        for(int i=0;i<w.power.length;i++){
            String k=w.room.nodes[i].id+".";
            map.put(k+"power",""+w.power[i]);
            map.put(k+"occupied",""+w.occupied[i]);
            map.put(k+"charge",""+w.charge[i]);
            map.put(k+"workers",""+w.workers[i]);
            map.put(k+"clearance",""+w.clearance[i]);
            map.put(k+"remaining",""+w.remaining[i]);
        }
        return map;
    }
    static String difference(Loop a,Loop b){
        var left=fields(a);var right=fields(b);
        for(String key:left.keySet())if(!left.get(key).equals(right.get(key)))
            return "tick "+a.tick+" "+key+" expected "+left.get(key)+" got "+right.get(key);
        return null;
    }
    static String digest(Loop w)throws Exception{
        byte[] hash=MessageDigest.getInstance("SHA-256").digest(fields(w).toString().getBytes(StandardCharsets.UTF_8));
        StringBuilder result=new StringBuilder();
        for(byte b:hash)result.append(String.format(Locale.ROOT,"%02x",b&255));
        return result.toString();
    }
    static String pos(Room r,int cell){return cell<0?"-":r.x(cell)+","+r.y(cell);}
    private static String detail(Loop w,boolean all){
        StringBuilder line=new StringBuilder();
        for(int slot=0;slot<4;slot++){
            Loop.Actor a=actor(w,slot);
            if(!a.enabled)continue;
            line.append("  ").append(slot).append("@").append(pos(w.room,a.cell));
            if(a.step>0){
                line.append("→").append(pos(w.room,a.to));
                if(all)line.append("[").append(a.step).append("/").append(Loop.STEP).append("]");
            }
            if(a.blocked>=0)line.append(" waiting ").append(w.room.nodes[a.blocked].name);
            line.append(" order#").append(a.cursor).append(" ").append(a.job<0?pos(w.room,a.goal):w.room.nodes[a.job].name);
        }
        for(int i=0;i<w.power.length;i++){
            Room.Node n=w.room.nodes[i];
            line.append("  ").append(n.id).append(w.power[i]?"+":"-");
            if(w.workers[i]>0)line.append(" owners:").append(Integer.toBinaryString(w.workers[i]));
            if(w.clearance[i]>0)line.append(" transit:").append(w.clearance[i]);
            if(all&&(n.kind==Room.WINCH||n.kind==Room.RELAY))
                line.append(" ").append(w.charge[i]).append("/").append(n.duration).append(" left:").append(w.remaining[i]);
            if(all&&n.kind==Room.TIDE)line.append(" phase:").append((w.tick+n.phase)%n.period);
        }
        return line.toString();
    }
    static void fixture()throws Exception{
        Room r=room("tests/fixtures/west-window.room");
        Session s=read(r,file("tests/fixtures/west-window.tape"));
        while(!s.world.won&&!s.world.timeout){
            s.advance();
            if(s.world.tick==60&&s.world.actors[1].blocked!=r.index("J"))throw new AssertionError("Fixture gate");
        }
        if(!s.world.won||s.world.tick!=158||!s.world.occupied[r.index("M")])throw new AssertionError("Fixture at "+s.world.tick);
    }
    public static void main(String[] args)throws Exception{
        if(args.length==0){fixture();return;}
        var options=Arrays.asList(args);
        boolean quiet=options.contains("--quiet"),all=options.contains("--all");
        if(args[0].equals("suite")){
            for(int i=1;i<=12;i++){
                Session s=canonical(i);
                while(!s.world.won&&!s.world.timeout)s.advance();
                if(!s.world.won)throw new AssertionError("Failed floor "+i);
                if(!quiet)System.out.println(i+" "+s.room.title+" tick="+s.world.tick+" sha256="+digest(s.world));
            }
            fixture();return;
        }
        if(args.length<2)throw new IllegalArgumentException("ROOM_NUMBER|ROOM_FILE TAPE [--compare OTHER_TAPE] [--all] [--quiet]");
        Room r=room(args[0]);
        Session s=read(r,file(args[1]));
        int c=options.indexOf("--compare");
        Session other=c>=0?read(r,file(args[c+1])):null;
        String previous=null;
        while(true){
            if(!quiet){
                String line=detail(s.world,all);
                if(all||!line.equals(previous))System.out.println(s.world.tick+line);
                previous=line;
            }
            if(other!=null){
                String diff=difference(s.world,other.world);
                if(diff!=null){System.out.println("First divergence "+diff);other=null;}
            }
            if(s.world.won||s.world.timeout)break;
            s.advance();if(other!=null)other.advance();
        }
        if(other!=null&&!quiet)System.out.println("No divergence");
        if(!quiet)System.out.println((s.world.won?"Win":"Timeout")+" tick="+s.world.tick+" sha256="+digest(s.world));
    }
}
