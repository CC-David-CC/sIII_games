package com.ksu.phonegames.clockwork_workshop;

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
public class WorkshopTour extends InstrumentationTestCase {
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
        for(int i=0;i<15;i++) {
            String text=prompt(getInstrumentation().getUiAutomation().getRootInActiveWindow());
            if(!text.isEmpty())return text;
            SystemClock.sleep(65);
        }
        return "";
    }

    private void launch() {
        Instrumentation inst=getInstrumentation();
        Intent intent=inst.getTargetContext().getPackageManager()
            .getLaunchIntentForPackage(inst.getTargetContext().getPackageName());
        inst.startActivitySync(intent);
        SystemClock.sleep(1200);
    }

    int stock() {
        String text=label();
        assertTrue(text,text.startsWith("Gears "));
        return Integer.parseInt(text.split(" ")[1]);
    }
    void earn(int n) {
        for(int i=0;i<75 && stock()<n;i++) {
            tap(360,1110);
            SystemClock.sleep(90);
        }
        assertTrue(stock()>=n);
    }
    public void testPurchase() throws Exception {
        launch();
        tap(360,740);
        assertEquals(0,stock());
        tap(154,694);
        assertEquals(0,stock());
        capture("blocked");
        earn(5);
        tap(168,690);
        assertEquals(0,stock());
        assertTrue(label().contains("Press 1"));
        SystemClock.sleep(2400);
        assertTrue(stock()>=2);
        capture("producing");
        tap(626,80);
        assertEquals("Paused",label());
    }

    public void testOrders() throws Exception {
        launch();
        tap(360,740);
        assertTrue(label().contains("Press 1"));
        assertTrue(stock()>=2);
        int[] springs={0,1,2,2,3},dials={0,0,0,1,2};
        for(int i=0;i<5;i++){
            if(i==1){
                earn(8);
                tap(179,690);
                assertTrue(label().contains("Press 2"));
            }
            if(i==2){
                earn(12);
                tap(530,690);
                earn(8);
                tap(179,690);
                assertTrue(label().contains("Press 3"));
            }
            for(int j=0;j<springs[i];j++){
                earn(3);
                tap(182,801);
            }
            for(int j=0;j<dials[i];j++){
                earn(4);
                tap(533,801);
            }
            earn(12+i*6);
            capture("order"+i);
            tap(540,234);
            assertEquals("Delivered "+(i+1),label());
            capture("receipt"+i);
            if(i<4)tap(360,802);
        }
        tap(360,952);
        capture("lobby");
        tap(359,1063);
        assertEquals(0,stock());
        assertTrue(label().contains("Press 0"));
    }

    public void testProduction() {
        launch();
        tap(622,950);
        tap(360,1063);
        earn(5);
        tap(168,690);
        int initial=stock();
        SystemClock.sleep(31000);
        int made=stock()-initial;
        Log.i("Workshop","31 second trial produced "+made);
        assertTrue(made>=30 && made<=32);
        tap(360,1110);
        tap(528,234);
        assertEquals("Delivered 1",label());
    }
}
