package com.ksu.phonegames.hide_and_peep;

import android.app.Instrumentation;
import android.content.Intent;
import android.os.SystemClock;
import android.test.InstrumentationTestCase;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityNodeInfo;


/** S III end-to-end run. Reads the same state descriptions as a screen reader and
 * sends ordinary presses at the visible controls. */
public class MeadowTour extends InstrumentationTestCase {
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

    private void friend(int i){tap(180+360*(i%2),472+376*(i/2));}
    private String[] ready(int stage,int count){
        long end=SystemClock.uptimeMillis()+6800;
        String last="";
        while(SystemClock.uptimeMillis()<end){
            last=label();
            if(last.startsWith("Habitat "+(stage+1)+" |")){
                String[] data=last.split(" \\| ");
                if(data.length==4 && data[2].equals(Integer.toString(count)) && !data[3].equals("Listen"))return data;
            }
            SystemClock.sleep(75);
        }
        fail("Expected page "+(stage+1)+" step "+count+", saw "+last);
        return new String[0];
    }
    private int visiblePrompt(int stage,int count){
        tap(528,1144); // The eye reveals a portrait for any child playing muted.
        for(int n=0;n<12;n++){
            String[] data=ready(stage,count);
            int slot=java.util.Arrays.asList(data[1].split(" ")).indexOf(data[3]);
            if(slot>=0)return slot;
            SystemClock.sleep(80);
        }
        fail("No visible portrait on "+label());
        return -1;
    }
    public void testHabitats() throws Exception{
        launch();
        if(label().equals("Paused")){
            tap(360,620);await("Field book");tap(134,306);
        }
        ready(0,0);
        capture("clover");
        for(int stage=0;stage<12;stage++){
            int count=stage%3==2?6:4;
            for(int j=0;j<count;j++){
                ready(stage,j);
                if(stage%3==0){
                    if(j==0)capture("hidden"+stage);
                    friend(j);
                    SystemClock.sleep(260);
                    if(stage==0 && j==0){
                        friend(0);ready(0,1);
                        tap(644,70);await("Paused");capture("pause");
                        tap(360,455);ready(0,1);
                    }
                }else{
                    if(stage==1 && j==0){
                        tap(190,1144);
                        SystemClock.sleep(210);
                        capture("listen");
                        ready(stage,j);
                    }
                    int which=visiblePrompt(stage,j);
                    if(j==0)capture("cue"+stage);
                    if(stage==1 && j==0){
                        friend((which+1)%4);ready(stage,j);
                        capture("tryAgain");
                    }
                    friend(which);
                    SystemClock.sleep(230);
                }
            }
            await("Finished "+(stage+1));
            SystemClock.sleep(360);
            if(stage%3==0 || stage==11)capture("found"+stage);
            if(stage==2){
                tap(644,70);await("Paused");
                tap(210,930); // Play the remaining habitats with visual assistance only.
                tap(360,455);await("Finished 3");
            }
            if(stage<11)tap(480,1140);
        }
        tap(155,1144);ready(11,0);
        tap(72,69);await("Field book");capture("book");
    }
}
