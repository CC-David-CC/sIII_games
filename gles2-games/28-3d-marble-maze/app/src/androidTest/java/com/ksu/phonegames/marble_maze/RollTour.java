package com.ksu.phonegames.marble_maze;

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
public class RollTour extends InstrumentationTestCase {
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

    private void steer(char d)throws Exception{
        int i="RDLU".indexOf(Character.toUpperCase(d));
        int[] xs={490,360,230,360}, ys={1112,1242,1112,982};
        press(xs[i],ys[i],Character.isUpperCase(d)?2430:914);
        SystemClock.sleep(920);
    }
    public void testTour()throws Exception{
        launch();
        tap(162,277);
        tap(180,820);
        capture("menu");
        tap(176,968);
        SystemClock.sleep(1200);
        tap(180,1040);
        SystemClock.sleep(610);
        capture("neutral");
        tap(605,70);
        SystemClock.sleep(330);
        capture("paused");
        tap(360,920);
        SystemClock.sleep(300);
        tap(530,820);
        tap(176,968);
        SystemClock.sleep(450);
        for(int j=0;j<3;j++){
            press(490,1112,435);
            SystemClock.sleep(950);
            press(360,982,1530);
            if(j==0)capture("pit");
            SystemClock.sleep(1100);
        }
        assertEquals("Three falls",label());
        capture("loss");
        tap(360,640);
        SystemClock.sleep(350);
        String[] routes={"RU","RuLUR","UrDRU","RUL","Rul","RULdr"};
        for(int i=0;i<6;i++){
            String r=routes[i];
            for(int k=0;k<r.length();k++){
                steer(r.charAt(k));
                if(k==0)capture("maze"+i);
            }
            assertEquals("maze "+i,"Cleared",label());
            capture("won"+i);
            if(i<5)tap(360,640);
            SystemClock.sleep(300);
        }
        tap(360,920);
        tap(526,394);
        tap(530,976);
        SystemClock.sleep(300);
        press(360,982,3390);
        SystemClock.sleep(400);
        assertEquals("Cleared",label());
        capture("shortcut");
    }
}
