package com.ksu.phonegames.game42;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import static com.ksu.phonegames.game42.Observation.*;

/** Re-label actual local decisions through the same teacher, no world reconstruction. */
final class Lesson {
    public static void main(String[] args)throws IOException{
        Path dir=Paths.get(args[0]);
        Path file=Paths.get(args[1]);
        if(args.length>2){
            City c=new City(PolicyBank.read(Files.readAllBytes(dir.resolve("city.nn"))),66666);
            c.role(-1);
            while(c.tick<560)c.step();
            Files.writeString(file,c.policies.lesson(49));
        }
        List<String> lines=Files.readAllLines(file);
        if(lines.size()<2||lines.size()>33)throw new IOException("Need 1-32 decisions");
        ByteBuffer rows=ByteBuffer.allocate((lines.size()-1)*248).order(ByteOrder.LITTLE_ENDIAN);
        for(int k=1;k<lines.size();k++){
            String[] fields=lines.get(k).split("\t");
            if(fields.length!=WIDTH+2)throw new IOException("Width");
            Observation o=new Observation();
            int active=0;
            for(int i=0;i<WIDTH;i++){
                float x=Float.parseFloat(fields[i+2]);
                if(!(Math.abs(x)<=1))throw new IOException("Range");
                if(i>=SCALE.length&&x!=0&&x!=1)throw new IOException("Mask");
                if(i>=2*SCALE.length&&i<2*SCALE.length+6&&x!=0){
                    o.role=i-2*SCALE.length;active++;
                }
                o.x[i]=x;rows.putFloat(x);
            }
            if(active!=1||o.role==VEHICLE)throw new IOException("Role");
            float[] y=new float[15];PolicyBank.teach(o,y);
            for(float score:y)rows.putFloat(score);
        }
        Files.write(dir.resolve("lesson.bin"),rows.array());
    }
}
