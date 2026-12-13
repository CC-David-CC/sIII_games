package com.ksu.cartridge;

import java.io.*;
import java.util.*;

public final class Saves {
    private static void reject(byte[] data,String game,String kind) throws IOException {
        try {
            Save.read(new ByteArrayInputStream(data),game,kind);
            throw new AssertionError("Unexpected acceptance");
        } catch(IOException expected) { }
    }
    public static void main(String[] args) throws IOException {
        Random r=new Random(782);
        for(String kind:new String[]{Save.RAM,Save.AUTO,Save.SLOT}) {
            byte[] data=new byte[84000];
            r.nextBytes(data);
            String game=Save.digest(data);
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            Save.write(out,game,kind,data);
            byte[] encoded=out.toByteArray();
            if(!Arrays.equals(data,Save.read(new ByteArrayInputStream(encoded),game,kind)))
                throw new AssertionError();
            reject(encoded,"different game",kind);
            reject(encoded,game,"wrong slot");
            reject(Arrays.copyOf(encoded,encoded.length+1),game,kind);
            for(int i:new int[]{0,1,10,100,encoded.length-1}) {
                reject(Arrays.copyOf(encoded,i),game,kind);
                byte[] damaged=encoded.clone();
                damaged[i]^=1;
                reject(damaged,game,kind);
            }
        }
        System.out.println("PASS all 3 save formats, wrong game, wrong slot, trailing bytes, corruption and truncation");
    }
}
