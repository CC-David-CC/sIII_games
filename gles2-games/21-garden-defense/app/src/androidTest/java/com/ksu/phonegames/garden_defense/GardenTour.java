package com.ksu.phonegames.garden_defense;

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
public class GardenTour extends InstrumentationTestCase {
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
        for(int i=0;i<180;i++){
            SystemClock.sleep(120);
            screen=label();
            if(screen.contains(expected))return;
        }
        fail("Expected "+expected+" on "+screen);
    }

    // Tap only visible controls. Each pair addresses a plus marker on the sheet.
    private static final String[][] SITES={
        {"11","31","41","23","43","15","35","55"},
        {"11","31","51","13","33","53","15","35","55"},
        {"11","31","51","33","53","15","35","55"}
    };
    private void site(int garden,int index){
        String cell=SITES[garden][index];
        tap(84+92*(cell.charAt(0)-'0'),238+92*(cell.charAt(1)-'0'));
    }
    private void place(int garden,int index,boolean wide){
        tap(wide?340:125,1050);
        site(garden,index);
        tap(575,1050);
        String text=label();
        assertTrue(text,text.contains("Planted") || text.contains("Boosted"));
    }
    public void testDefense() throws Exception{
        launch();
        expect("Garden Defense");
        capture("menu");
        tap(350,1000);
        expect("Build.");
        tap(360,238);
        expect("Keep the trail clear");
        site(0,0);
        capture("preview");
        tap(575,1050);
        expect("Water 15");
        site(0,0);
        tap(282,1180);
        expect("Water 25");
        tap(94,1180);
        tap(549,1180);
        expect("Defend.");
        tap(630,66);
        expect("Paused");
        capture("pause");
        tap(360,570);
        expect("Defend.");
        tap(394,1180);
        expect("Rain slows the swarm");
        capture("rain");
        expect("Vault lost");
        capture("lost");
        tap(360,1060);
        expect("Build.");
        expect("Vault 3");
        String[][] plans={{"0F6F","7L","0F","3F"},{"6L3F","4F","4F","1F"},{"3F1L","0F","3F","1L"}};
        for(int n=0;n<3;n++){
            for(int wave=0;wave<4;wave++){
                expect("Build.");
                expect("Wave "+(wave+1)+" / 4");
                String buys=plans[n][wave];
                for(int j=0;j<buys.length();j+=2)
                    place(n,buys.charAt(j)-'0',buys.charAt(j+1)=='L');
                if(wave==0 && n==0){
                    site(0,3);
                    tap(575,1050);
                    expect("Need more water");
                    capture("budget");
                }
                if(wave==2)capture("trail"+n);
                tap(550,1185);
                expect("Defend.");
                SystemClock.sleep(wave==3?2450:1370);
                if(wave==3 || n==0 && wave==0)capture("battle"+n+"_"+wave);
            }
            expect("Garden saved");
            expect("Vault 3");
            capture("won"+n);
            if(n<2)tap(360,1060);
        }
        tap(180,1190);
        expect("Best vault 3");
        capture("record");
    }
}
