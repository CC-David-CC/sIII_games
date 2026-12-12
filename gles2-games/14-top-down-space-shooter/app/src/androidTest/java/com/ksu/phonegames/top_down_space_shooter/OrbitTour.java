package com.ksu.phonegames.top_down_space_shooter;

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
public class OrbitTour extends InstrumentationTestCase {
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

    private String until(String prefix,int seconds){
        long stop=SystemClock.uptimeMillis()+seconds*1000;
        String s;
        do{
            s=label();
            if(s.startsWith(prefix))return s;
            SystemClock.sleep(100);
        }while(SystemClock.uptimeMillis()<stop);
        throw new AssertionError(prefix+" instead saw "+s);
    }
    private void sweep(int wave,boolean snap)throws Exception{
        long start=SystemClock.uptimeMillis(),end=start;
        int pos=360;
        send(start,0,pos);
        boolean shot=false;
        for(int n=0;n<1200;n++){
            end=SystemClock.uptimeMillis();
            long age=end-start;
            pos=(int)(60+Math.abs((age*.15*2)%1200-600));
            send(start,2,pos);
            if(snap && age>2050 && !shot){
                capture("field"+wave);
                shot=true;
            }
            if(n%5==0 && !label().startsWith("Wave "+wave+"|"))break;
            SystemClock.sleep(32);
        }
        send(start,1,pos);
        SystemClock.sleep(210);
    }
    private void send(long start,int action,int px){
        MotionEvent e=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,px,1170,0);
        e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        getInstrumentation().sendPointerSync(e);e.recycle();
    }
    public void testSector()throws Exception{
        launch();
        capture("menu");
        tap(213,827);
        tap(350,1020);
        until("Wave 2",3);
        SystemClock.sleep(3150);
        capture("warning");
        until("Ship lost",28);
        capture("lost");
        tap(360,883);
        assertTrue(until("Wave 2",3).contains("Lives 3"));
        tap(628,60);until("Paused",2);
        capture("pause");
        tap(360,1022);
        tap(360,600);
        for(int i=1;i<=5;i++){
            until("Wave "+i,3);
            sweep(i,true);
            String s=label();
            assertTrue(s,s.startsWith(i==5?"Sector clear":"Wave clear"));
            capture("clear"+i);
            if(i<5)tap(360,740);
        }
        tap(360,886);
        String s=until("Wave 1",3);
        assertTrue(s,s.contains("Lives 3") && s.contains("0 / 6"));
        capture("reset");
    }
}
