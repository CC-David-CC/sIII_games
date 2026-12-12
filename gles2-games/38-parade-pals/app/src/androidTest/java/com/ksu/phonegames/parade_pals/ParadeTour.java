package com.ksu.phonegames.parade_pals;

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
public class ParadeTour extends InstrumentationTestCase {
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

    private void key(int x,int y){
        tap(x*2,y*2);
        SystemClock.sleep(155);
    }
    private void waitFor(String text,long timeout){
        long end=SystemClock.uptimeMillis()+timeout;
        do{
            if(label().equals(text))return;
            SystemClock.sleep(40);
        }while(SystemClock.uptimeMillis()<end);
        assertEquals(text,label());
    }
    public void testBand() throws Exception{
        launch();
        assertEquals("Practice songs",label());
        capture("menu");
        key(62,591);
        key(180,222);
        waitFor("Wait 1 circle",11000);
        capture("practice");
        key(139,550);
        assertEquals("Wait 1 circle",label());
        key(307,35);
        assertEquals("Paused",label());
        key(181,332);
        assertEquals("Wait 1 circle",label());
        key(45,550);
        waitFor("Wait 2 star",3300);
        key(137,550);
        key(307,35);
        key(177,526);
        key(58,590);
        key(182,506);
        assertEquals("Parade songs",label());
        key(180,226);
        String[] score={"01100011","02122120","001210120012","0103231032321230","01232101303212313210"};
        String[] shapes={"circle","star","diamond","heart"};
        // The target lights up 43% of a beat before the note. Leave
        // room for polling and input delivery and aim for the beat itself.
        int[] beatMs={920,790,720,640,565};
        for(int i=0;i<5;i++){
            String song=score[i];
            if(i==2||i==4){
                waitFor("Listen 1",6000);
                capture("listen"+(i+1));
            }
            for(int n=0;n<song.length();n++){
                int part=song.charAt(n)-'0';
                waitFor("Play "+(n+1)+" "+shapes[part],8500);
                SystemClock.sleep(beatMs[i]*36/100);
                press(96+176*part,1090,62);
            }
            waitFor("Finish "+(i+1)+"|"+song.length()+"|"+song.length(),3500);
            if(i==4)capture("finale");
            else key(180,333);
        }
        launch();
        capture("records");
    }
}
