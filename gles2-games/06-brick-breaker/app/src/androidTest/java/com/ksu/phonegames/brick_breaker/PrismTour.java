package com.ksu.phonegames.brick_breaker;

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
public class PrismTour extends InstrumentationTestCase {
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

    private long clock(){return SystemClock.uptimeMillis();}
    private String waitFor(String prompt) {
        long limit=clock()+5000;
        String s;
        do{
            s=label();
            if(s.contains(prompt))return s;
            SystemClock.sleep(85);
        }while(clock()<limit);
        throw new AssertionError(prompt+" missing: "+s);
    }
    private void drag(int from,int to) {
        long t=clock();
        for(int i=0;i<=6;i++){
            MotionEvent e=MotionEvent.obtain(t,clock(),i==0?0:i==6?1:2,from+(to-from)*i/6,1160,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getInstrumentation().sendPointerSync(e);
            e.recycle();
            SystemClock.sleep(21);
        }
    }
    private void loseBall(){
        tap(347,1188);
        String s=waitFor("Catch ");
        int x=Integer.parseInt(s.substring(s.lastIndexOf(' ')+1));
        tap(x<180?620:100,1170);
    }
    public void testWalls() throws Exception {
        launch();
        capture("menu");
        tap(360,854);
        waitFor("Serve");
        capture("guide");
        drag(360,318);
        loseBall();
        String gap=waitFor("Serve");
        assertTrue(gap,gap.startsWith("23 tiles"));
        capture("gap");
        drag(610,318);
        loseBall();
        assertTrue(waitFor("Serve").startsWith("22 tiles"));
        loseBall();
        waitFor("Out of lives");
        capture("lost");
        tap(360,872);
        for(int stage=1;stage<=5;stage++){
            waitFor("Serve");
            tap(330,1150);
            if(stage==1){
                SystemClock.sleep(380);
                tap(623,66);
                waitFor("Paused");
                capture("pause");
                tap(340,746);
            }
            finishWall(stage);
            if(stage<5)tap(360,743);
        }
        tap(360,998);
        tap(360,1007);
        waitFor("Practice");
        loseBall();
        waitFor("Serve");
        capture("practice");
        finishWall(0);
    }
    private void finishWall(int stage) throws Exception {
        long limit=clock()+(stage==0?160000:100000);
        int aimed=-1;
        int at=360;
        boolean snapped=false;
        while(clock()<limit){
            String s=label();
            if(s.startsWith("Wall cleared"))break;
            if(s.contains("Serve")){
                tap(360,1170);
            }else if(s.contains("Catch ")){
                int goal=Integer.parseInt(s.substring(s.lastIndexOf(' ')+1))*2;
                if(goal!=aimed){
                    SystemClock.sleep(135);
                    drag(at,goal);
                    at=goal;
                    aimed=goal;
                }
            }else if(s.contains("flight")){
                if(!snapped && aimed>=0){
                    capture("rally"+stage);
                    snapped=true;
                }
                aimed=-1;
            }
            SystemClock.sleep(40);
        }
        waitFor("Wall cleared");
        capture(stage==0?"practiceClear":"clear"+stage);
    }
}
