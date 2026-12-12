package com.ksu.phonegames.river_crossing;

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
public class MarshTour extends InstrumentationTestCase {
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
        if(!swipe)tap(102+172*i,1166);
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
    private void see(String expected){
        String actual=label();
        assertTrue(actual+" missing "+expected,actual.contains(expected));
    }
    private void courses(){
        tap(520,790);
        SystemClock.sleep(230);
        see("River Crossing");
    }
    private void select(int i){
        tap(360,354+i*136);
        SystemClock.sleep(300);
        see("Playing");
        see("0 hops");
    }
    private void pause(){
        tap(620,66);
        SystemClock.sleep(180);
        see("Paused");
    }
    private void cross(String route,boolean swipe,int ms)throws Exception{
        long t=SystemClock.uptimeMillis();
        for(int i=0;i<route.length();i++){
            long until=t+i*ms-SystemClock.uptimeMillis();
            if(until>0)SystemClock.sleep(until);
            step(route.charAt(i),swipe);
        }
        SystemClock.sleep(430);
        see("Clear");
        see(route.length()+" hops");
    }
    public void testMarsh() throws Exception{
        launch();
        capture("courses");
        String[] routes={"UUUUUUUU","UUUUUUUUL","UUUUUUUUR","UUUUUUUUL","UUURRUUUUU"};
        select(0);
        for(int i=0;i<routes.length;i++){
            capture("start"+i);
            cross(routes[i],i%2==0,800);
            capture("clear"+i);
            if(i<4){
                tap(340,640);
                SystemClock.sleep(300);
                see("Playing");
                see("0 hops");
            }
        }
        courses();
        capture("records");
        select(0);
        step('U',false);
        SystemClock.sleep(4750);
        step('U',false);
        SystemClock.sleep(120);
        see("Missed the log");
        capture("water");
        SystemClock.sleep(1500);
        see("row 1");
        pause();
        tap(195,788);
        SystemClock.sleep(320);
        see("0 hops");
        pause();
        courses();
        select(4);
        step('U',true);
        SystemClock.sleep(3330);
        see("Drifted");
        capture("drift");
        pause();
        courses();
        select(1);
        for(int i=0;i<3;i++){
            step('U',false);
            SystemClock.sleep(5460);
            see("Hit by a car");
            see(2-i==1 ? "1 life" : (2-i)+" lives");
        }
        see("Lost");
        capture("traffic");
        tap(190,790);
        SystemClock.sleep(240);
        see("Practice");
        pause();
        courses();
        select(0);
        see("Practice");
        step('U',false);
        SystemClock.sleep(1050);
        step('U',false);
        SystemClock.sleep(140);
        see("row 2 tile 5");
        capture("ride");
        SystemClock.sleep(1810);
        see("row 2 tile 6");
        capture("carried");
        step('U',false);
        SystemClock.sleep(210);
        see("row 3");
        String stopped=label();
        SystemClock.sleep(1480);
        assertEquals(stopped,label());
        capture("bank");
        pause();
        capture("paused");
        tap(190,788);
        SystemClock.sleep(300);
        cross(routes[0],false,1290);
        capture("practice");
    }
}
