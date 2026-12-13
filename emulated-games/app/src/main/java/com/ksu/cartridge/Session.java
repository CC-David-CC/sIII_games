// SPDX-License-Identifier: GPL-2.0-only
package com.ksu.cartridge;

import android.content.Context;
import android.media.*;
import android.os.*;
import android.util.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

// Serialize all calls, including activity recreation and the last write on backgrounding.
final class Session implements Runnable {
    // The Super FX title has longer bursts of CPU work than the other SNES apps.
    private static final boolean SUPER_FX = "yoshi".equals(BuildConfig.FLAVOR);
    private static final Handler worker;
    static {
        HandlerThread thread = new HandlerThread("Cartridge", SUPER_FX ? android.os.Process.THREAD_PRIORITY_DISPLAY : android.os.Process.THREAD_PRIORITY_DEFAULT);
        thread.start();
        worker = new Handler(thread.getLooper());
    }
    private long period = Math.round(70224.0 / 4194304 * 1e9);
    private static final String TAG = "Pocket";
    private final Deck deck;
    private final Context app;
    private final ByteBuffer pixels = ByteBuffer.allocateDirect(Console.CAPACITY);
    private final short[] pcm = new short[8192];
    private final AtomicInteger pressed = new AtomicInteger();
    private volatile int held;
    private int previous;
    private volatile int pointerX, pointerY;
    private final AtomicInteger tap = new AtomicInteger();
    private volatile boolean touching;
    private int touchTicks;
    private int width=160, height=144;
    volatile boolean battery=BuildConfig.BATTERY;
    void point(int x,int y,boolean down){
        if(down) {
            pointerX=x;pointerY=y;
            if(!touching)tap.set(1);
        }
        touching=down;
    }
    private final int[] stretch = new int[12];
    private long due, lastWrite, window;
    private int rate, frames, samples, peak, written, changes, frameHash;
    private boolean open, running, audioFailed;
    private byte[] lastRam;
    private AudioTrack audio;
    volatile boolean muted, fast, hasBookmark;
    private volatile boolean foreground;

    Session(Deck view) {
        deck = view;
        app = view.getContext().getApplicationContext();
        muted = app.getSharedPreferences("controls",0).getBoolean("muted",false);
        worker.post(this::start);
    }

    private void start() {
        try {
            if (Console.ACTIVE) {
                long config=Console.boot(Console.file(app),pixels,BuildConfig.PAL,BuildConfig.PROFILE.equals("point"));
                rate=(int)(config>>>32);
                period=(int)config;
                battery=rate>0 && Console.ramBytes()>0;
                width=height=0;
            } else try (InputStream in = app.getAssets().open("game.gbc")) {
                byte[] rom = new byte[in.available()];
                new DataInputStream(in).readFully(rom);
                if (!Save.digest(rom).equals(BuildConfig.ROM_SHA)) throw new IOException("Cartridge");
                rate = Core.boot(rom, pixels);
            }
            if (rate <= 0) throw new IOException("Core");
            open = true;
            hasBookmark = read(Save.SLOT) != null;
            boolean resumed = restore(Save.AUTO, false);
            boolean fromRam = !resumed && battery && restore(Save.RAM, true);
            if (BuildConfig.TOUR) Log.i(TAG, "boot " + BuildConfig.FLAVOR + " rate=" + rate +
                " resume=" + resumed + " battery=" + fromRam + " ramBytes=" + (battery ? Core.snapshot(true).length : 0) + " period=" + period);
        } catch (IOException | RuntimeException | LinkageError e) {
            Log.e(TAG, "Startup failed", e);
            deck.error("Could not start. Reinstall this game.");
        }
    }

    private AtomicFile file(String key) { return new AtomicFile(new File(app.getFilesDir(), key)); }
    private byte[] read(String key) {
        try (FileInputStream f = file(key).openRead()) {
            return Save.read(f, BuildConfig.ROM_SHA, key);
        } catch (FileNotFoundException absent) {
            return null;
        } catch (IOException e) {
            deck.notice("Can't read " + key + ". Trying the previous game save.");
            return null;
        }
    }

