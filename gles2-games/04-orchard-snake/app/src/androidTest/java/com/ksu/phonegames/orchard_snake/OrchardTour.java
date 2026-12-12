package com.ksu.phonegames.orchard_snake;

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
public class OrchardTour extends InstrumentationTestCase {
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

    void swipe(char key){
        int dx=key=='R'?1:key=='L'?-1:0;
        int dy=key=='D'?1:key=='U'?-1:0;
        long start=SystemClock.uptimeMillis();
        for(int i=0;i<=4;i++){
            MotionEvent e=MotionEvent.obtain(start,SystemClock.uptimeMillis(),
                i==0?MotionEvent.ACTION_DOWN:i==4?MotionEvent.ACTION_UP:MotionEvent.ACTION_MOVE,
                360+dx*i*36,580+dy*i*36,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getInstrumentation().sendPointerSync(e);
            e.recycle();
            SystemClock.sleep(19);
        }
    }
    public void testOrchards() throws Exception {
        launch();
        for(int i=0;i<3 && !label().equals("Orchard 1");i++)tap(643,665);
        capture("map");
        tap(360,948);
        SystemClock.sleep(450);
        swipe('L');
        SystemClock.sleep(2450);
        capture("fruit");
        SystemClock.sleep(2000);
        assertEquals("Crash",label());
        capture("fence");
        tap(360,842);
        SystemClock.sleep(350);
        tap(645,78);
        assertEquals("Paused",label());
        tap(360,710);
        // Learned paths. Time each new swipe from the visible move counter.
        String[] paths={"RRDDLLLLUUUURRRRRDDDDDLLLLLLUUUUUU",
            "RRRUUULLLLLLDDDDDRRRRURRDDLLLLLUUU",
            "RRRUUUULLLLLDDDLDDDRRRRDDRRUUUULLLLU"};
        for(int n=0;n<3;n++){
            if(n>0)tap(360,948);
            String path=paths[n];
            int last=-1;
            long until=SystemClock.uptimeMillis()+30000;
            String state="";
            while(SystemClock.uptimeMillis()<until){
                state=label();
                if(state.equals("Harvest") || state.equals("Crash"))break;
                if(state.startsWith("Move ")){
                    int i=Integer.parseInt(state.split(" ")[1]);
                    if(i!=last && i>0 && i<path.length() && path.charAt(i)!=path.charAt(i-1)){
                        SystemClock.sleep(85);
                        if(n==1)tap(90+180*"LUDR".indexOf(path.charAt(i)),1125);
                        else swipe(path.charAt(i));
                    }
                    last=i;
                }
                SystemClock.sleep(48);
            }
            capture("result"+n);
            assertEquals("Harvest",state);
            if(n<2)tap(360,710);
        }
    }
}
