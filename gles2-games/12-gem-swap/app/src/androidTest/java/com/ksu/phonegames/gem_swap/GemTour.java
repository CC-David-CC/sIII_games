package com.ksu.phonegames.gem_swap;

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
public class GemTour extends InstrumentationTestCase {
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

    // Memorized routes selected from visible matches, without peeking at the refill.
    private static final String[] ROUTES={
        "13-14 26-27",
        "14-15 26-27 24-25 12-13 13-19 3-9 29-35",
        "14-15 16-22 26-32 26-32 6-7 19-20",
        "28-29 8-14 8-14 2-3 2-3 16-17 21-22 9-15",
        "3-4 2-8 14-15 29-35 1-7 1-7 9-10 3-4 2-3 17-23",
        "7-8 9-10 9-15 1-2 2-8 13-14 1-7 20-26 26-32",
        "27-33 7-13 7-8 3-9 2-8 20-21 13-14 15-16 23-29 22-28 12-13",
        "14-20 14-20 9-15 21-27 16-17 15-16 24-30 8-9 15-16 15-21 20-21"
    };
    private int x(int i){return 90+i%6*108;}
    private int y(int i){return 364+i/6*108;}
    private void swipe(int a,int b,boolean cancel) {
        long t=SystemClock.uptimeMillis();
        for(int n=0;n<=4;n++){
            int action=n==0?0:n<4?2:cancel?3:1;
            MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),action,
                x(a)+(x(b)-x(a))*n/4,y(a)+(y(b)-y(a))*n/4,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getInstrumentation().sendPointerSync(e);
            e.recycle();
            SystemClock.sleep(29);
        }
    }
    private String settled(){
        String status="";
        for(int i=0;i<100;i++){
            SystemClock.sleep(110);
            status=label();
            if(status.startsWith("Ready") || status.startsWith("Mine clear") ||
               status.startsWith("Out of swaps"))return status;
        }
        throw new AssertionError(status);
    }
    private String route(String path){
        String status="";
        int count=0;
        for(String step:path.split(" ")){
            String[] pair=step.split("-");
            int a=Integer.parseInt(pair[0]),b=Integer.parseInt(pair[1]);
            if((++count)%3==0){tap(x(a),y(a));tap(x(b),y(b));}
            else swipe(a,b,false);
            status=settled();
        }
        return status;
    }
    public void testMines()throws Exception{
        launch();
        tap(110,454);
        capture("map");
        tap(360,909);
        String initial=settled();
        capture("start");
        tap(90,307);
        assertEquals(initial,label());
        swipe(13,14,true);
        assertEquals(initial,label());
        swipe(0,1,false);
        String status=settled();
        assertTrue(status,status.contains("10 swaps left") && status.contains("No match"));
        capture("reversed");
        swipe(13,14,false);
        SystemClock.sleep(150);
        tap(624,59);
        SystemClock.sleep(550);
        assertEquals("Paused",label());
        capture("pause");
        tap(360,733);
        status=settled();
        assertTrue(status,status.contains("9 swaps left") && status.contains("Gems 6 / 20"));
        capture("cascade");
        assertEquals("Mine clear 1",route("26-27"));
        capture("won1");
        for(int level=2;level<=8;level++){
            tap(360,733);
            assertTrue(settled().startsWith("Ready"));
            capture("board"+level);
            assertEquals("Mine clear "+level,route(ROUTES[level-1]));
            capture("won"+level);
        }
        tap(360,1014);
        tap(276,454);
        tap(360,910);
        assertTrue(settled().contains("12 swaps left"));
        status=route("25-26 28-34 16-22 13-14 25-26 6-7 0-1 22-28 2-3 15-21 26-32 13-19");
        assertEquals("Out of swaps 2",status);
        capture("loss");
        tap(360,874);
        status=settled();
        assertTrue(status,status.contains("12 swaps left") && status.contains("Gold 0 / 8"));
        tap(624,59);
        tap(360,1014);
        tap(111,454);
        tap(360,1045);
        assertTrue(settled().contains("Practice"));
        capture("practice");
        assertEquals("Mine clear 1",route(ROUTES[0]));
    }
}
