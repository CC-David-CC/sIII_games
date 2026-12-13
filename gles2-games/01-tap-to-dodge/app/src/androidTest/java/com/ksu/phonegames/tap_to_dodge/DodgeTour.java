package com.ksu.phonegames.tap_to_dodge;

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
public class DodgeTour extends InstrumentationTestCase {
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

    public void testTour() throws java.io.IOException {
        Instrumentation inst = getInstrumentation();
        Intent intent = inst.getTargetContext().getPackageManager()
            .getLaunchIntentForPackage(inst.getTargetContext().getPackageName());
        inst.startActivitySync(intent);
        SystemClock.sleep(1500);
        // Select the first flight with the visible arrows, even on repeat runs.
        for (int n=0; n<6; n++) {
            String menu=prompt(inst.getUiAutomation().getRootInActiveWindow());
            if (menu.equals("Route 1")) break;
            tap(72,735);
            SystemClock.sleep(300);
        }
        capture("routes");
        tap(364,990);
        SystemClock.sleep(2250);
        press(405,1130,800);
        SystemClock.sleep(3150);
        assertEquals("Impact",label());
        capture("impact");
        tap(358,575);
        SystemClock.sleep(2000);
        tap(641,78);
        SystemClock.sleep(300);
        assertEquals("Paused",label());
        capture("paused");
        tap(356,504);
        for(int stage=0;stage<4;stage++) {
            if(stage!=0) tap(364,990);
            long until=SystemClock.uptimeMillis()+(stage==3?26000:39000);
            int taps=0;
            String state="";
            while(SystemClock.uptimeMillis()<until) {
                state=label();
                if(state.equals("Impact") || state.equals("Delivered"))break;
                if(state.equals("Switch")){
                    SystemClock.sleep(155);
                    tap(341,1135);
                    taps++;
                }
                SystemClock.sleep(100);
            }
            Log.i("DodgeTour","stage="+stage+" presses="+taps+" end="+state);
            if(stage==3){
                assertFalse(state.equals("Impact"));
                assertTrue(taps>2);
                // A player who leaves Night shift with a new high should not
                // need to deliberately crash for their record to count.
                tap(640,74);
                SystemClock.sleep(250);
                assertEquals("Paused",label());
                // A capture can block steering for an entire obstacle interval.
                capture("stage3");
                android.content.SharedPreferences prefs=inst.getTargetContext()
                    .getSharedPreferences("tap_dodge",0);
                int best=prefs.getInt("record3",0);
                assertTrue("Missing Night shift best after pause",best>0);
                assertTrue("All-time score below route score",prefs.getInt("best",0)>=best);
                tap(360,780);
                SystemClock.sleep(280);
                assertEquals("Route 4",label());
                assertEquals(best,prefs.getInt("record3",0));
                capture("savedEndless");
            } else {
                SystemClock.sleep(600);
                capture("stage"+stage);
                assertEquals("Delivered",state);
                tap(355,575);
                SystemClock.sleep(550);
            }
        }
    }
    private String label() {
        return prompt(getInstrumentation().getUiAutomation().getRootInActiveWindow());
    }
}
