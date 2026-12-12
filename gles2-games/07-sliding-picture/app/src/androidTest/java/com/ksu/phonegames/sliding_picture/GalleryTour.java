package com.ksu.phonegames.sliding_picture;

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
public class GalleryTour extends InstrumentationTestCase {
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

    private void slide(int p){
        tap(144+216*(p%3),382+216*(p/3));
        SystemClock.sleep(245);
    }
    private void preview()throws Exception{
        long down=SystemClock.uptimeMillis();
        for(int action=0;action<=1;action++){
            MotionEvent e=MotionEvent.obtain(down,SystemClock.uptimeMillis(),action,151,1167,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getInstrumentation().sendPointerSync(e);e.recycle();
            SystemClock.sleep(240);
            if(action==0){
                assertTrue(label(),label().startsWith("Preview"));
                capture("preview");
            }
        }
    }
    public void testTour()throws Exception{
        launch();
        tap(120,345);
        capture("gallery");
        tap(360,891);
        slide(0);
        assertTrue(label(),label().startsWith("0 moves"));
        capture("distant");
        slide(8);
        assertEquals("Ready to play|1",label());
        capture("lesson");
        tap(360,879);
        SystemClock.sleep(250);
        preview();
        assertTrue(label(),label().startsWith("0 moves"));
        tap(625,66);
        SystemClock.sleep(190);
        assertTrue(label().startsWith("Paused"));
        tap(360,877);
        String[] routes={"5214301478","547852103674103458","12543012547854367410341258"};
        for(int i=0;i<3;i++){
            SystemClock.sleep(300);
            capture("tray"+i);
            for(char cell:routes[i].toCharArray())slide(cell-'0');
            assertEquals("Perfect route|"+routes[i].length(),label());
            capture("restored"+i);
            if(i<2)tap(360,877);
        }
        tap(510,1005);
        tap(120,345);
        tap(360,1010);
        SystemClock.sleep(230);
        tap(579,1162);
        tap(391,1163);
        SystemClock.sleep(270);
        capture("practice");
        assertTrue(label(),label().contains("Assisted"));
    }
}
