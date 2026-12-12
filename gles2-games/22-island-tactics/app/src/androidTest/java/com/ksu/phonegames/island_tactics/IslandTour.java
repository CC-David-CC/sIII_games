package com.ksu.phonegames.island_tactics;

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
public class IslandTour extends InstrumentationTestCase {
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
        tap(2*x,2*y);
        SystemClock.sleep(110);
    }
    private void square(int tile){
        key(45+54*(tile%6),156+54*(tile/6));
    }
    private void route(String path,boolean solo){
        for(String pair:path.split(" ")){
            String[] p=pair.split("-");
            square(Integer.parseInt(p[0]));
            square(Integer.parseInt(p[1]));
            SystemClock.sleep(solo?1080:170);
        }
    }
    public void testCup() throws Exception{
        launch();
        key(90,200);
        assertEquals("Islands|1",label());
        capture("menu");
        key(264,440);
        square(28);
        assertEquals("Island 1|0|Red|pick",label());
        square(7);
        square(9);
        assertEquals("Island 1|0|Red|B2",label());
        capture("hill");
        key(305,38);
        assertEquals("Paused",label());
        key(180,340);
        assertEquals("Island 1|0|Red|B2",label());
        square(8);
        square(28);
        SystemClock.sleep(920);
        assertEquals("Island 1|2|Red|pick",label());
        key(261,582);
        assertEquals("Island 1|0|Red|pick",label());
        key(305,38);
        key(180,475);
        key(88,440);
        route("7-1 1-2 2-1 1-6",true);
        assertEquals("Blue wins|0|1",label());
        capture("loss");
        key(180,340);
        String[] paths={
            "7-19 19-31 31-33 33-35",
            "1-3 3-4 4-11 11-23 23-35",
            "25-13 13-1 1-3 3-5",
            "6-18 18-25 25-31 31-33 33-35",
            "24-25 25-26 26-20 20-22 22-23 23-11 11-5",
            "1-2 2-9 9-15 15-21 21-27 27-28 28-35"
        };
        for(int i=0;i<6;i++){
            assertEquals("Island "+(i+1)+"|0|Red|pick",label());
            if(i==5)capture("narrows");
            route(paths[i],true);
            assertEquals("Red wins|1|0",label());
            if(i<5)key(180,340);
        }
        capture("solo");
        key(180,475);
        key(90,200);
        key(180,505);
        route("7-19 28-21 19-31 21-14 31-33 14-2 33-35",false);
        assertEquals("Red wins|1|0",label());
        key(180,340);
        assertEquals("Island 2|0|Blue|pick",label());
        capture("opener");
        route("29-17 1-3 17-11 3-4 11-5 4-10 5-3 10-16 3-1 16-22 1-0",false);
        assertEquals("Blue wins|1|1",label());
        key(180,340);
        route("25-13 10-22 13-1 22-20 1-3 20-25 3-5",false);
        assertEquals("Red wins|2|1",label());
        capture("cup");
        launch();
        capture("records");
    }
}
