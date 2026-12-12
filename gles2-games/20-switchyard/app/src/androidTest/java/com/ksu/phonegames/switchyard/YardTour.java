package com.ksu.phonegames.switchyard;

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
public class YardTour extends InstrumentationTestCase {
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

    static final int[][] TIMES={
        {1100,6000,9700,16100},
        {2700,5000,9900,12400},
        {2600,4200,7800,9900,14200},
        {900,2900,6500,8300,14600,16500,18400},
        {850,5700,7100,9300,12900,14200,18900,20300,21900}
    };
    static final String[] KEYS={"1122","2112","21122","1331213","131221312"};
    private void see(String s){
        // On API 25 accessibility can briefly lose the active root after
        // taking a screenshot. Retry observations only, never input.
        String actual=label();
        for(int retry=0;retry<3 && actual.isEmpty();retry++){
            SystemClock.sleep(100);
            actual=label();
        }
        if(!actual.contains(s)){
            try{capture("unexpected");}catch(java.io.IOException ignored){}
        }
        assertTrue(actual+" missing "+s,actual.contains(s));
    }
    private void waitUntil(long t){
        long wait=t-SystemClock.uptimeMillis();
        if(wait>0)SystemClock.sleep(wait);
    }
    private void select(int i){
        tap(350,360+i*134);
        SystemClock.sleep(300);
        see("Ready");
    }
    private void pause(){
        tap(627,68);
        SystemClock.sleep(200);
        see("Paused");
    }
    private void play(int i,boolean slow)throws Exception{
        capture("ready"+i+(slow?"slow":""));
        long t=SystemClock.uptimeMillis();
        tap(360,1020);
        int w=i>=3?112:168;
        for(int j=0;j<TIMES[i].length;j++){
            waitUntil(t+Math.round(TIMES[i][j]/(slow?.60:1)));
            int key=KEYS[i].charAt(j)-'1';
            if(i==1)tap(260,key==0?766:520);
            else tap(24+w+2*w*key,1169);
            if(i==0 && j==0 && !slow){
                waitUntil(t+2700);
                tap(260,766);
                SystemClock.sleep(100);
                see("S1 Right locked");
                see("S1 held");
                capture("lock");
            }
            if(i==3 && j==3)capture("crossing");
        }
        for(int k=0;k<100;k++){
            SystemClock.sleep(300);
            String status=label();
            if(!status.isEmpty() && !status.startsWith("Running"))break;
        }
        see("Shift clear");
        see(TIMES[i].length+" flips");
        capture("clear"+i+(slow?"slow":""));
    }
    private void menu(){
        tap(520,789);
        SystemClock.sleep(210);
        see("Switchyard");
    }
    public void testDispatch()throws Exception{
        launch();
        capture("menu");
        select(0);
        tap(360,1020);
        SystemClock.sleep(1100);
        pause();
        capture("pause");
        tap(350,651);
        SystemClock.sleep(300);
        see("Running");
        pause();
        tap(170,794);
        SystemClock.sleep(340);
        see("Ready");
        for(int i=0;i<5;i++){
            if(i>0){
                tap(360,642);
                SystemClock.sleep(300);
                see("Ready");
            }
            play(i,false);
        }
        menu();
        capture("best");
        select(2);
        tap(260,766);
        tap(360,1020);
        SystemClock.sleep(6700);
        see("Track conflict");
        capture("conflict");
        menu();
        select(0);
        tap(360,1020);
        SystemClock.sleep(11000);
        see("Wrong depot");
        capture("wrong");
        tap(166,796);
        tap(360,644);
        SystemClock.sleep(300);
        see("Ready");
        play(0,true);
    }
}
