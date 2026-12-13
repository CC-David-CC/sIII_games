package com.ksu.phonegames.beat_lanes;

import android.app.Instrumentation;
import android.content.Intent;
import android.os.SystemClock;
import android.test.InstrumentationTestCase;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.util.Log;

/** S III end-to-end run. Reads the same prompts as a screen reader and
 * sends ordinary presses at the visible controls. */
public class BeatTour extends InstrumentationTestCase {
    private void tap(int px,int py) {
        press(px,py,70);
    }

    private void press(int px,int py,long duration) {
        long t = SystemClock.uptimeMillis();
        for (int action : new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}) {
            MotionEvent e = MotionEvent.obtain(t,SystemClock.uptimeMillis(),action,px,py,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getInstrumentation().sendPointerSync(e);
            e.recycle();
            SystemClock.sleep(action==0 ? duration : 45);
        }
    }

    private String prompt(AccessibilityNodeInfo node) {
        if (node == null) return "";
        CharSequence description = node.getContentDescription();
        if (description != null) return description.toString();
        for (int i = 0; i < node.getChildCount(); i++) {
            String label = prompt(node.getChild(i));
            if (!label.isEmpty()) return label;
        }
        return "";
    }

    // The mixed workload uses the same taps and assertions without image readback.
    // Boundary timestamps are on the SurfaceFlinger monotonic clock.
    private android.app.Activity launched;
    private com.ksu.phonegames.probe.ScreenTrace screens;
    private boolean timed;
    private void beginTiming(){
        java.io.File flag=new java.io.File(getInstrumentation().getTargetContext().getCacheDir(),"measure-session");
        timed=flag.isFile();
        if(timed)screens=com.ksu.phonegames.probe.ScreenTrace.attach(getInstrumentation(),launched);
        mark("menu");
    }
    private void mark(String scene){
        if(!timed)return;
        android.os.Bundle result=new android.os.Bundle();
        result.putString("arcadeBoundary",System.nanoTime()+" "+scene);
        getInstrumentation().sendStatus(2,result);
    }

