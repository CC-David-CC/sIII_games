package com.ksu.phonegames.mini_golf_3d;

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
public class GolfTour extends InstrumentationTestCase {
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
        for(int i=0;i<130;i++){
            SystemClock.sleep(65);
            screen=label();
            if(screen.contains(expected))return;
        }
        fail("Expected "+expected+" on "+screen);
    }

    private void pull(int x,int y,int dx,int dy,boolean cancel,String picture)throws Exception{
        long t=SystemClock.uptimeMillis();
        for(int i=0;i<=9;i++){
            int a=i==0?MotionEvent.ACTION_DOWN:i==9?(cancel?MotionEvent.ACTION_CANCEL:MotionEvent.ACTION_UP):MotionEvent.ACTION_MOVE;
            float f=Math.min(1,i/8f);
            MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),a,x+2*dx*f,y+2*dy*f,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getInstrumentation().sendPointerSync(e);
            e.recycle();
            SystemClock.sleep(32);
            if(i==8 && picture!=null){
                SystemClock.sleep(85);
                capture(picture);
            }
        }
    }

    private void play(int[][] plans,int n)throws Exception{
        for(int j=0;j<plans[n].length;j+=2){
            expect("Ready.");
            pull(360,988,plans[n][j],plans[n][j+1],false,
                j>0?null:n==1?"bank":n==8?"gates":n==0?"first":null);
            expect("Rolling.");
            if(n==1){
                tap(630,87);
                expect("Paused");
                capture("pause");
                tap(360,580);
                expect("Rolling.");
                capture("roll");
            }
        }
        expect(n%3==2?"Scorecard.":plans[n].length==2?"Ace!":"Holed.");
        capture("hole"+(n+1));
        if(n%3!=2)tap(484,1170);
        else{
            expect(n<6?"Total 3":"Total 5");
            if(n<8)tap(360,1000);
        }
    }

    public void testRound()throws Exception{
        launch();
        expect("Mini Golf");
        capture("menu");
        tap(126,970);
        expect("Practice");
        pull(360,643,-45,60,false,null);
        expect("Start on the ball");
        pull(155,738,-46,43,true,"ball");
        expect("0 strokes");
        pull(155,738,-46,43,false,null);
        expect("Rolling.");
        expect("Ready.");
        expect("1 stroke");
        tap(630,87);
        expect("Paused");
        tap(360,870);
        expect("Mini Golf");
        tap(360,739);
        expect("Ready.");
        tap(360,988);
        expect("Shots 0");
        for(int i=0;i<8;i++){
            pull(360,988,16,0,false,null);
            expect("Rolling.");
            expect(i<7?"Ready.":"Shot limit");
        }
        capture("limit");
        tap(488,1170);
        expect("Shots 0");
        int[][] plans={{-91,92},{125,-109},{-46,-85},{-94,95},{95,110},{92,-130},
                       {-84,25,-4,71},{60,43,-64,52},{-96,-154}};
        for(int n=0;n<9;n++)play(plans,n);
        tap(177,1150);
        expect("Best   5");
    }
}
