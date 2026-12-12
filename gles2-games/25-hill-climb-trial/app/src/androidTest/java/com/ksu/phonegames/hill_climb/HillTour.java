package com.ksu.phonegames.hill_climb;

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
public class HillTour extends InstrumentationTestCase {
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
        for(int i=0;i<200;i++){
            SystemClock.sleep(65);
            screen=label();
            if(screen.contains(expected))return;
        }
        fail("Expected "+expected+" on "+screen);
    }

    private long began;
    private void pedal(int x,int action){
        if(action==MotionEvent.ACTION_DOWN)began=SystemClock.uptimeMillis();
        MotionEvent e=MotionEvent.obtain(began,SystemClock.uptimeMillis(),action,x,1135,0);
        e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        getInstrumentation().sendPointerSync(e);
        e.recycle();
    }
    private void twoPedals(){
        pedal(150,MotionEvent.ACTION_DOWN);
        MotionEvent.PointerProperties[] props=new MotionEvent.PointerProperties[2];
        MotionEvent.PointerCoords[] coords=new MotionEvent.PointerCoords[2];
        for(int i=0;i<2;i++){
            props[i]=new MotionEvent.PointerProperties();
            props[i].id=i;
            props[i].toolType=MotionEvent.TOOL_TYPE_FINGER;
            coords[i]=new MotionEvent.PointerCoords();
            coords[i].x=i==0?150:520;
            coords[i].y=1135;
            coords[i].pressure=1;
            coords[i].size=1;
        }
        for(int action:new int[]{MotionEvent.ACTION_POINTER_DOWN,MotionEvent.ACTION_POINTER_UP}){
            MotionEvent e=MotionEvent.obtain(began,SystemClock.uptimeMillis(),
                action | (1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),2,props,coords,0,0,1,1,0,0,
                InputDevice.SOURCE_TOUCHSCREEN,0);
            getInstrumentation().sendPointerSync(e);
            e.recycle();
            SystemClock.sleep(180);
        }
        pedal(150,MotionEvent.ACTION_UP);
        assertTrue(label().contains("Hold Drive"));
    }
    private void drive(int course,boolean practice)throws Exception{
        expect("Hold Drive");
        pedal(520,MotionEvent.ACTION_DOWN);
        boolean down=true;
        boolean air=false;
        long limit=SystemClock.uptimeMillis()+30000;
        try {
            while(SystemClock.uptimeMillis()<limit){
                SystemClock.sleep(65);
                String prompt=label();
                if(prompt.equals("Coast") && down){
                    pedal(520,MotionEvent.ACTION_UP);
                    down=false;
                    if(course==2 && !air){
                        SystemClock.sleep(740);
                        capture("jump");
                        air=true;
                    }
                }else if((prompt.equals("Drive")||prompt.equals("Crest ahead")) && !down){
                    pedal(520,MotionEvent.ACTION_DOWN);
                    down=true;
                }else if(prompt.contains("Rolled") || prompt.contains("Roof hit")){
                    fail("Crashed on "+course+" "+prompt);
                }else if(prompt.contains("Gold time") || prompt.contains("Finished") || prompt.contains("Practice clear")){
                    assertEquals(practice,prompt.contains("Practice clear"));
                    return;
                }
            }
            fail("Timed out on "+course+" "+label());
        }finally{
            if(down)pedal(520,MotionEvent.ACTION_UP);
        }
    }
    public void testRoad() throws Exception{
        launch();
        expect("Hill Climb");
        capture("menu");
        tap(180,990);
        expect("Hold Drive");
        twoPedals();
        pedal(520,MotionEvent.ACTION_DOWN);
        SystemClock.sleep(1350);
        pedal(157,MotionEvent.ACTION_MOVE);
        SystemClock.sleep(400);
        capture("brake");
        pedal(157,MotionEvent.ACTION_CANCEL);
        tap(630,75);
        expect("Paused");
        capture("pause");
        tap(360,580);
        SystemClock.sleep(200);
        tap(630,75);
        expect("Paused");
        tap(360,720);
        drive(0,true);
        capture("practice");
        tap(570,1150);
        for(int n=0;n<6;n++){
            expect("Hold Drive");
            if(n==1){
                pedal(520,MotionEvent.ACTION_DOWN);
                SystemClock.sleep(4450);
                capture("crest");
                SystemClock.sleep(2000);
                pedal(520,MotionEvent.ACTION_UP);
                String loss=label();
                assertTrue(loss,loss.contains("Rolled") || loss.contains("Roof hit"));
                capture("crash");
                tap(475,1150);
            }
            drive(n,false);
            capture("finish"+(n+1));
            tap(570,1150);
        }
        expect("Hill Climb");
        expect("Best");
        capture("records");
    }
}
