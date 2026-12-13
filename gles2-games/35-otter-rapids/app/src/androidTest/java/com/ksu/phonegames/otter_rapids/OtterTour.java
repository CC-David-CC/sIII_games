package com.ksu.phonegames.otter_rapids;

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
public class OtterTour extends InstrumentationTestCase {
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
    private boolean timed;
    private void beginTiming(){
        java.io.File flag=new java.io.File(getInstrumentation().getTargetContext().getCacheDir(),"measure-session");
        timed=flag.isFile();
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
        inst.startActivitySync(intent);
        SystemClock.sleep(1200);
    }

    private void expect(String expected) {
        String screen="";
        for(int i=0;i<300;i++){
            SystemClock.sleep(65);
            screen=label();
            if(screen.contains(expected))return;
        }
        fail("Expected "+expected+" on "+screen);
    }

    private void slide(int from,int to,boolean cancel){
        long t=SystemClock.uptimeMillis();
        for(int i=0;i<=5;i++){
            int a=i==0?MotionEvent.ACTION_DOWN:i==5?(cancel?MotionEvent.ACTION_CANCEL:MotionEvent.ACTION_UP):MotionEvent.ACTION_MOVE;
            MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),a,136+112*(from+(to-from)*i/5f),1167,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getInstrumentation().sendPointerSync(e);
            e.recycle();
            SystemClock.sleep(24);
        }
    }
    private void trip(int n,boolean gentle)throws Exception{
        int[] period={1800,1660,1510,1390,1280,1180};
        String[] route={"2102432","10124320","342013202","1242023420","3124202421","202423024202"};
        String path=route[n];
        expect("Ready.");
        long start=SystemClock.uptimeMillis();
        mark(gentle?"gentle":"river"+n);
        int p=gentle?2120:period[n];
        int last=path.charAt(0)-'0';
        tap(136+112*last,1167);
        expect("Paddling.");
        SystemClock.sleep(1350);
        capture(gentle?"gentle":"river"+n);
        for(int i=1;i<path.length();i++){
            long when=start+(gentle?3600:2600)+(i-1)*p+p*35/100;
            SystemClock.sleep(Math.max(0,when-SystemClock.uptimeMillis()));
            int lane=path.charAt(i)-'0';
            slide(last,lane,false);
            last=lane;
        }
        expect("Home.");
        mark("result");
        expect("3 stars");
        capture(gentle?"reunion":"home"+n);
    }
    public void testRapids()throws Exception{
        launch();
        beginTiming();
        expect("Otter Rapids");
        capture("map");
        tap(120,1190);
        expect("Tilt setup");
        SystemClock.sleep(550);
        capture("tilt");
        tap(360,1010);
        expect("Drag");
        tap(410,760);
        expect("Ready.");
        capture("start");
        slide(2,0,true);
        tap(136,1167);
        SystemClock.sleep(4070);
        capture("waiting");
        tap(625,76);
        expect("Paused");
        capture("pause");
        tap(360,1036);
        expect("Tilt setup");
        tap(360,1150);
        expect("Paused");
        tap(360,1036);
        expect("Tilt setup");
        tap(360,1010);
        expect("Paused");
        tap(365,590);
        tap(360,1167);
        expect("1 / 4");
        tap(625,76);
        expect("Paused");
        tap(360,771);
        trip(0,true);
        tap(210,1020);
        expect("Otter Rapids");
        mark("miss");
        tap(410,921);
        expect("Ready.");
        tap(136,1167);
        expect("Retry.");
        mark("result");
        capture("retry");
        tap(360,850);
        for(int n=0;n<6;n++){
            trip(n,false);
            if(n<5)tap(360,850);
        }
        tap(210,1020);
        expect("Otter Rapids");
        capture("complete");
    }
}
