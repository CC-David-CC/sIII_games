package com.ksu.phonegames.thermal_glider;

import android.app.Instrumentation;
import android.content.Intent;
import android.os.SystemClock;
import android.test.InstrumentationTestCase;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.util.Log;

/** S III end-to-end run. Reads the same prompts as a screen reader and
 * sends ordinary drag events at the visible controls. */
public class FlightTour extends InstrumentationTestCase {
    private long start;

    private void stick(int action,int x,int y) {
        long now=SystemClock.uptimeMillis();
        if (action==MotionEvent.ACTION_DOWN) start=now;
        MotionEvent e=MotionEvent.obtain(start,now,action,360+x*26,1078-y*26,0);
        e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        getInstrumentation().sendPointerSync(e);
        e.recycle();
    }

    private void tap(int px,int py) {
        long t = SystemClock.uptimeMillis();
        for (int action : new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}) {
            MotionEvent e = MotionEvent.obtain(t,SystemClock.uptimeMillis(),action,px,py,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getInstrumentation().sendPointerSync(e);
            e.recycle();
            SystemClock.sleep(70);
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
            if (menu.equals("Flight 1")) break;
            tap(71,320);
            SystemClock.sleep(300);
        }
        capture("hangar");
        // Pause during countdown, resume and verify that a hands-off
        // missed hoop leads to an actionable retry rather than progress.
        tap(360,1065);
        SystemClock.sleep(750);
        tap(640,74);
        SystemClock.sleep(400);
        assertEquals("PAUSE",prompt(inst.getUiAutomation().getRootInActiveWindow()));
        capture("pause");
        tap(360,530);
        SystemClock.sleep(21500);
        assertEquals("RESULT",prompt(inst.getUiAutomation().getRootInActiveWindow()));
        capture("miss");
        tap(360,1145);
        SystemClock.sleep(600);
        for (int n=0;n<6;n++) {
            tap(360,1065);
            SystemClock.sleep(2500);
            long until=SystemClock.uptimeMillis()+58000;
            String label="";
            int samples=0;
            boolean held=false;
            try {
                while (SystemClock.uptimeMillis()<until) {
                    label=prompt(inst.getUiAutomation().getRootInActiveWindow());
                    if (label.equals("Success") || label.equals("RESULT")) break;
                    if (label.startsWith("Stick ")) {
                        String[] values=label.split(" ");
                        stick(held?MotionEvent.ACTION_MOVE:MotionEvent.ACTION_DOWN,
                                Integer.parseInt(values[1]),Integer.parseInt(values[2]));
                        samples++;
                        held=true;
                    }
                    SystemClock.sleep(200);
                }
            } finally {
                if (held) stick(MotionEvent.ACTION_UP,0,0);
            }
            Log.i("FlightInput","flight="+n+" samples="+samples+" final="+label);
            SystemClock.sleep(500);
            capture("result"+n);
            assertEquals("Success",label);
            if (n!=5) tap(360,882);
            SystemClock.sleep(650);
        }
    }
}
