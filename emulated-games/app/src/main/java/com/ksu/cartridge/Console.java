// SPDX-License-Identifier: GPL-2.0-only
package com.ksu.cartridge;

import android.content.Context;
import java.nio.ByteBuffer;
import java.io.*;
import java.security.*;

final class Console {
    static final boolean ACTIVE = !BuildConfig.SYSTEM.equals("GB");
    static final int CAPACITY = ACTIVE ? 512*512*2 : 160*144*2;
    static { if (ACTIVE) System.loadLibrary("cartridge"); }
    static native long boot(String path, ByteBuffer pixels, boolean pal, boolean pointer);
    static native long frame(int controls, short[] audio, int x, int y, boolean down);
    static native int ramBytes();

    // gpSP reads by filename. Stream to verified private storage to avoid a ROM-sized Java buffer.
    static String file(Context app) throws IOException {
        String name = "game." + (BuildConfig.SYSTEM.equals("SNES") ? "sfc" :
            BuildConfig.SYSTEM.equals("NES") ? "nes" : "gba");
        File dir=app.getNoBackupFilesDir(), target=new File(dir,name);
        if(target.isFile() && checked(new FileInputStream(target),null))return target.getPath();
        File temp=new File(dir,name+".part");
        if(!checked(app.getAssets().open(name),temp) || !temp.renameTo(target)) {
            temp.delete();
            throw new IOException("Invalid game data");
        }
        return target.getPath();
    }
    private static boolean checked(InputStream stream,File dest) throws IOException {
        try(InputStream input=stream; FileOutputStream out=dest==null?null:new FileOutputStream(dest)){
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            byte[] bytes=new byte[65536];
            for(int n;(n=input.read(bytes))!=-1;){
                digest.update(bytes,0,n);
                if(out!=null) out.write(bytes,0,n);
            }
            if(out!=null)out.getFD().sync();
            return Save.hex(digest.digest()).equals(BuildConfig.ROM_SHA);
        } catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
}
