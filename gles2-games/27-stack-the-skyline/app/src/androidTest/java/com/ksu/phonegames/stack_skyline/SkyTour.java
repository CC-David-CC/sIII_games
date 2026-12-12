package com.ksu.phonegames.stack_skyline;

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
public class SkyTour extends InstrumentationTestCase {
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

    private void drop() {
        long end=SystemClock.uptimeMillis()+5200;
        while(SystemClock.uptimeMillis()<end){
            if(label().equals("Drop!")){
                SystemClock.sleep(52);
                tap(360,1184);
                return;
            }
            SystemClock.sleep(36);
        }
        fail("No alignment: "+label());
    }
    public void testTour() throws Exception {
        launch();
        tap(80,195);
        capture("menu");
        tap(190,1040);
        SystemClock.sleep(255);
        tap(360,1180);
        SystemClock.sleep(300);
        assertEquals("Missed the roof",label());
        capture("miss");
        tap(360,908);
        tap(605,79);
        SystemClock.sleep(300);
        assertEquals("Paused",label());
        capture("paused");
        tap(360,908);
        int[] heights={6,8,10,12,13};
        for(int j=0;j<5;j++){
            for(int i=0;i<heights[j];i++){
                if(i==4)capture("tower"+j);
                drop();
            }
            SystemClock.sleep(330);
            assertEquals("Tower complete",label());
            capture("won"+j);
            if(j<4)tap(360,908);
        }
        tap(350,1185);
        SystemClock.sleep(270);
        tap(530,1050);
        for(int i=0;i<3;i++)drop();
        capture("practice");
    }
}
