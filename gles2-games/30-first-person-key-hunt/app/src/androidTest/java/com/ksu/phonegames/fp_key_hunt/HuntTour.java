package com.ksu.phonegames.fp_key_hunt;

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
public class HuntTour extends InstrumentationTestCase {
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

    private int walkY=780;
    private int held;
    private long start;
    private final int[] x = {132, 360, 596};

    private void event(int action, int mask, int changed) {
        int n = Integer.bitCount(mask);
        MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[n];
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[n];
        int index = 0;
        for (int i = 0; i < 3; i++) {
            if ((mask & (1<<i)) == 0) continue;
            props[index] = new MotionEvent.PointerProperties();
            props[index].id = i;
            props[index].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coords[index] = new MotionEvent.PointerCoords();
            coords[index].x = x[i];
            coords[index].y = i==0?walkY:760;
            coords[index].pressure = 1;
            coords[index].size = 1;
            if (changed == i) action |= index << MotionEvent.ACTION_POINTER_INDEX_SHIFT;
            index++;
        }
        long time = SystemClock.uptimeMillis();
        if (action == MotionEvent.ACTION_DOWN) start = time;
        MotionEvent e = MotionEvent.obtain(start,time,action,n,props,coords,0,0,1,1,0,0,
            InputDevice.SOURCE_TOUCHSCREEN,0);
        getInstrumentation().sendPointerSync(e);
        e.recycle();
    }

    private void thumbs(int next) {
        for (int i = 0; i < 3; i++) {
            int bit = 1<<i;
            if ((held & bit) != 0 && (next & bit) == 0) {
                event(held == bit ? MotionEvent.ACTION_UP : MotionEvent.ACTION_POINTER_UP,held,i);
                held ^= bit;
            }
        }
        for (int i = 0; i < 3; i++) {
            int bit = 1<<i;
            if ((held & bit) == 0 && (next & bit) != 0) {
                event(held == 0 ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_POINTER_DOWN,held|bit,i);
                held |= bit;
            }
        }
    }

    private void key(int x,int y){
        tap(x*2,y*2);
        SystemClock.sleep(165);
    }
    private boolean automatic;
    private int heading;
    private void walk(String path){
        for(int i=0;i<path.length();i++){
            int target="URDL".indexOf(path.charAt(i));
            int relative=automatic?(target+4-heading)%4:target;
            int x=new int[]{153,261,207,99}[relative];
            if(automatic)heading=target;
            key(x,584);
            SystemClock.sleep(106);
        }
    }
    private void analog(int horizontal,int vertical,int millis){
        x[0]=160;walkY=800;
        thumbs(1);
        x[0]+=horizontal*100;walkY+=vertical*100;
        event(MotionEvent.ACTION_MOVE,1,-1);
        SystemClock.sleep(millis);
        thumbs(0);
        SystemClock.sleep(100);
    }
    public void testHunt() throws Exception{
        launch();
        assertEquals("Key Hunt",label());
        capture("menu");
        key(180,480);
        key(91,191);
        assertEquals("Room 1|false|false|false",label());
        capture("guide");
        key(46,135);
        if(label().startsWith("Paused|Free"))key(180,275);
        assertEquals("Paused|Auto|N",label());
        key(180,345);
        analog(1,0,880);
        capture("east");
        key(46,135);
        assertEquals("Paused|Auto|E",label());
        key(180,275);
        assertEquals("Paused|Free|E",label());
        key(180,419);
        x[0]=132;
        walkY=780;
        thumbs(5);
        for(int i=0;i<16;i++){
            x[2]-=5;
            walkY-=6;
            event(MotionEvent.ACTION_MOVE,5,-1);
            SystemClock.sleep(45);
        }
        capture("both");
        thumbs(0);
        key(46,135);
        assertTrue(label().startsWith("Paused|Free"));
        key(180,345);
        key(46,135);
        key(180,419);
        walk("ULLLLLUUUUUUUU");
        assertEquals("Room 1|false|false|true",label());
        walk("U");
        capture("locked");
        key(46,135);
        key(180,419);
        // Align at the hut, then use the free stick across all five legs.
        walk("L");
        analog(0,-1,2150);
        assertEquals("Room 1|true|false|false",label());
        analog(0,1,2220);
        analog(-1,0,2140);
        analog(0,-1,3670);
        analog(1,0,585);
        SystemClock.sleep(1200);
        assertEquals("Escaped 1|false",label());
        key(180,490);
        key(180,485);
        assertEquals("Key Hunt",label());
        key(180,420);
        automatic=true;
        key(91,191);
        String[][] routes={
            {"URRRUUUUUUUU","DDDDDDDDLLLLUUU","DDDLLLLUUUUUUUU"},
            {"UUUUUUUUURR","DLDDLDDDDDDLLLUUUL","ULLUUUU"},
            {"ULLUUUUUL","RDDDDDRRRRRDDD","UUURRUUUUU"},
            {"RURRRRDRRRUUU","DDDLLLUUULLUULUUUULL","RRDDRRUURRRRDDD"},
            {"RRUUUURRDRRRUUU","DDDLLLUUUUURRR","LLLDDLLLLUULLDDDDRRDDL"},
            {"LUURRRUUUUUULLLDDRDDL","RUULUURRRDDRRUURRDDDDRR","LLUUUUR"}
        };
        for(int n=0;n<6;n++){
            heading=0;
            String room="Room "+(n+1);
            assertEquals(room+"|false|false|false",label());
            if(n==2){
                key(321,584);
                capture("tower");
                key(39,584);
            }
            walk(routes[n][0]);
            assertEquals(room+"|false|true|false",label());
            if(n==0){
                walk("DDDDDDDDLLLLU");
                capture("brass");
                walk("UU");
            }else walk(routes[n][1]);
            assertEquals(room+"|true|true|false",label());
            if(n==4)capture("amber");
            walk(routes[n][2]);
            SystemClock.sleep(1300);
            assertEquals("Escaped "+(n+1)+"|true",label());
            if(n==5)capture("escape");
            else key(180,345);
        }
        launch();
        capture("records");
    }
}
