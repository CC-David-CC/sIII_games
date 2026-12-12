package com.ksu.phonegames.pocket_pinball;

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
public class PinTour extends InstrumentationTestCase {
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

    private int held;
    private long start;
    private final int[] x = {132, 360, 596};

    private void event(int action, int mask, int changed) {
        int n = Integer.bitCount(mask);
        MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[n];
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[n];
        int index = 0;
        for (int i = 0; i < 3; i++) {
            if ((mask & (1<<i)) == 0) continue;
            props[index] = new MotionEvent.PointerProperties();
            props[index].id = i;
            props[index].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coords[index] = new MotionEvent.PointerCoords();
            coords[index].x = x[i];
            coords[index].y = 1150;
            coords[index].pressure = 1;
            coords[index].size = 1;
            if (changed == i) action |= index << MotionEvent.ACTION_POINTER_INDEX_SHIFT;
            index++;
        }
        long time = SystemClock.uptimeMillis();
        if (action == MotionEvent.ACTION_DOWN) start = time;
        MotionEvent e = MotionEvent.obtain(start,time,action,n,props,coords,0,0,1,1,0,0,
            InputDevice.SOURCE_TOUCHSCREEN,0);
        getInstrumentation().sendPointerSync(e);
        e.recycle();
    }

    private void flippers(int next) {
        for (int i = 0; i < 3; i++) {
            int bit = 1<<i;
            if ((held & bit) != 0 && (next & bit) == 0) {
                event(held == bit ? MotionEvent.ACTION_UP : MotionEvent.ACTION_POINTER_UP,held,i);
                held ^= bit;
            }
        }
        for (int i = 0; i < 3; i++) {
            int bit = 1<<i;
            if ((held & bit) == 0 && (next & bit) != 0) {
                event(held == 0 ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_POINTER_DOWN,held|bit,i);
                held |= bit;
            }
        }
    }

    private void key(int a,int b){
        tap(a*2,b*2);
        SystemClock.sleep(160);
    }
    private void expect(String text,long millis){
        long end=SystemClock.uptimeMillis()+millis;
        while(SystemClock.uptimeMillis()<end){
            if(label().equals(text))return;
            SystemClock.sleep(100);
        }
        assertEquals(text,label());
    }
    public void testPinball() throws Exception{
        launch();
        if(label().equals("Practice tables"))key(180,510);
        capture("tables");
        key(180,515);
        key(180,190);
        key(180,590);
        flippers(5);
        SystemClock.sleep(350);
        capture("both");
        flippers(4);
        SystemClock.sleep(350);
        capture("right");
        flippers(0);
        key(308,35);
        assertEquals("Paused",label());
        key(180,371);
        key(308,35);
        key(180,504);
        assertEquals("Practice tables",label());
        key(180,512);
        key(180,380);
        for(int n=0;n<3;n++){
            key(180,590);
            expect(n==2?"Out of balls":"Launch 4",5200);
        }
        capture("loss");
        key(180,438);
        expect("Launch 4",400);
        key(308,35);
        key(180,504);
        key(180,193);
        int[] hand={1,4,1,1,4};
        int[][] shots={
            {65,238,250,248},
            {221,193,84,158},
            {130,120,224,172},
            {73,170,258,196,155,300},
            {87,240,203,265,121,344}
        };
        for(int i=0;i<5;i++){
            expect("Launch "+(i+1),500);
            key(180,590);
            for(int k=0;k<shots[i].length;k+=2){
                flippers(hand[i]);
                expect("Caught "+(3-(shots[i].length-k)/2),9000);
                flippers(0);
                if(k==0)capture("catch"+(i+1));
                key(shots[i][k],shots[i][k+1]);
            }
            expect("Clear "+(i+1),3500);
            if(i==4)capture("win");
            key(180,i==4?506:371);
        }
        assertEquals("Pocket Pinball",label());
        launch();
        capture("records");
    }
}
