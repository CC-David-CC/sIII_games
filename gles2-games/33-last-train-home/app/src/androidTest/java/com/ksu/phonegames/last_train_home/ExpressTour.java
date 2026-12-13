package com.ksu.phonegames.last_train_home;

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
public class ExpressTour extends InstrumentationTestCase {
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

    // The mixed workload uses the same taps and assertions without image readback.
    // Boundary timestamps are on the SurfaceFlinger monotonic clock.
    private android.app.Activity launched;
    private com.ksu.phonegames.probe.ScreenTrace screens;
    private boolean timed;
    private void beginTiming(){
        java.io.File flag=new java.io.File(getInstrumentation().getTargetContext().getCacheDir(),"measure-session");
        timed=flag.isFile();
        if(timed)screens=com.ksu.phonegames.probe.ScreenTrace.attach(getInstrumentation(),launched);
        mark("menu");
    }
    private void mark(String scene){
        if(!timed)return;
        android.os.Bundle result=new android.os.Bundle();
        result.putString("arcadeBoundary",System.nanoTime()+" "+scene);
        getInstrumentation().sendStatus(2,result);
    }

    private void capture(String name) throws java.io.IOException {
        if(timed)return;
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
        launched=inst.startActivitySync(intent);
        SystemClock.sleep(1200);
    }

    private void see(String s){
        String actual=label();
        assertTrue(actual+" missing "+s,actual.contains(s));
    }
    private void touch(int x,int y){
        tap(2*x,2*y);
        SystemClock.sleep(105);
    }
    private void open(int i){
        touch(180,313+i*86);
        if(label().startsWith("Solved")){
            touch(267,581);
            touch(180,510);
        }else if(!label().equals("INTRO")){
            touch(310,30);
            touch(180,574);
            touch(180,510);
        }
        see("INTRO");
    }
    private void file(int j){
        touch(66+112*(j%3),218+75*(j/3));
        see("Reading");
    }
    private void readAll() {
        String s=label();
        int total=Integer.parseInt(s.substring(s.lastIndexOf(' ')+1));
        for(int k=2;k<=total;k++){
            touch(295,539);
            see("page "+k+" of");
        }
        if(total>1)touch(174,539);
        touch(64,537);
        see("Notebook");
    }
    private void pin(int j){
        file(j);
        touch(172,598);
        see("Notebook");
    }
    public void testCases() throws Exception{
        String[][] pairs={{"23","25","01","67"},{"34","25","01","78"},{"34","25","17","67"}};
        int[][] answers={{1,2,2,1},{0,1,2,0},{0,2,1,1}};
        launch();
        beginTiming();
        capture("menu");
        for(int i=0;i<3;i++){
            mark("case"+i);
            open(i);
            capture("brief"+i);
            touch(180,510);
            see("Notebook 1");
            for(int j=0;j<6;j++){
                file(j);
                if(j==i || j==5)capture("reading"+i+"_"+j);
                readAll();
            }
            if(i==0){
                pin(0);pin(1);
                touch(180,510);see("No match");
                capture("wrong");
                touch(180,510);
                touch(310,33);see("PAUSE");mark("pause");
                mark("resume"+i);touch(180,360);see("Notebook 1");
            }
            if(i==1){
                touch(289,583);see("HINT");
                touch(180,510);capture("hint");
                touch(180,586);
            }
            for(int n=0;n<4;n++){
                pin(pairs[i][n].charAt(0)-48);
                if(i==0 && n==1){
                    touch(310,33);
                    touch(180,435);
                    see("Last Train");
                    touch(180,314);
                    see("Notebook 2");
                    see("Mina");
                }
                pin(pairs[i][n].charAt(1)-48);
                if(n==3){
                    capture("report"+i);
                    touch(289,87);
                    see("LINKS");
                    capture("log"+i);
                    touch(172,584);
                    see("Notebook 4");
                }
                touch(180,510);
                if(n!=3){
                    see("INFER");
                    if(i==0 && n==0){
                        capture("deduction");
                        touch(180,408);
                        see("Reconsider");
                        touch(180,510);
                    }
                    touch(180,409+62*answers[i][n]);
                    see("Reading");
                    readAll();
                }else{
                    see("NAME");
                    if(i==0){
                        touch(94,509);see("Reconsider");
                        capture("unsupported");
                        touch(180,510);
                        see("NAME");
                    }
                    touch(93+168*answers[i][3],510);see("PROOF");
                    capture("proof"+i);
                    touch(180,526);see("CHOICE");
                    touch(180,508+(i%2)*77);
                    see(i==1?"Assisted":"Unassisted");
                    mark("result");
                    capture("ending"+i);
                    touch(88,581);
                    see("Last Train");
                }
            }
        }
        capture("return");
        touch(180,313);
        see("Solved");
        if(timed)screens.finish(getInstrumentation());
    }
}
