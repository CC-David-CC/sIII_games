package com.ksu.phonegames.tinker_treehouse;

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
public class TinkerTour extends InstrumentationTestCase {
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

    private void key(int x,int y){
        tap(x*2,y*2);
        SystemClock.sleep(95);
    }
    private void tile(int i){
        key(56+(i%5)*62,154+(i/5)*62);
    }
    private void waitFor(String text,long timeout){
        long deadline=SystemClock.uptimeMillis()+timeout;
        do{
            if(label().equals(text))return;
            SystemClock.sleep(175);
        }while(SystemClock.uptimeMillis()<deadline);
        assertEquals(text,label());
    }
    private void build(int... parts){
        int kind=-1;
        for(int n=0;n<parts.length;n+=2){
            int tool=parts[n+1]/4;
            if(kind!=tool)key(54+84*(tool-1),496);
            kind=tool;
            for(int k=0;k<=(parts[n+1]&3);k++)tile(parts[n]);
        }
    }
    public void testMachines() throws Exception{
        launch();
        assertEquals("Tinker Treehouse",label());
        capture("map");
        key(92,181);
        int[][] pages={
            {12,4},{16,7,12,4},{11,8},{21,11,11,4,12,4},
            {11,4,12,12,13,4},{11,15,6,7,12,8},
            {16,12,17,11,7,12,8,4,21,4,22,4},
            {6,4,7,12,8,9,18,4,12,13,17,5,11,6},
            {11,8,13,12,18,13,17,6,16,11},
            {21,7,16,11,6,15,7,12,8,4,12,5,17,12,18,4,22,4},
            {11,4,12,12,13,15,8,7,3,4,17,5,22,4,23,4}
        };
        for(int i=0;i<pages.length;i++){
            key(298,41);
            assertEquals("Paused",label());
            key(180,443);
            if(i==0){
                capture("start");
                tile(11);
                key(284,582);
                waitFor("Stopped 0",3500);
                capture("stopped");
                tile(12);
                key(55,580);
                assertEquals("Build 1|0|Roll",label());
            }
            if(i==3){
                build(21,4,22,4,23,11);
                key(280,585);
                waitFor("Village 4|false",6000);
                key(180,445);
            }
            if(i==6)key(145,584);
            build(pages[i]);
            if(i==7)capture("windmill");
            key(279,580);
            if(i==4){
                key(290,40);
                key(180,320);
                key(180,585);
                assertEquals("Build 5|3|Roll",label());
                key(278,580);
            }
            if(i==9){
                SystemClock.sleep(2300);
                capture("branches");
            }
            waitFor("Village "+(i+1)+"|"+(i!=10),9000);
            if(i<9)key(180,320);
            else if(i==9){
                capture("win");
                key(180,505);
                key(180,490);
            }
        }
        launch();
        capture("records");
        key(180,490);
        assertEquals("Build 11|8|Split",label());
        capture("workshop");
        key(279,580);
        waitFor("Village 11|false",9000);
    }
}