    private boolean write(String key, byte[] data) {
        AtomicFile dest = file(key);
        FileOutputStream stream = null;
        try {
            stream = dest.startWrite();
            Save.write(stream, BuildConfig.ROM_SHA, key, data);
            stream.getFD().sync();
            dest.finishWrite(stream);
            return true;
        } catch (IOException e) {
            if (stream != null) dest.failWrite(stream);
            Log.e(TAG, "Save failed", e);
            deck.notice("Save failed. Check free space.");
            return false;
        }
    }

    private boolean restore(String key, boolean ram) {
        byte[] raw = read(key);
        if (raw == null) return false;
        if (Core.restore(raw,ram)) return true;
        deck.notice("Incompatible " + key);
        return false;
    }

    private void save() {
        if (!open) return;
        if (battery) {
            byte[] ram = Core.snapshot(true);
            if (ram != null && !Arrays.equals(lastRam,ram) && write(Save.RAM,ram)) lastRam = ram;
        }
        write(Save.AUTO,Core.snapshot(false));
        lastWrite = System.nanoTime();
    }

    void bookmark() {
        worker.post(() -> {
            if (open && write(Save.SLOT,Core.snapshot(false))) {
                if(BuildConfig.TOUR) Log.i(TAG, BuildConfig.FLAVOR+" saved bookmark");
                hasBookmark = true;
                deck.notice("Bookmark saved");
                deck.postInvalidate();
            }
        });
    }

    void rewind(boolean restart) {
        worker.post(() -> {
            if (!open) return;
            if (restart) {
                // This core's reset keeps SRAM but reinitializes the RTC epoch.
                // Snapshot both first, then restore before the first boot instruction.
                byte[] cartridge = battery ? Core.snapshot(true) : null;
                if (battery && cartridge == null) { deck.notice("Could not restart safely"); return; }
                Core.reset();
                if (cartridge != null && !Core.restore(cartridge,true)) {
                    deck.error("Could not restore the cartridge. Reopen.");
                    return;
                }
            } else if (!restore(Save.SLOT,false)) {
                deck.notice("Could not load bookmark");
                return;
            }
            save();
            if(BuildConfig.TOUR) Log.i(TAG,BuildConfig.FLAVOR+(restart?" restarted":" loaded bookmark"));
            deck.post(deck::resumePlay);
        });
    }

    void buttons(int state) {
        int down = state & ~held;
        held = state;
        if (down != 0) {
            int old;
            do { old = pressed.get(); } while (!pressed.compareAndSet(old, old | down));
        }
    }

    // A short tap may fall entirely between two 60 Hz polls.
    private int poll() {
        int fresh = pressed.getAndSet(0);
        int keys = held;
        if ((fresh & 240) != 0) Arrays.fill(stretch, 4,8,0);
        for (int k=0;k<stretch.length;k++) {
            if ((fresh & (1<<k)) != 0) stretch[k] = 3;
            if (stretch[k] > 0) { --stretch[k]; keys |= 1<<k; }
        }
        return keys;
    }

    void play() {
        foreground = true;
        worker.post(() -> {
            if (!open || running || !foreground) return;
            due = window = lastWrite = System.nanoTime();
            changes = frames = samples = peak = 0;
            running = true;
            run();
        });
    }

