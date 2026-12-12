package com.ksu.phonegames.flick_curling;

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
public class IceTour extends InstrumentationTestCase {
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

    private void capture(String name) throws java.io.IOException {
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
        for(int i=0;i<80;i++){
            SystemClock.sleep(65);
            screen=label();
            if(screen.contains(expected))return;
        }
        fail("Expected "+expected+" on "+screen);
    }

    private void pull(int curve,int dx,int dy,boolean cancel,String picture) throws Exception {
        if(curve!=0)tap(curve==1?136:584,1180);
        long t=SystemClock.uptimeMillis();
        for(int i=0;i<=9;i++){
            int a=i==0?MotionEvent.ACTION_DOWN:i<9?MotionEvent.ACTION_MOVE:
                    cancel?MotionEvent.ACTION_CANCEL:MotionEvent.ACTION_UP;
            float f=Math.min(1,i/8f);
            MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),a,360+2*dx*f,896+2*dy*f,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getInstrumentation().sendPointerSync(e);
            e.recycle();
            SystemClock.sleep(35);
            if(i==8 && picture!=null){
                SystemClock.sleep(100);
                capture(picture);
            }
        }
    }

    public void testIce() throws Exception {
        launch();
        expect("Flick Curling");
        tap(520,1180);
        capture("menu");
        tap(520,1180);
        tap(170,810);
        expect("Red ready");
        pull(0,0,103,true,"aim");
        expect("Red ready");
        pull(0,0,-50,false,null);
        expect("Red ready");
        pull(0,0,22,false,null);
        expect("Try again");
        capture("short");
        tap(455,1180);
        expect("Red ready");
        int[][] lessons={{0,0,103},{1,0,103},{0,0,135},{0,0,94},{-1,36,103},{0,0,136}};
        for(int i=0;i<6;i++){
            int[] r=lessons[i];
            expect("Red ready");
            pull(r[0],r[1],r[2],false,i==1?"bend":i==4?"wing":null);
            if(i==0){
                tap(620,70);
                expect("Paused");
                capture("pause");
                tap(355,650);
                expect("Red sliding");
                capture("sliding");
            }
            expect("Passed");
            capture("drill"+(i+1));
            tap(550,1180);
        }
        expect("Flick Curling");
        expect("Best distance");
        capture("records");
        tap(350,965);
        int[][][] match={
            {{0,0,22},{0,0,22},{0,0,22},{0,0,22},{0,0,22},{0,0,22}},
            {{0,0,103},{0,0,135},{1,30,109},{-1,-32,110},{0,-12,97},{0,12,93}},
            {{0,0,96},{0,0,128},{1,7,104},{-1,-5,102},{0,-18,90},{0,18,90}}
        };
        for(int end=0;end<3;end++){
            for(int i=0;i<6;i++){
                expect((end+i)%2==0?"Red ready":"Blue ready");
                int[] shot=match[end][i];
                pull(shot[0],shot[1],shot[2],false,end==1 && i==5?"crowded":null);
            }
            expect(end==0?"Blank end":end==1?"Red +1":"Match tied");
            capture("end"+(end+1));
            tap(450,1180);
        }
        expect("Red ready");
        expect("Red  0");
    }
}
