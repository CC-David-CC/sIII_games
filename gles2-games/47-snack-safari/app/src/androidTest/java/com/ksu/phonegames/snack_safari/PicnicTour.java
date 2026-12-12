package com.ksu.phonegames.snack_safari;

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
public class PicnicTour extends InstrumentationTestCase {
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

    private void lift(int toX){
        long t=SystemClock.uptimeMillis();
        for(int i=0;i<=14;i++){
            MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),
                i==0?MotionEvent.ACTION_DOWN:i==14?MotionEvent.ACTION_UP:MotionEvent.ACTION_MOVE,
                358+(toX-358)*i/14,955-545*i/14,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getInstrumentation().sendPointerSync(e);
            e.recycle();SystemClock.sleep(31);
        }
        SystemClock.sleep(110);
    }
    public void testTour() throws Exception{
        launch();
        if(label().equals("Paused"))tap(360,610);
        await("Snack 1 0/2");
        capture("hello");
        lift(360);
        await("Snack 1 1/2");
        tap(66,66);await("Paused");
        capture("pause");
        tap(360,610);await("Snack 1 1/2");
        tap(90,1193);await("Snack 1 0/2");
        tap(360,390);tap(360,390);
        await("Feast 1");
        capture("feast");
        tap(410,1150);
        // One digit per animal. A leading B means select a pictured basket.
        String[] meals={"2","3","12","23","B2","B1","B0","B2","31","213",
            "421","B1","11","22","33","111","222","B1","44","333"};
        for(int i=1;i<meals.length;i++){
            String plan=meals[i];
            int n=i+1;
            if(plan.charAt(0)=='B'){
                await("Match "+n);
                if(i==4){
                    tap(126,960);await("Match 5");capture("count");
                }
                tap(126+234*(plan.charAt(1)-'0'),958);
            }else{
                int total=0;for(char c:plan.toCharArray())total+=c-'0';
                String title=(i<12?"Snack ":"Share ")+n+" ";
                await(title+"0/"+total);
                int[] x=plan.length()==1?new int[]{360}:plan.length()==2?
                     new int[]{190,530}:new int[]{130,360,590};
                if(i==9)capture("orders");
                if(i==12){
                    tap(190,400);tap(190,400);
                    await("Share 13 2/2");capture("oops");
                    tap(190,672);tap(190,672);
                    await("Share 13 0/2");
                }
                if(i==19){
                    tap(630,1180);
                    capture("sharing");
                }
                for(int turn=0;turn<6;turn++)for(int a=0;a<x.length;a++)
                    if(turn<plan.charAt(a)-'0')tap(x[a],415);
            }
            await("Feast "+n);
            if(i==19)capture("night");
            tap(428,1156);
        }
        await("Passport 20");
        capture("book");
        tap(360,1136);SystemClock.sleep(400);capture("surprise");
        tap(654,66);await("Passport 20");
        tap(118,246);await("Snack 1 0/2");
    }
}
