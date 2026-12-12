package com.ksu.phonegames.one_button_platformer;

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
public class MailTour extends InstrumentationTestCase {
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

    private String waitFor(String prefix,int ms) {
        long deadline=SystemClock.uptimeMillis()+ms;
        String s="";
        do{
            s=label();
            if(s.startsWith(prefix))return s;
            SystemClock.sleep(45);
        }while(SystemClock.uptimeMillis()<deadline);
        throw new AssertionError("Expected "+prefix+", got "+s);
    }
    private void reachFlag(int level,int expected)throws Exception{
        long deadline=SystemClock.uptimeMillis()+27000;
        int jumps=0;
        while(SystemClock.uptimeMillis()<deadline){
            String s=label();
            if(s.startsWith("Flag reached")){
                assertEquals(expected,jumps);
                capture("win"+level);
                return;
            }
            if(s.startsWith("Missed landing")){
                capture("failure"+level);
                fail("Fell in "+level+" after "+jumps+" launches");
            }
            if(s.startsWith("Jump!")){
                // The only timing source is the same stripe cue the player sees.
                SystemClock.sleep(120);
                tap(357,1134);
                jumps++;
                if(level==1){
                    tap(357,1134); // extra tap at the top of the arc
                    capture("air");
                }else if(level==6 && jumps==3){
                    capture("ridge");
                }
                SystemClock.sleep(160);
            }
            SystemClock.sleep(40);
        }
        fail("Timeout "+label());
    }
    public void testCourses()throws Exception {
        launch();
        tap(130,535);
        capture("map");
        tap(360,914);
        waitFor("Run",3000);
        tap(625,70);
        waitFor("Paused",1500);
        capture("pause");
        tap(360,731);
        waitFor("Missed landing",6200);
        capture("fall");
        tap(360,731);
        int[] jumps={1,3,4,3,2,4};
        for(int i=0;i<6;i++){
            waitFor("Ready",1800);
            if(i==3){
                waitFor("Walk off",2600);
                capture("step");
            }
            if(i==4){
                waitFor("Auto bounce",2600);
                capture("flower");
            }
            reachFlag(i+1,jumps[i]);
            if(i!=5)tap(360,731);
        }
        tap(360,997);
        waitFor("Mountain Mail",1800);
        capture("records");
        tap(355,535);
        tap(360,1038);
        waitFor("Jump!",6500);
        SystemClock.sleep(180);
        tap(360,1118);
        waitFor("Missed landing",7000);
        capture("practice");
        tap(360,731);
        waitFor("Ready",1500);
        reachFlag(7,2);
    }
}
