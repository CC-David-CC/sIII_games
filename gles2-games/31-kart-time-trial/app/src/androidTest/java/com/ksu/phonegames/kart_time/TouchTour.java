package com.ksu.phonegames.kart_time;

import android.app.Instrumentation;
import android.content.Intent;
import android.os.SystemClock;
import android.test.InstrumentationTestCase;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.util.Log;

/** S III end-to-end run. Reads the same prompts as a screen reader and
 * sends ordinary one- or two-pointer events at the visible controls. */
public class TouchTour extends InstrumentationTestCase {
    private int held;
    private long start;
    private final int[] x = {132, 360, 596};

    private void event(int action, int mask, int changed) {
        int n = Integer.bitCount(mask);
        MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[n];
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[n];
        int index = 0;
        for (int i = 0; i < 3; i++) {
            if ((mask & (1<<i)) == 0) continue;
            props[index] = new MotionEvent.PointerProperties();
            props[index].id = i;
            props[index].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coords[index] = new MotionEvent.PointerCoords();
            coords[index].x = x[i];
            coords[index].y = 1150;
            coords[index].pressure = 1;
            coords[index].size = 1;
            if (changed == i) action |= index << MotionEvent.ACTION_POINTER_INDEX_SHIFT;
            index++;
        }
        long time = SystemClock.uptimeMillis();
        if (action == MotionEvent.ACTION_DOWN) start = time;
        MotionEvent e = MotionEvent.obtain(start,time,action,n,props,coords,0,0,1,1,0,0,
            InputDevice.SOURCE_TOUCHSCREEN,0);
        getInstrumentation().sendPointerSync(e);
        e.recycle();
    }

    private void drive(int next) {
        for (int i = 0; i < 3; i++) {
            int bit = 1<<i;
            if ((held & bit) != 0 && (next & bit) == 0) {
                event(held == bit ? MotionEvent.ACTION_UP : MotionEvent.ACTION_POINTER_UP,held,i);
                held ^= bit;
            }
        }
        for (int i = 0; i < 3; i++) {
            int bit = 1<<i;
            if ((held & bit) == 0 && (next & bit) != 0) {
                event(held == 0 ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_POINTER_DOWN,held|bit,i);
                held |= bit;
            }
        }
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

    public void testTour() throws java.io.IOException {
        Instrumentation inst = getInstrumentation();
        Intent intent = inst.getTargetContext().getPackageManager()
            .getLaunchIntentForPackage(inst.getTargetContext().getPackageName());
        inst.startActivitySync(intent);
        SystemClock.sleep(1500);
        beginTiming();
        capture("garage");
        for (int course = 0; course < 3; course++) {
            mark("track"+course);
            tap(360,980);
            SystemClock.sleep(2800);
            long until = SystemClock.uptimeMillis()+95000;
            int samples = 0, combined = 0;
            String label = "";
            try {
                while (SystemClock.uptimeMillis() < until) {
                    label = prompt(inst.getUiAutomation().getRootInActiveWindow());
                    if (label.equals("RESULTS")) break;
                    int direction = label.startsWith("Left") ? 1 : label.startsWith("Right") ? 2 : 0;
                    int brake = label.contains("brake") ? 4 : 0;
                    drive(direction|brake);
                    samples++;
                    if (direction*brake != 0) combined++;
                    SystemClock.sleep(150);
                }
            } finally {
                drive(0);
            }
            Log.i("TourInput","samples="+samples+" simultaneous="+combined+" final="+label);
            mark("result");
            assertEquals("RESULTS", label);
            SystemClock.sleep(1800);
            capture("finish"+course);
            if (course != 2) tap(360,1100);
            SystemClock.sleep(800);
        }
    }
}
