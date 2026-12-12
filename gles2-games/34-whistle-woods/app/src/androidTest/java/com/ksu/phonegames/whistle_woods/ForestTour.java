package com.ksu.phonegames.whistle_woods;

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

    static final String[] PLANS={"1","62","59d","1567","10451","510451",
        "5673267","159dea65","4512654012","1048cd95489d","512659a6215984","73267ba659a65123"};
    private void see(String s) {
        String actual=label();
        assertTrue(actual+" missing "+s,actual.contains(s));
    }
    private void touch(int x,int y){
        tap(2*x,2*y);
        SystemClock.sleep(190);
    }
    private void tile(int k){
        touch(72+k%4*72,190+k/4*72);
    }
    private void slide(){
        long t=SystemClock.uptimeMillis();
        for(int step=0;step<=5;step++){
            MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),step==0?0:step==5?1:2,
                288,380+step*29,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getInstrumentation().sendPointerSync(e);
            e.recycle();
            SystemClock.sleep(35);
        }
        SystemClock.sleep(225);
    }
    public void testRoutes() throws Exception{
        launch();
        capture("title");
        touch(51,369);
        for(int i=0;i<PLANS.length;i++){
            see("Route "+(i+1)+"  0 moves");
            capture("start"+i);
            if(i==1){
                tile(6);
                see("1 moves");
                touch(82,555);
                see("0 moves");
                touch(258,553);
                SystemClock.sleep(260);
                see("glowing");
                capture("hint");
                touch(312,42);
                see("Paused");capture("pause");
                touch(176,331);
                see("0 moves");
            }
            if(i==3){
                tile(0);see("0 moves");
            }
            if(i==0)slide();
            else for(char k:PLANS[i].toCharArray())tile(Character.digit(k,16));
            see("Riding");
            if(i==0 || i==11){
                SystemClock.sleep(950);
                capture("ride"+i);
            }else touch(262,557);
            for(int j=0;j<40;j++){
                if(label().startsWith("Arrived"))break;
                SystemClock.sleep(220);
            }
            see("Arrived "+(i+1)+" ");
            see(i==1?"1 stars":"3 stars");
            capture("arrived"+i);
            touch(175,336);
        }
        see("Whistle Woods");
        capture("stars");
    }
}
