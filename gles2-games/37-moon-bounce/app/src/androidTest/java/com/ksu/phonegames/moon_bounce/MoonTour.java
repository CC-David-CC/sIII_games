package com.ksu.phonegames.moon_bounce;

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
public class MoonTour extends InstrumentationTestCase {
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

    private void expect(String expected) {
        String screen="";
        for(int i=0;i<190;i++){
            SystemClock.sleep(65);
            screen=label();
            if(screen.contains(expected))return;
        }
        fail("Expected "+expected+" on "+screen);
    }

    private void swipe(int x,int to,boolean cancel){
        long t=SystemClock.uptimeMillis();
        for(int i=0;i<=6;i++){
            int a=i==0?MotionEvent.ACTION_DOWN:i==6?(cancel?MotionEvent.ACTION_CANCEL:MotionEvent.ACTION_UP):MotionEvent.ACTION_MOVE;
            MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),a,2*(x+(to-x)*i/6f),1156,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getInstrumentation().sendPointerSync(e);
            e.recycle();
            SystemClock.sleep(25);
        }
    }
    private void showAct(int n,boolean gentle)throws Exception{
        String[] routes={"22132","132031","0232412","40214302","312041304","0413230142"};
        String route=routes[n];
        expect("Ready.");
        int from=122;
        for(int i=0;i<route.length();i++){
            int x=92+44*(route.charAt(i)-'0')+(i%2==0?-58:58);
            if(i>0){
                // Wait for the visible score to change, then allow a natural reaction delay.
                expect("Flying. "+((i+1)/2)+" / "+((route.length()+1)/2)+" stars. "+(i/2)+" treats.");
                SystemClock.sleep(350);
            }
            swipe(from,x,false);
            if(i==0){
                expect("Flying.");
                SystemClock.sleep(310);
                capture(gentle?"gentle":"act"+n);
            }
            from=x;
        }
        expect("Bravo.");
        expect((route.length()/2)+" treats");
        capture(gentle?"first":"win"+n);
    }
    public void testAcrobats()throws Exception{
        launch();
        expect("Moon Bounce");
        capture("poster");
        tap(366,778);
        expect("Ready.");
        capture("ready");
        swipe(122,34,true);
        tap(68,1158);
        SystemClock.sleep(2580);
        capture("cloud");
        tap(630,77);
        expect("Paused");
        capture("pause");
        tap(360,611);
        tap(244,1160);
        expect("1 / 3 stars");
        tap(630,77);
        expect("Paused");
        tap(360,765);
        showAct(0,true);
        tap(190,994);
        expect("Moon Bounce");
        tap(366,926);
        expect("Ready.");
        tap(68,1158);
        expect("Retry.");
        capture("loss");
        tap(360,828);
        for(int n=0;n<6;n++){
            showAct(n,false);
            if(n<5)tap(360,828);
        }
        tap(190,994);
        expect("Moon Bounce");
        capture("records");
    }
}
