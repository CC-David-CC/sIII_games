package com.ksu.phonegames.lantern_dungeon;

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
public class CryptTour extends InstrumentationTestCase {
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

    private final boolean[] directionSeen=new boolean[4];
    private void path(String sequence) throws Exception {
        int[] x={360,546,360,174,546}, y={1056,1186,1186,1186,1056};
        for(char c:sequence.toCharArray()){
            int d=c-'0';
            tap(x[d],y[d]);
            if(d<4 && !directionSeen[d]){
                capture(new String[]{"north","east","south","west"}[d]);
                directionSeen[d]=true;
            }
        }
    }
    private void swipeUp() {
        long t=SystemClock.uptimeMillis();
        for(int i=0;i<3;i++){
            MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),new int[]{0,2,1}[i],350,650-i*100,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getInstrumentation().sendPointerSync(e);
            e.recycle();
            SystemClock.sleep(90);
        }
    }
    public void testTour() throws Exception {
        launch();
        tap(360,315);
        capture("menu");
        tap(530,1042);
        swipeUp();
        swipeUp();
        assertTrue(label(),label().startsWith("Turn 1 "));
        capture("wall");
        tap(619,70);
        capture("pause");
        tap(360,941);
        tap(190,1042);
        path("22212110100014444");
        assertEquals("Lost",label());
        capture("lost");
        tap(360,661);
        String[] routes={"22212111111010002222222200003330300022223333","11112222224220000111122422",
            "2222111111101000222222220000","1111111122422222200000000333311112222222233333333",
            "22222222000000001111333232212111111133333333","22212111111133323222333300000000111111114222233323222"};
        for(int i=0;i<6;i++){
            String r=routes[i];
            path(r.substring(0,r.length()/2));
            capture("floor"+(i+1));
            path(r.substring(r.length()/2));
            assertEquals("Escaped",label());
            capture("won"+(i+1));
            if(i<5)tap(360,661);
        }
        tap(360,941);
        capture("records");
    }
}
