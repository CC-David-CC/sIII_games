package com.ksu.phonegames.game42;

import java.io.*;
import java.util.Arrays;

/** One replacement by rename at a shift boundary commits both generations together. */
public final class PolicyStore {
    private final File pair,temporary,incoming;
    private byte[] current,previous;
    private PolicyBank active;
    private String status="Factory policies";
    private static final int N=PolicyBank.BYTES;
    private static byte[] read(File f,int size)throws IOException{
        if(f.length()!=size)throw new IOException("Wrong length");
        byte[] b=new byte[size];
        try(DataInputStream in=new DataInputStream(new FileInputStream(f))){
            in.readFully(b);
            if(in.read()!=-1)throw new IOException("Changed while loading");
        }
        return b;
    }
    public PolicyStore(File directory,byte[] apk){
        pair=new File(directory,"policies.pair");
        temporary=new File(directory,"policies.tmp");
        incoming=new File(directory,"update.nn");
        active=PolicyBank.read(apk);
        current=apk;
        if(pair.exists())try{
            byte[] bytes=read(pair,2*N);
            byte[] last=Arrays.copyOfRange(bytes,N,2*N);
            PolicyBank.read(last);
            try{
                byte[] next=Arrays.copyOf(bytes,N);
                active=PolicyBank.read(next);
                current=next;
                previous=last;
                status="Saved policies";
            }catch(IllegalArgumentException bad){
                active=PolicyBank.read(last);
                current=last;
                status="Recovered previous policies";
            }
        }catch(IOException|IllegalArgumentException bad){status="Damaged save, factory policies";}
    }
    /** Current generation followed by the optional rollback generation, both self-validating. */
    public byte[] checkpoint(){
        byte[] pair=Arrays.copyOf(current,previous==null?N:2*N);
        if(previous!=null)System.arraycopy(previous,0,pair,N,N);
        return pair;
    }
    /** SQLite is authoritative if the file swap and the next checkpoint were interrupted.
     * Decode both generations before changing either field. */
    public void resume(int expected,byte[] pair){
        if(pair==null){
            // Legacy saves have only the external pair and a generation number.
            if(expected>0 && expected!=active.generation() && previous!=null){
                PolicyBank old=PolicyBank.read(previous);
                if(old.generation()==expected){
                    byte[] next=current;
                    current=previous;
                    previous=next;
                    active=old;
                    status="Recovered legacy generation "+expected;
                }
            }
            return;
        }
        if(pair.length!=N && pair.length!=2*N)throw new IllegalArgumentException("Policy pair length");
        byte[] first=Arrays.copyOf(pair,N);
        byte[] last=pair.length==N?null:Arrays.copyOfRange(pair,N,2*N);
        PolicyBank bank=PolicyBank.read(first);
        if(bank.generation()!=expected)throw new IllegalArgumentException("Policy mismatch");
        if(last!=null)PolicyBank.read(last);
        boolean changed=!Arrays.equals(current,first)||!Arrays.equals(previous,last);
        active=bank;
        current=first;
        previous=last;
        if(changed)status="Recovered checkpoint generation "+expected;
    }

    public String status(){return status;}
    public PolicyBank current(){return active;}
    private void commit(byte[] b,boolean update)throws IOException{
        PolicyBank bank=PolicyBank.read(b);
        if(update && bank.generation()<=active.generation())throw new IOException("Old lesson");
        try(FileOutputStream out=new FileOutputStream(temporary)){
            out.write(b);
            out.write(current);
            out.getFD().sync();
        }
        if(!temporary.renameTo(pair))throw new IOException("Cannot commit policies");
        previous=current;
        current=b;
        active=bank;
        status="Active generation "+bank.generation();
    }
    public PolicyBank adopt(){
        if(!incoming.exists())status="No update.nn";
        else try{
            commit(read(incoming,N),true);
            incoming.delete();
        }catch(IOException|IllegalArgumentException e){status="Update rejected: "+e.getMessage();}
        return active;
    }
    public PolicyBank rollback(){
        if(previous==null)status="No previous policies";
        else try{commit(previous,false);}
        catch(IOException|IllegalArgumentException e){status="Rollback failed";}
        return active;
    }
}
