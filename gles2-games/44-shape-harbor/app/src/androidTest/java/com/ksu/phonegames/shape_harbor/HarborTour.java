package com.ksu.phonegames.shape_harbor;

import android.app.Instrumentation;
import android.content.Intent;
import android.os.SystemClock;
import android.test.InstrumentationTestCase;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityNodeInfo;


/** S III end-to-end run. Reads the same state descriptions as a screen reader and
 * sends ordinary presses at the visible controls. */
public class HarborTour extends InstrumentationTestCase {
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


    private String await(String want){
        long end=SystemClock.uptimeMillis()+7000;
        String last="";
        while(SystemClock.uptimeMillis()<end){
            last=label();
            if(last.startsWith(want))return last;
            SystemClock.sleep(100);
        }
        fail("Expected "+want+", saw "+last);
        return "";
    }

    private void drag(int x,int y,int tx,int ty){
        long start=SystemClock.uptimeMillis();
        for(int i=0;i<=8;i++){
            int action=i==0?MotionEvent.ACTION_DOWN:i==8?MotionEvent.ACTION_UP:MotionEvent.ACTION_MOVE;
            MotionEvent e=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,x+(tx-x)*i/8,y+(ty-y)*i/8,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getInstrumentation().sendPointerSync(e);e.recycle();
            SystemClock.sleep(34);
        }
        SystemClock.sleep(120);
    }
    public void testIslandRun() throws Exception{
        int[][] x={{110,110,256},{100,242,260},{85,250,91},{209,78,77},{107,107,260},{76,284,180}};
        int[][] y={{264,139,158},{258,134,276},{297,294,155},{274,137,277},{151,290,241},{162,162,279}};
        launch();
        if(label().equals("Paused")){
            tap(360,648);await("Islands");tap(336,227);
        }
        await("Harbor 1 |");
        capture("arrival");
        tap(644,69);await("Paused");capture("break");
        tap(360,485);await("Harbor 1 |");
        for(int s=0;s<18;s++){
            String prompt=await("Harbor "+(s+1)+" |");
            if(s%3==1)capture("island"+s);
            String[] groups=prompt.split(" \\| ");
            String[] holes=groups[1].split(" ");
            String[] cargo=groups[2].split(" ");
            for(int i=0;i<cargo.length;i++){
                int k=java.util.Arrays.asList(holes).indexOf(cargo[i]);
                assertTrue(prompt,k>=0);
                int px=2*(cargo.length==2?100+i*160:68+i*112);
                int tx=x[s/3][k]*2,ty=y[s/3][k]*2;
                if(s==0 && i==0){
                    drag(px,1024,x[0][1-k]*2,y[0][1-k]*2);
                    assertTrue(label(),label().contains("Try again"));
                    capture("guide");
                }
                if(i==0)drag(px,1024,tx,ty);
                else if(i==2){tap(tx,ty);tap(px,1024);}
                else{tap(px,1024);tap(tx,ty);}
                SystemClock.sleep(260);
            }
            await("Delivered "+(s+1));
            SystemClock.sleep(380);
            if(s%3==2)capture("harbor"+s);
            if(s<17)tap(476,1014);
        }
        tap(160,1014);await("Harbor 18 |");
        tap(73,68);await("Islands");capture("map");
    }
}
