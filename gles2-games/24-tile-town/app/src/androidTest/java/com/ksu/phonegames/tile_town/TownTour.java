package com.ksu.phonegames.tile_town;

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
public class TownTour extends InstrumentationTestCase {
    private void requireTown(){
        Instrumentation inst=getInstrumentation();
        long until=SystemClock.uptimeMillis()+4500;
        while(SystemClock.uptimeMillis()<until){
            AccessibilityNodeInfo root=inst.getUiAutomation().getRootInActiveWindow();
            if(root!=null){
                boolean active=inst.getTargetContext().getPackageName().equals(root.getPackageName());
                root.recycle();
                if(active)return;
            }
            SystemClock.sleep(100);
        }
        fail("Tile Town lost focus");
    }
    private void tap(int px,int py) {
        press(px,py,70);
    }

    private void press(int px,int py,long duration) {
        requireTown();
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
        requireTown();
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

    static final String[] PLANS={
        "R45 H35 H55 H46 . P36 .",
        "R34 R44 H33 H43 . R54 R64 R74 P32 . H73 .",
        "R46 R45 H36 H35 . H56 H55 . P37 .",
        "R35 R25 R24 H15 . R23 R26 R27 H13 . H17 P07 .",
        "R45 R46 H35 H55 . H36 H56 . P25 P65 ."
    };
    private void see(String s){
        String actual=label();
        assertTrue(actual+" missing "+s,actual.contains(s));
    }
    private void touch(int x,int y){
        tap(2*x,2*y);
        SystemClock.sleep(90);
    }
    private void select(int i){
        touch(180,177+i*67);
        see("Building");
    }
    private void lot(int c,int r){
        touch(c*40+20,r*40+122);
    }
    private void act(String s){
        if(s.equals(".")){touch(290,608);return;}
        int tool="RHP".indexOf(s.charAt(0));
        touch(64+tool*116,554);
        lot(s.charAt(1)-48,s.charAt(2)-48);
        see("Preview");
        touch(163,605);
        see("Building");
    }
    private void plan(int i)throws Exception{
        capture("site"+i);
        for(String s:PLANS[i].split(" ")){
            if(s.equals(".") && label().contains("All goals met"))capture("built"+i);
            act(s);
        }
        see("Town complete");
        capture("clear"+i);
    }
    private void restart(){
        touch(313,33);
        see("Paused");
        touch(98,405);
        see("Day 1/");
    }
    public void testSites()throws Exception{
        launch();
        capture("menu");
        select(0);
        lot(4,5);
        see("Preview");
        capture("ghost");
        touch(290,608);
        see("Plan cancelled");
        see("Day 1/");
        see("34 coins");
        act("R45");
        act("H47");
        see("Tax +0");
        act(".");
        see("Collected 0");
        see("20 coins");
        capture("unlinked");
        act("R46");
        see("Tax +6");
        act(".");
        see("22 coins");
        capture("joined");
        act("R56");
        act("R57");
        act(".");
        see("20 coins");
        see("Collected 6");
        capture("twoRoads");
        touch(54,607);
        see("14 coins");
        touch(54,607);
        see("18 coins");
        restart();
        for(int d=0;d<8;d++)act(".");
        see("Deadline");
        capture("deadline");
        touch(180,327);
        for(int i=0;i<PLANS.length;i++){
            if(i>0)touch(180,328);
            see("Building");
            if(i==1){lot(6,2);see("Cannot build");}
            if(i==2){lot(4,4);see("Cannot build");}
            plan(i);
        }
        touch(270,402);
        see("Tile Town");
        capture("stars");
        touch(180,522);
        select(2);
        see("Free build");
        for(String s:new String[]{"H11","H12","H13","H14","H15"})act(s);
        capture("sandbox");
        touch(313,33);see("Paused");
        touch(180,330);see("Building");
        // Clear the task to require a disk-backed save, not an activity Bundle.
        launch();
        see("Tile Town");
        touch(180,522);
        select(2);
        lot(1,5);
        see("Home");
        see("Needs a connected road");
        capture("reopened");
        touch(54,607);
        see("Last action undone");
        act("P15");
        touch(290,608);
        see("Tile Town");
        select(1);
        lot(1,5);see("Preview");
        touch(290,608);
        touch(290,608);see("Tile Town");
        select(2);
        lot(1,5);see("Park");
        touch(313,33);see("Paused");
        touch(98,405);see("Clear");
        touch(180,330);see("Building");
        lot(1,5);see("Park");
        capture("continued");
    }
}