    private void capture(String name) throws java.io.IOException {
        if(timed)return;
        Instrumentation inst = getInstrumentation();
        android.graphics.Bitmap screen = inst.getUiAutomation().takeScreenshot();
        java.io.File target = new java.io.File(inst.getTargetContext().getCacheDir(), name + ".png");
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(target)) {
            assertTrue(screen.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out));
        } finally {
            screen.recycle();
        }
    }

    private String label() {
        for (int i=0;i<12;i++) {
            String label=prompt(getInstrumentation().getUiAutomation().getRootInActiveWindow());
            if (!label.isEmpty()) return label;
            SystemClock.sleep(50);
        }
        return "";
    }

    private void launch() {
        Instrumentation inst=getInstrumentation();
        Intent intent=inst.getTargetContext().getPackageManager()
            .getLaunchIntentForPackage(inst.getTargetContext().getPackageName());
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
        launched=inst.startActivitySync(intent);
        SystemClock.sleep(1200);
    }

    private static final int[] BEAT={1000,840,750,700,750,660,610,560};
    private static final String[] SCORE={
        "1-2-3-4-4-3-2-1-",
        "1-2-3-4-3-2-1---4-3-2-1-2-3-4---",
        "12--34--43--21--1-2-34--4-3-21--",
        "1--23-4-4--32-1-1-3--24-2-4--31-",
        "1-3-A---2-4-B---A---B---A-B-A---",
        "A-13B-24A-31B-421-3--24-4-2--31-",
        "13-24-3142-31-24A--B1-3-B--A4-2-",
        "1-2-34--4-3-21--A-13B-24A--B1-3-42-31-24B-42A---"
    };
    private long now(){return SystemClock.uptimeMillis();}
    private void waitFor(long when){if(when>now())SystemClock.sleep(when-now());}
    private long downbeat(int period){
        long deadline=now()+4000;
        while(now()<deadline){
            if(label().contains("|3|"))return now()+3*period;
            SystemClock.sleep(15);
        }
        throw new AssertionError(label());
    }
    private void chord(int left){
        long start=now();
        MotionEvent.PointerProperties[] ids=new MotionEvent.PointerProperties[2];
        MotionEvent.PointerCoords[] xy=new MotionEvent.PointerCoords[2];
        for(int i=0;i<2;i++){
            ids[i]=new MotionEvent.PointerProperties();
            ids[i].id=i;
            ids[i].toolType=MotionEvent.TOOL_TYPE_FINGER;
            xy[i]=new MotionEvent.PointerCoords();
            xy[i].x=90+180*left+360*i;xy[i].y=1160;xy[i].pressure=1;xy[i].size=.1f;
        }
        for(int a:new int[]{0,261,262,1}){
            MotionEvent e=MotionEvent.obtain(start,now(),a,a>1?2:1,ids,xy,0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);
            getInstrumentation().sendPointerSync(e);e.recycle();
            SystemClock.sleep(19);
        }
    }
    private void perform(String score,int period,String name)throws Exception {
        long base=downbeat(period);
        if(name!=null)capture(name);
        long last=base;
        for(int i=0;i<score.length();i++){
            char c=score.charAt(i);
            if(c=='-')continue;
            last=base+period*i/2;
            waitFor(last);
            if(c=='A'||c=='B')chord(c-'A');
            else tap(90+(c-'1')*180,1160);
        }
        waitFor(last+1700);
    }
    public void testTour()throws Exception{
        launch();
        beginTiming();
        tap(112,500);
        capture("menu");
        mark("song0");
        tap(360,932);
        for(int i=0;i<8;i++){
            perform(SCORE[i],BEAT[i],i==0?"ready":null);
            mark("result");
            String result=label();
            assertTrue(result,result.contains("clear"));
            capture("clear"+i);
            if(i<7){mark("song"+(i+1));tap(360,745);}
        }
        tap(360,1000);
        mark("miss");
        tap(360,930);
        SystemClock.sleep(17500);
        mark("result");
        assertTrue(label(),label().startsWith("Try again"));
        capture("retry");
        if(timed)screens.finish(getInstrumentation());
    }
    private volatile String firstReport;
    private void watchFirstReport(){
        getInstrumentation().runOnMainSync(()->{
            android.view.ViewGroup root=launched.findViewById(android.R.id.content);
            GameRenderer game=(GameRenderer)root.getChildAt(0);
            android.os.Bundle state=new android.os.Bundle();
            // The next draw must already have a recap from the frame
            // that finished the lesson. A later screenshot misses a flash.
            game.getViewTreeObserver().addOnDrawListener(()->{
                if(firstReport!=null)return;
                game.save(state);
                if("RESULT".equals(state.getString("page"))){
                    firstReport=String.valueOf(game.getContentDescription());
                }
            });
        });
    }
    public void testWarmup()throws Exception{
        launch();
        watchFirstReport();
        // Learning always starts at track one, even after selecting the finale.
        tap(604,612);
        assertTrue(label(),label().contains("Night train"));
        tap(360,302);
        long t=downbeat(800);
        waitFor(t-1350);capture("lesson");
        waitFor(t);tap(90,1160);
        waitFor(t+1600);tap(630,1160);
        waitFor(t+3720);tap(620,46);
        SystemClock.sleep(500);
        assertTrue(label(),label().startsWith("Paused"));
        capture("pause");
        tap(360,742);
        SystemClock.sleep(975);tap(630,1150);
        SystemClock.sleep(1600);
        assertTrue(label(),label().contains("2 / 4 hits"));
        assertTrue("Missing first recap frame: "+firstReport,
                firstReport!=null && firstReport.startsWith("Lesson recap"));
        capture("recap");
        tap(360,1000);
        assertTrue(label(),label().contains("First steps"));
        tap(110,610);
        tap(360,1050);
        perform(SCORE[4],1125,"practice");
        assertTrue(label(),label().startsWith("Practice recap"));
        capture("slow");
        tap(360,1000);
        tap(574,1180);
        long base=downbeat(1000);
        capture("listen");
        for(int i=0;i<10;i++){
            waitFor(base+i*1000+100);
            tap(270,700);
        }
        waitFor(base+10600);
        assertTrue(label(),label().startsWith("Timing saved"));
        capture("sync");
        tap(360,1000);
        tap(105,505);
        tap(360,932);
        perform(SCORE[0],BEAT[0],null);
        assertTrue(label(),label().contains("clear"));
        capture("calibrated");
        tap(360,1000);
        // Clear calibration without waiting through another ten clicks.
        tap(574,1180);
        SystemClock.sleep(450);
        tap(360,1180);
        assertTrue(label(),label().startsWith("Timing reset"));
        // After the lesson has started, restart from Pause. The old playback
        // head must be discarded so that the full count-in plays again.
        tap(360,1000);
        tap(360,302);
        long lessonBeat=downbeat(800);
        waitFor(lessonBeat+450);
        tap(620,46);
        assertTrue(label(),label().startsWith("Paused"));
        tap(360,875);
        downbeat(800);
        capture("restart");
    }
}
