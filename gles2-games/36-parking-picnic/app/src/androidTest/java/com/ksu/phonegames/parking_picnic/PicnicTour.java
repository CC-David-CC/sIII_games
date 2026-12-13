package com.ksu.phonegames.parking_picnic;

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
public class PicnicTour extends InstrumentationTestCase {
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

    // Start column, row and end column, row for each drag.
    private static final String[] DRAGS={
"0242",
        "3331 0444",
        "4140 5053 0242",
        "3331 2220 4341 0343",
        "3444 1000 2120 3233 0242",
        "2223 3515 4243 3233 5250 0242",
        "3121 5250 1303 2423 3525 4243 2242",
        "2313 3133 4222 4111 4340 2242 3331 1343",
        "3032 1312 0302 2404 4142 2535 2224 2022 0141",
        "3121 4240 5253 1232 2322 0434 2223 3222 5352 3444",
        "0103 1202 3545 2414 3033 4111 4222 4340 2242 3331 1444",
        "5253 0003 3334 3242 3032 4111 3230 1202 4222 5350 4340 1343",
        "4020 4140 2343 0323 1121 0222 1410 2505 4525 2303 4323 3414 4043 2242",
        "3433 2221 2423 4525 4243 4041 2030 2120 0222 1013 2202 2021 3000 4140 2120 0242",
        "4030 5150 1232 2022 0414 0104 3101 2220 3202 5051 3040 3330 4303 3031 4030 5150 5452 1444",
        "0401 2303 2022 1404 3032 4111 5350 4240 4442 3230 0434 2224 0313 0104 1101 1303 2420 3414 4244 0343"
    };
    private void touch(int x,int y){
        tap(2*x,2*y);
        SystemClock.sleep(140);
    }
    private void see(String value){
        String actual=label();
        assertTrue(actual+" missing "+value,actual.contains(value));
    }
    private void drag(String s){
        int x=76+104*(s.charAt(0)-48),y=326+104*(s.charAt(1)-48);
        int dx=104*(s.charAt(2)-s.charAt(0)),dy=104*(s.charAt(3)-s.charAt(1));
        int n=4+Math.max(Math.abs(dx),Math.abs(dy))/104;
        long t=SystemClock.uptimeMillis();
        for(int j=0;j<=n;j++){
            MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),j==0?0:j==n?1:2,
                x+dx*j/n,y+dy*j/n,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getInstrumentation().sendPointerSync(e);
            e.recycle();
            SystemClock.sleep(24);
        }
        SystemClock.sleep(142);
    }
    public void testLots()throws Exception{
        launch();
        capture("menu");
        touch(54,334);
        for(int i=0;i<DRAGS.length;i++){
            see("Lot "+(i+1)+"  0 moves");
            capture("lot"+i);
            if(i==0){
                touch(38,267);
                see("green dot");
                capture("select");
                touch(298,267);
            }else{
                if(i==1){
                    drag("3331");
                    see("1 move  ");
                    touch(92,567);
                    see("0 moves");
                    touch(257,568);
                    SystemClock.sleep(390);
                    see("glowing");
                    capture("hint");
                    touch(194,319);
                    see("green dot");
                    touch(257,568);
                    see("glowing");
                    see("0 moves");
                    touch(305,41);
                    see("Paused");capture("pause");
                    touch(180,319);
                }
                if(i==2){
                    drag("0242");
                    see("1 move  ");
                    drag("2242");
                    see("Blocked");
                    capture("blocked");
                    touch(91,570);
                    see("0 moves");
                }
                for(String command:DRAGS[i].split(" "))drag(command);
            }
            see("Driving");
            if(i==0)capture("leaving");
            SystemClock.sleep(1330);
            see("Picnic "+(i+1)+"  ");
            see(i==1?"1 star  ":"3 stars  ");
            capture("win"+i);
            touch(180,319);
        }
        see("Parking Picnic");
        capture("stars");
    }
}
