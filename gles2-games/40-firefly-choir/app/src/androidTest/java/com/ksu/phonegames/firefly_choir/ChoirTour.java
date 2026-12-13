package com.ksu.phonegames.firefly_choir;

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
public class ChoirTour extends InstrumentationTestCase {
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

    private void await(String want)throws Exception{
        long end=SystemClock.uptimeMillis()+15000;
        while(SystemClock.uptimeMillis()<end){
            if(label().equals(want))return;
            SystemClock.sleep(90);
        }
        fail("Expected "+want+", saw "+label());
    }
    private void song(String notes){
        for(char key:notes.toCharArray()){
            int i=key-'0';
            tap(184+352*(i%2),470+300*(i/2));
            SystemClock.sleep(120);
        }
    }
    private void openBook(boolean puzzle)throws Exception{
        tap(puzzle?540:170,1190);
        await("Songbook");
        tap(132,300);
    }
    public void testTour() throws Exception{
        launch();
        capture("pond");
        song("0231");
        capture("music");
        tap(132,1070);
        await("Watch and listen");
        tap(600,76);
        await("Menu");
        capture("menu");
        tap(360,325);
        await("Free play");
        tap(580,1070);
        await("Your turn");
        song("1");
        capture("help");
        song("0231");
        await("Finished");
        capture("duet");
        tap(360,1070);
        await("Free play");
        openBook(false);
        String[] echoes={"0","2","01","33","120","302","0123","2032","10023","32102","023210","231013","3022013","20231031","103221032"};
        for(int i=0;i<echoes.length;i++){
            await("Your turn");
            if(i==0){
                tap(160,1190);tap(360,1070);
                await("Watch and listen");
                await("Your turn");
                tap(160,1190);
            }
            if(i==8)capture("echo");
            song(echoes[i]);
            await("Finished");
            if(i==14)capture("longest");
            tap(360,1070);
        }
        await("Songbook");
        capture("album");
        tap(360,1150);
        await("Menu");
        tap(360,470);
        await("Free play");
        openBook(true);
        String[] loops={"01","32","12","001","232","110","012","303","210","0221","3012","3132","02113","23301","32100"};
        for(int i=0;i<loops.length;i++){
            await("What comes next?");
            if(i==9)capture("pattern");
            song(loops[i].substring(loops[i].length()-1));
            await("Finished");
            tap(360,1070);
        }
        await("Songbook");
        capture("patterns");
        launch();
        await("Free play");
        tap(580,1070);
        await("Your turn");
        song("0231");
        await("Finished");
        tap(360,1070);
        await("Free play");
        song("2");
        tap(580,1070);
        await("Your turn");
        song("02312");
        await("Finished");
        capture("longerTune");
    }
}
