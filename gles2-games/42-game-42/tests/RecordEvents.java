package com.ksu.phonegames.game42;

import java.io.*;
import java.util.Locale;
import static java.lang.Math.*;

/** Regenerate clean reference drives through the same inputs and gates as the APK. */
public final class RecordEvents {
    static Tape record(int id,int model,PrintWriter log){
        Drive d=new Drive();
        d.event(id,model,false);
        Pilot p=Pilot.event(id,model);
        Tape tape=new Tape(d);
        double top=0;
        int contacts=0;
        while(!d.race.done&&tape.duration<120*60){
            Controls c=p.command(d);
            tape.add(d,c);
            d.advance(c);
            contacts+=d.player.contacts;
            top=max(top,d.player.speed());
        }
        if(!d.race.done || d.race.practice || d.race.penalty!=0 || contacts!=0)
            throw new AssertionError("model "+model+" event "+id+" gate "+d.race.index+
                " contacts "+contacts+" at "+d.player.x+","+d.player.z+" mark "+d.race.penalty);
        if(log!=null)log.printf(Locale.ROOT,"%d,%d,%d,%.3f,%d,%d,%d,%.3f,%d,%d%n",
            id,model,d.race.total(),d.race.total()/60.,d.race.index,contacts,tape.keys.size(),
            top,d.race.outbound,d.race.inbound);
        return tape;
    }
    public static void main(String[] args)throws Exception{
        File dir=args.length==0?null:new File(args[0]);
        if(dir!=null&&!dir.isDirectory()&&!dir.mkdirs())throw new IOException(dir.toString());
        PrintWriter log=dir==null?null:new PrintWriter(new File(dir,"reference.csv"),"UTF-8");
        if(log!=null)log.println("event,model,ticks,seconds,gates,contact_ticks,input_keys,peak_mps,outbound,inbound");
        try {
            for(int m=0;m<3;m++)for(int id=1;id<=6;id++){
                Tape t=record(id,m,log);
                if(dir!=null)t.save(new File(dir,"e"+id+"m"+m+".g42"));
                Drive replay=new Drive();
                t.init(replay);
                Controls c=new Controls();
                for(int i=0;i<t.duration;i++){t.read(replay,i,c);replay.advance(c);}
                if(t.firstMismatch>=0 || !replay.race.done || replay.race.total()!=t.duration)
                    throw new AssertionError("Replay "+id+"/"+m+" diverged at "+t.firstMismatch);
            }
        }finally{if(log!=null)log.close();}
        System.out.println("18 clean event runs and input replays passed (host)");
    }
}
