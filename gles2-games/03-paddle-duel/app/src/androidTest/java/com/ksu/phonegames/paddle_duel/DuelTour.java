package com.ksu.phonegames.paddle_duel;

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
public class DuelTour extends InstrumentationTestCase {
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

    private void drag(int from,int to) {
        long start=SystemClock.uptimeMillis();
        for(int i=0;i<=6;i++) {
            int action=i==0 ? MotionEvent.ACTION_DOWN:i==6?MotionEvent.ACTION_UP:MotionEvent.ACTION_MOVE;
            MotionEvent e=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,
                2*(from+(to-from)*Math.min(5,i)/5),1210,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getInstrumentation().sendPointerSync(e);
            e.recycle();
            SystemClock.sleep(14);
        }
    }

    private String match(int rival,boolean defend) {
        long until=SystemClock.uptimeMillis()+160000;
        int px=180, n=0;
        String last="";
        boolean returned=true;
        while(SystemClock.uptimeMillis()<until) {
            last=label();
            if(last.equals("Won") || last.equals("Lost"))break;
            if(last.equals("Returning")) returned=true;
            if(last.startsWith("Landing ") && returned) {
                int aim=Integer.parseInt(last.split(" ")[1]);
                // Edge against Rio, sideline against Nico, bank against Cleo.
                // About 7.4 pixels of sideways travel per pixel of offset.
                int edge=Math.min(aim-29,331-aim);
                int offset=rival==0?32:(int)((edge+(rival==2?62:0))/7.4);
                int x=defend?aim+(aim<180?offset:-offset):(aim<180?303:57);
                x=Math.max(30,Math.min(330,x));
                SystemClock.sleep(143);
                drag(px,x);
                n++;
                px=x;
                returned=false;
            }
            SystemClock.sleep(94);
        }
        Log.i("DuelTour","drags="+n+" result="+last);
        return last;
    }

    public void testRivals() throws Exception {
        launch();
        for(int i=0;i<3 && !label().equals("RIO");i++){
            tap(640,548);
            SystemClock.sleep(300);
        }
        for(int i=0;i<3;i++){
            tap(358,830);
            SystemClock.sleep(320);
            assertEquals("Won",match(i,true));
            capture("opponent"+i);
            tap(360,983);
            SystemClock.sleep(300);
            if(i<2)tap(640,548);
        }
    }

    public void testMiss() throws Exception {
        launch();
        tap(360,1070);
        SystemClock.sleep(300);
        tap(633,71);
        SystemClock.sleep(400);
        assertEquals("Paused",label());
        capture("pause");
        tap(360,684);
        assertEquals("Lost",match(0,false));
        capture("loss");
    }

    public void testCup() throws Exception {
        launch();
        tap(360,961);
        for(int n=0;n<3;n++){
            assertEquals(n==1?"Lost":"Won",match(n,n!=1));
            SystemClock.sleep(500);
            capture("cup"+n);
            if(n<2)tap(360,682);
        }
    }
}
