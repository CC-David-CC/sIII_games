package com.ksu.phonegames.the_lantern_map;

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
public class MapTour extends InstrumentationTestCase {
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
        SystemClock.sleep(390);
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
    public void testStorybook() throws Exception {
        launch();
        await("Map 0");
        capture("map");
        int[][] items={{67,247,282,161,230,370},{226,142,76,304,295,380},{277,282,63,150,158,353}};
        String[] songs={"021","102","1220","2012","00212","21001"};
        int[][] craft={{180,327,179,274,180,315},{180,373,180,339,180,291},
            {108,283,180,210,250,264},{180,371,200,300,170,255},
            {166,331,180,221,243,234},{180,350,180,296,180,360}};
        for(int r=0;r<6;r++){
            int book=r/2;
            if(r%2==0){
                tap(346,756+188*book);
                await("Find 0");
                capture("search"+book);
                for(int i=0;i<3;i++){
                    tap(items[book][2*i]*2,items[book][2*i+1]*2);
                    if(i<2)await("Find "+(i+1));
                }
            }
            await("Choose");
            if(book==0 && r==0)capture("choice");
            tap(r%2==0?188:532,1140);
            await("Song 0");
            if(r==0){
                tap(360,570);
                SystemClock.sleep(750);
                tap(360,1150);
                await("Song 0");
                tap(644,70);
                await("Paused");
                tap(360,449);
                await("Song 0");
            }
            for(int i=0;i<songs[r].length();i++){
                await("Song "+i);
                if(r==3 && i==2)capture("tune");
                tap(136+224*(songs[r].charAt(i)-'0'),1150);
            }
            for(int i=0;i<3;i++){
                await("Make "+i);
                if(i==1 && r==5)capture("snow");
                tap(craft[r][2*i]*2,craft[r][2*i+1]*2);
            }
            await("Ending "+r);
            SystemClock.sleep(740);
            capture("ending"+r);
            if(r%2==0)tap(186,1150);
            else {
                tap(534,1150);
                await("Map "+(r+1));
            }
        }
        capture("stamps");
    }
}
