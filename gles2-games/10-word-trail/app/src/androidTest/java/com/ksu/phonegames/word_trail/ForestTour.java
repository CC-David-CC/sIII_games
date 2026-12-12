package com.ksu.phonegames.word_trail;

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
public class ForestTour extends InstrumentationTestCase {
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

    private final String[] routes={"012 456 9ae","0126 548 263","0123 048 326","0123 0459 489",
        "fa6b c851 4125","015a 236b a58c","6be9 01452 7a9c","5a614 85273 debf",
        "9ebf 73625 d8c94","feb7 cd89e 25a614","410 526bea 7258d9","fbea69 721450 698521"};
    private void send(long t,int a,int x,int y){
        MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),a,x,y,0);
        e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        getInstrumentation().sendPointerSync(e);e.recycle();
    }
    private void trace(String route,int delay,boolean cancel)throws Exception{
        long t=SystemClock.uptimeMillis();
        int x=0,y=0;
        for(int i=0;i<route.length();i++){
            int k=Character.digit(route.charAt(i),16);
            int xx=120+k%4*160,yy=422+k/4*160;
            if(i>0 && delay>15)for(int j=1;j<4;j++){
                send(t,2,x+(xx-x)*j/4,y+(yy-y)*j/4);
                SystemClock.sleep(delay);
            }
            x=xx;y=yy;
            send(t,i==0?0:2,x,y);
            SystemClock.sleep(delay);
        }
        if(route.equals("fbea69"))capture("long");
        send(t,cancel?3:1,x,y);
        SystemClock.sleep(150);
    }
    public void testTrails()throws Exception{
        launch();tap(105,449);
        capture("map");
        tap(350,1055);
        SystemClock.sleep(380);
        capture("practice");
        tap(118,325);
        trace("012f",12,false);
        assertTrue(label(),label().startsWith("0 / 3|Connect"));
        trace("012",30,true);
        assertTrue(label(),label().startsWith("0 / 3"));
        trace("01012",24,false);
        trace("012",12,false);
        assertTrue(label(),label().startsWith("1 / 3|Already"));
        capture("duplicate");
        tap(620,62);
        SystemClock.sleep(220);
        assertTrue(label().startsWith("Paused"));
        tap(360,740);
        trace("456",32,false);trace("9ae",45,false);
        assertTrue(label(),label().startsWith("Trail clear"));
        tap(360,743);
        for(int i=0;i<routes.length;i++){
            SystemClock.sleep(200);
            for(String r:routes[i].split(" "))trace(r,38,false);
            assertEquals("Trail clear|3",label());
            capture("win"+i);
            if(i<11)tap(360,745);
        }
        tap(360,996);SystemClock.sleep(300);capture("records");
    }
}
