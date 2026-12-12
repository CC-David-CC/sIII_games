package com.ksu.phonegames.crate_keeper;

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
public class KeeperTour extends InstrumentationTestCase {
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

    private void step(char c,boolean swipe){
        int i="URDL".indexOf(c);
        if(!swipe)tap(107+168*i,1024);
        else{
            long down=SystemClock.uptimeMillis();
            int dx=(i==1?1:i==3?-1:0),dy=(i==0?-1:i==2?1:0);
            for(int k=0;k<=4;k++){
                MotionEvent e=MotionEvent.obtain(down,SystemClock.uptimeMillis(),k==0?0:k==4?1:2,
                    360+dx*k*37,540+dy*k*37,0);
                e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
                getInstrumentation().sendPointerSync(e);e.recycle();
                SystemClock.sleep(28);
            }
        }
        SystemClock.sleep(117);
    }
    private void restart(){
        tap(624,60);
        SystemClock.sleep(180);
        assertTrue(label().startsWith("Paused"));
        tap(360,850);
        SystemClock.sleep(200);
        assertTrue(label().startsWith("0 moves"));
    }
    public void testRooms()throws Exception {
        String[] paths={"RDUUU","RDULLU","DRUURDRDL","UUURULRDDRRURDD","ULURRRDDDLLLDLUUU",
            "UURDLDRRRUULLLDLUU","LULURRUURRDLDDULUDLDDRR","UUURRRRDDLURRUUDLLLLDLUU",
            "UULLUDRRRUULLLLRDDRRDDLDLUUUUDRRRUULLL"};
        launch();
        capture("menu");
        tap(105,410);tap(360,979);
        SystemClock.sleep(250);
        step('R',true);step('D',true);step('D',true);
        assertTrue(label(),label().startsWith("2 moves") && label().contains("1 / 2"));
        capture("dock");
        tap(130,1171);SystemClock.sleep(200);
        assertTrue(label(),label().startsWith("1 move ") && label().contains("0 / 2"));
        capture("undo");
        tap(360,1171);SystemClock.sleep(200);
        assertTrue(label(),label().contains("1 / 2"));
        restart();
        for(char c:"DRR".toCharArray())step(c,false);
        assertTrue(label(),label().contains("Stuck"));
        capture("stuck");
        tap(573,1170);SystemClock.sleep(200);
        assertTrue(label(),label().startsWith("2 moves") && label().contains("Trapping push undone"));
        tap(360,1171);SystemClock.sleep(200);
        assertTrue(label(),label().contains("Stuck"));
        tap(130,1171);SystemClock.sleep(200);
        assertFalse(label().contains("Stuck"));
        tap(573,1170);SystemClock.sleep(170);
        assertTrue(label(),label().contains("Hint"));
        capture("hint");
        restart();
        for(int n=0;n<9;n++){
            String path=paths[n];
            SystemClock.sleep(240);
            capture("map"+n);
            for(char c:path.toCharArray())step(c,n%2==0);
            SystemClock.sleep(350);
            assertEquals("Delivered|"+path.length(),label());
            capture("done"+n);
            if(n<8)tap(350,716);
        }
        tap(350,993);
        SystemClock.sleep(240);
        capture("records");
    }
}
