package com.ksu.phonegames.pocket_nonogram;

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
public class StitchTour extends InstrumentationTestCase {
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

    private static final String[] PICTURES={
        "01010 11111 11111 01110 00100",
        "00100 01110 00100 11111 00100",
        "10110 01101 11011 01101 10110",
        "11001 10101 01110 01010 10001",
        "101101 111111 011110 001100 101100 011100",
        "001000 001100 101110 101111 111111 011110",
        "000000 111110 111101 111101 111110 011000",
        "000010 011011 111110 101111 111110 011100",
        "0001000 0011100 0111110 1111111 0110110 0110110 0110110",
        "1000001 1100011 1111111 1011101 1111111 0111110 0011100",
        "0001000 0111110 1111111 1011101 0001000 0101000 0111000",
        "0100010 0010100 0111110 1101011 1111111 1010101 0100010"
    };
    private void stroke(int row,int start,int end,int n,boolean cancel){
        int size=270/n;
        int x=152+size+start*size*2,y=312+size+row*size*2;
        if(start==end){tap(x,y);return;}
        int steps=2*(end-start);
        long t=SystemClock.uptimeMillis();
        for(int i=0;i<=steps;i++){
            int action=i==0?0:i<steps?2:cancel?3:1;
            MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),action,x+i*size,y,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getInstrumentation().sendPointerSync(e);e.recycle();
            SystemClock.sleep(39);
        }
    }
    public void testPictures()throws Exception{
        launch();
        tap(100,285);
        capture("album");
        tap(360,892);
        SystemClock.sleep(280);
        capture("lesson");
        stroke(0,0,0,5,false);
        tap(515,1070);
        stroke(4,4,4,5,false);
        assertTrue(label(),label().endsWith("1000000000000000000000002"));
        capture("corners");
        tap(480,1190);
        SystemClock.sleep(150);
        capture("correction");
        tap(155,1188);tap(155,1188);
        stroke(1,0,4,5,true);
        assertTrue(label(),label().endsWith("0000000000000000000000000"));
        tap(460,1184);
        SystemClock.sleep(200);
        capture("hint");
        tap(620,71);tap(191,980);
        SystemClock.sleep(240);
        stroke(1,0,4,5,false);
        tap(620,71);tap(517,981);
        SystemClock.sleep(220);
        tap(360,893);
        SystemClock.sleep(240);
        assertTrue(label(),label().endsWith("0000011111000000000000000"));
        tap(620,71);tap(191,980);
        for(int stage=0;stage<12;stage++){
            String[] rows=PICTURES[stage].split(" ");
            if(stage==11)SystemClock.sleep(3400);
            int n=rows.length;
            SystemClock.sleep(250);
            for(int i=0;i<n;i++){
                for(int j=0;j<n;j++)if(rows[i].charAt(j)=='1'){
                    int start=j;
                    while(j+1<n && rows[i].charAt(j+1)=='1')j++;
                    stroke(i,start,j,n,false);
                }
                if(i==n/2 && stage%3==2)capture("progress"+stage);
            }
            SystemClock.sleep(280);
            assertTrue(label(),label().startsWith("Complete"));
            capture("reveal"+stage);
            if(stage<11)tap(360,846);
        }
        tap(510,986);
        SystemClock.sleep(200);
        capture("completed");
    }
}