    void suspend(boolean wait) {
        foreground = false;
        held = 0;
        pressed.set(0);
        touching=false;tap.set(0);
        CountDownLatch done = new CountDownLatch(1);
        worker.post(() -> {
            worker.removeCallbacks(this);
            Arrays.fill(stretch,0);
            touchTicks=0;
            if (running) {
                running = false;
                silence();
                save();
            }
            done.countDown();
        });
        if (wait) {
            try { done.await(900, TimeUnit.MILLISECONDS); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
    }

    void close() {
        worker.post(() -> {
            if (open) { Core.close(); open = false; }
        });
    }

    private void silence() {
        if (audio != null) {
            audio.pause();
            audio.flush();
            audio.release();
            audio = null;
        }
    }

    private void sound(int n) {
        if (muted || fast || audioFailed) { silence(); return; }
        if (n == 0) return;
        try {
            if (audio == null) {
                int channels = AudioFormat.CHANNEL_OUT_STEREO, encoding = AudioFormat.ENCODING_PCM_16BIT;
                // Allow the Super FX mixer more headroom without delaying controller polling.
                // The other SNES games use the original 4096-frame buffer.
                // On the S III, 4645-frame tracks repeatedly starved on startup.
                boolean scaled = Console.ACTIVE && !Deck.SNES;
                int min = AudioTrack.getMinBufferSize(rate,channels,encoding);
                audio = new AudioTrack(AudioManager.STREAM_MUSIC,rate,channels,encoding,
                        Math.max(scaled ? 4*(rate*145/1000) : SUPER_FX ? 24576 : 16384,min),AudioTrack.MODE_STREAM);
                // Prime the stream before starting the mixer. One frame at a time
                // from an empty track can underrun even at the correct average rate.
                short[] lead = new short[scaled ? 2*(rate/10) : SUPER_FX ? 8600 : 5520];
                written = audio.write(lead,0,lead.length,AudioTrack.WRITE_NON_BLOCKING)/2;
                audio.play();
            }
            int received = audio.write(pcm,0,n);
            if (received < 0) throw new IllegalStateException("Audio output");
            written += received/2;
            // Recover lost lead after a long Android scheduling gap. Never sleep
            // on a nearly empty stream. Subtraction tolerates head wraparound.
            if (written - audio.getPlaybackHeadPosition() < (Console.ACTIVE && !Deck.SNES ? rate*7/100 : SUPER_FX ? 3700 : 2350))
                due = System.nanoTime() - period;
        } catch (RuntimeException e) {
            if (audio != null) audio.release();
            audio = null;
            if(BuildConfig.TOUR)Log.e(TAG,BuildConfig.FLAVOR+" audio setup",e);
            audioFailed = true;
            deck.notice("Sound unavailable");
        }
    }

    @Override public void run() {
        if (!foreground || !running || !open) return;
        int speed = fast ? 2 : 1;
        for (int i=0; i<speed; i++) {
            int controls = poll();
            if (BuildConfig.TOUR && controls != previous) {
                Log.i(TAG,BuildConfig.FLAVOR + " pad=" + controls);
                previous=controls;
            }
            int count;
            if (Console.ACTIVE) {
                if(tap.getAndSet(0)!=0) {
                    touchTicks=4;
                    if(BuildConfig.TOUR) Log.i(TAG, BuildConfig.FLAVOR+" point="+pointerX+","+pointerY);
                }
                long result=Console.frame(controls,pcm,pointerX,pointerY,touching || touchTicks>0);
                if(touchTicks>0)touchTicks--;
                count=result<0?-1:(int)(result&65535);
                width=(int)(result>>>32);
                height=(int)(result>>>16)&65535;
            } else count=Core.frame(controls,pcm);
            if (count < 0) {
                silence();
                running = false;
                deck.error("Emulator stopped. Reopen to recover.");
                return;
            }
            if (BuildConfig.TOUR) {
                if (Console.ACTIVE && width>0 && height>0) {
                    int fingerprint=123;
                    for (int offset=0;offset<width*height*2;offset+=367)
                        fingerprint=31*fingerprint+pixels.get(offset);
                    if(fingerprint!=frameHash)changes++;
                    frameHash=fingerprint;
                }
                samples += count;
                for (int j=0;j<count;j++) peak = Math.max(peak, Math.abs(pcm[j]));
            }
            sound(count);
        }
        if ((Console.ACTIVE || Core.changed()) && width>0 && height>0) deck.publish(pixels,width,height);
        long now = System.nanoTime();
        if (BuildConfig.TOUR) {
            frames += speed;
            if (now-window >= (Console.ACTIVE ? 3_000_000_000L : 5_000_000_000L)) {
                Log.i(TAG,BuildConfig.FLAVOR + " emulated fps=" + (frames*1e9/(now-window))
                    + " changes="+changes+" screen="+width+"x"+height+" sampleCount=" + samples + " peak=" + peak + " track=" + (audio != null)
                    + " underruns=" + (audio == null ? 0 : audio.getUnderrunCount()));
                window = now;
                changes = frames = samples = peak = 0;
            }
        }
        if (now-lastWrite > 15_000_000_000L) save();
        due += period;
        long diff = due - System.nanoTime();
        if (diff < -period*3) due = System.nanoTime();
        worker.postDelayed(this,Math.max(0,(diff+500000L)/1000000L));
    }
}
