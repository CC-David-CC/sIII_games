package com.ksu.phonegames.paint_puddle;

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
public class PaintTour extends InstrumentationTestCase {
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
            SystemClock.sleep(action==0 ? duration : 90);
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

    private void await(String want)throws Exception{
        long end=SystemClock.uptimeMillis()+15000;
        while(SystemClock.uptimeMillis()<end){
            if(label().equals(want))return;
            SystemClock.sleep(90);
        }
        fail("Expected "+want+", saw "+label());
    }

    private void swipe(int x,int y,int tx,int ty){
        long start=SystemClock.uptimeMillis();
        for(int k=0;k<=18;k++){
            int action=k==0?MotionEvent.ACTION_DOWN:k==18?MotionEvent.ACTION_UP:MotionEvent.ACTION_MOVE;
            MotionEvent e=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,
                x+(tx-x)*k/18,y+(ty-y)*k/18,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getInstrumentation().sendPointerSync(e);
            e.recycle();SystemClock.sleep(23);
        }
        SystemClock.sleep(120);
    }

    public void testTour() throws Exception {
        launch();
        if(label().equals("Paused"))tap(360,640);
        await("Paint 0");
        capture("studio");
        swipe(180,380,465,630);
        tap(302,890);
        swipe(540,370,245,627);
        tap(298,1178);
        tap(190,315);tap(370,261);tap(524,318);
        await("Paint 5");
        capture("paint");
        tap(532,1178);
        await("Paint 4");
        tap(540,78);
        await("Save picture");
        tap(180,395);
        await("Paint 4");
        tap(654,78);
        await("Confirm");
        tap(528,955);
        await("Paint 0");
        tap(178,78);
        await("Pictures");
        capture("saved");
        tap(180,395);
        await("Confirm");
        tap(528,955);
        await("Paint 4");
        tap(650,1176);
        await("Mix 1");
        tap(78,948);tap(78,948);
        await("Try again");
        capture("hint");
        tap(360,1133);
        await("Mix 1");
        tap(654,78);
        await("Paused");
        capture("pause");
        tap(360,630);
        String[] recipe={"10","21","02","30","32","301","211","221","101","030","43","201"};
        String[] colors={"Orange","Leaf","Violet","Rose","Sky","Peach","Lime","Lagoon","Honey","Watermelon","Lilac","Cocoa"};
        for(int i=0;i<recipe.length;i++){
            await("Mix "+(i+1));
            for(char source:recipe[i].toCharArray()){
                tap(78+(source-'0')*140,948);
                if(i==0 && source=='1')capture("mix");
            }
            await("Mixed "+colors[i]);
            if(i==7)capture("sticker");
            tap(520,1118);
        }
        await("Colors 12");
        capture("book");
        tap(136,300);
        await("Mix 1");
        tap(78,948);tap(218,948);
        await("Mixed Orange");
        tap(160,1118);
        await("Paint 4");
        tap(360,640);
        await("Paint 5");
        capture("heart");
        launch();
        await("Paused");
        tap(360,635);
        await("Paint 5");
        tap(360,562);
        await("Paint 6");
        capture("continued");
    }
}
