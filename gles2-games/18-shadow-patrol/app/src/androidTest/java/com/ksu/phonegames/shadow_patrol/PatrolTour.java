package com.ksu.phonegames.shadow_patrol;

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
public class PatrolTour extends InstrumentationTestCase {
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
        SystemClock.sleep(190);
    }
    private void square(int i){
        key(42+46*(i%7),149+46*(i/7));
    }
    private void path(int start,String route){
        int i=start;
        for(char c:route.toCharArray()){
            if(c=='W')key(64,580);
            else{
                i+=new int[]{-7,1,7,-1}["URDL".indexOf(c)];
                square(i);
            }
        }
    }
    public void testRooms() throws Exception{
        launch();
        assertEquals("Shadow Patrol",label());
        capture("rooms");
        key(180,182);
        square(24);
        square(0);
        assertEquals("Room 1|0|false",label());
        capture("first");
        key(179,581);
        assertEquals("Forecast",label());
        capture("preview");
        key(180,581);
        key(304,40);
        assertEquals("Paused",label());
        key(180,333);
        path(45,"UL");
        assertEquals("Lit",label());
        capture("alarm");
        key(65,582);
        path(45,"UUR");
        assertEquals("Swept",label());
        capture("swept");
        key(179,583);
        path(45,"UL");
        assertEquals("Lit",label());
        key(179,583);
        assertEquals("Room 1|1|false",label());
        key(301,582);
        assertEquals("Room 1|0|false",label());
        key(304,40);
        key(180,462);
        path(45,"RRRUUUUUULLL");
        assertEquals("Escaped|12|false",label());
        capture("exit");
        key(180,400);
        int[] start={45,43,47,44,45,47};
        String[] route={"LLRRURUURURUULLL","RUUWDDRUDRRRUUUUUUL","LLLLLURRRRUUURRUUWLLLLL",
            "RRRRUUUUUULL","UUURWLLLURURU","WRUUUUUUWWDLLDLLUURLL"};
        for(int n=0;n<6;n++){
            assertEquals("Room "+(n+1)+"|0|false",label());
            if(n==5)capture("vault");
            path(start[n],route[n]);
            assertEquals("Escaped|"+route[n].length()+"|true",label());
            if(n==5)capture("sealed");
            key(180,333);
        }
        assertEquals("Shadow Patrol",label());
        launch();
        capture("records");
        key(180,482);
        assertEquals("Room 6|0|false",label());
    }
}
