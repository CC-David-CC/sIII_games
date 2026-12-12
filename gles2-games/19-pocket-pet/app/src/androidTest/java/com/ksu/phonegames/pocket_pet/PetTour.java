package com.ksu.phonegames.pocket_pet;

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
public class PetTour extends InstrumentationTestCase {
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

    public void testTour() throws Exception {
        launch();
        capture("menu");
        tap(170,1066);
        SystemClock.sleep(240);
        tap(360,410);
        SystemClock.sleep(300);
        // Optional butterfly hunt. The wish and its scoring are unchanged.
        for(int x:new int[]{172,496,276})tap(x,218);
        assertEquals("Fish",label());
        assertEquals(1,getInstrumentation().getTargetContext()
            .getSharedPreferences("willow",0).getInt("closet",0));
        capture("bow");
        tap(360,1220);
        capture("early");
        tap(360,1040);
        SystemClock.sleep(250);
        capture("miss");
        for(int day=1;day<=6;day++){
            boolean won=false;
            for(int i=0;i<340;i++){
                String s=label();
                if(s.equals("Sweet dreams")){
                    capture("day"+day);
                    won=true;
                    if(day<6)tap(360,1086);
                    SystemClock.sleep(330);
                    break;
                }
                if(s.equals("Wait")||s.equals("Happy")||s.equals("Dreaming")){
                    SystemClock.sleep(85);
                    continue;
                }
                if(s.equals("Bedtime")){
                    tap(360,1040);
                    SystemClock.sleep(600);
                    if(day==1){
                        capture("sleep");
                        launch();
                        assertEquals("Visit Willow",label());
                        tap(360,924);
                        SystemClock.sleep(330);
                        assertEquals("Dreaming",label());
                    }
                }else if(s.equals("Catch"))tap(360,1116);
                else if(s.equals("Scratch"))tap(360,505);
                else {
                    int idx=java.util.Arrays.asList("Fish","Chicken","Treat").indexOf(s);
                    assertTrue("unexpected "+s,idx>=0);
                    tap(132+228*idx,1040);
                }
                SystemClock.sleep(825);
                if(i==0)capture("wish"+day);
            }
            assertTrue("day "+day,won);
        }
        tap(540,1200);
        SystemClock.sleep(350);
        tap(530,1066);
        SystemClock.sleep(350);
        assertEquals("Visit Willow",label());
        capture("room");
        tap(170,1066);
        SystemClock.sleep(350);
        assertEquals("Day album",label());
        capture("album");
    }
}
