package com.ksu.phonegames.memory_pairs;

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
public class MemoryTour extends InstrumentationTestCase {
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

    private void pick(int i,int level) {
        tap(108+168*(i%4),540-96*level+192*(i/4));
    }
    private String[] cards() {
        String s=label();
        assertTrue(s,s.contains("|"));
        return s.substring(s.indexOf('|')+1).split(",");
    }
    private void solve(int level) throws Exception {
        int n=8+4*level;
        String[] known=new String[n];
        boolean[] done=new boolean[n];
        int matched=0;
        boolean checked=false;
        while(matched<n){
            int a=-1,b=-1;
            for(int i=0;i<n;i++) if(!done[i] && known[i]!=null)
                for(int j=i+1;j<n;j++) if(!done[j] && known[i].equals(known[j])){a=i;b=j;}
            if(a<0) for(int i=0;i<n;i++)if(known[i]==null){a=i;break;}
            assertTrue(a>=0);
            pick(a,level);
            SystemClock.sleep(240);
            known[a]=cards()[a];
            assertFalse("_".equals(known[a]));
            if(level==0 && matched==0 && a==0 && !checked){
                tap(622,54);
                SystemClock.sleep(250);
                assertTrue(label().startsWith("Paused"));
                tap(360,760);
                SystemClock.sleep(240);
                assertEquals(known[a],cards()[a]);
            }
            if(b<0) for(int i=0;i<n;i++)if(i!=a && !done[i] && known[a].equals(known[i])){b=i;break;}
            if(b<0) for(int i=0;i<n;i++)if(known[i]==null){b=i;break;}
            assertTrue(b>=0);
            pick(b,level);
            if(!checked && matched<n-2){
                int other=0;
                while(other==a || other==b || done[other])other++;
                pick(other,level);
                SystemClock.sleep(120);
                String[] face=cards();
                assertEquals("_",face[other]);
                checked=!known[a].equals(face[b]);
                if(checked)capture("miss"+level);
                known[b]=face[b];
            }else if(matched==n-2)known[b]=known[a];
            else {
                SystemClock.sleep(160);
                known[b]=cards()[b];
            }
            assertFalse("_".equals(known[b]));
            if(known[a].equals(known[b])){
                done[a]=done[b]=true;
                matched+=2;
                SystemClock.sleep(600);
                if(matched==2){
                    pick(a,level);
                    SystemClock.sleep(150);
                    assertEquals(known[a],cards()[a]);
                    capture("pair"+level);
                }
            } else SystemClock.sleep(1080);
        }
        assertTrue(label(),label().contains("cleared"));
        capture("clear"+level);
    }
    public void testTour() throws Exception {
        launch();
        capture("menu");
        tap(360,753);
        for(int i=0;i<3;i++){
            SystemClock.sleep(300);
            solve(i);
            if(i<2)tap(360,760);
        }
        tap(360,1010);
        tap(140,492);
        tap(360,1008);
        SystemClock.sleep(500);
        String[] preview=cards();
        int j=1;
        while(preview[j].equals(preview[0]))j++;
        SystemClock.sleep(4080);
        for(int i=0;i<3;i++){
            pick(0,0);pick(j,0);SystemClock.sleep(1210);
        }
        assertTrue(label(),label().startsWith("Out of air"));
        capture("air");
        tap(360,888);
        SystemClock.sleep(480);
        assertFalse("_".equals(cards()[0]));
        // Learn the shuffled retry from the four-second visible preview.
        for(int size=0;size<3;size++) {
            if(size>0) {
                tap(360,760);
                SystemClock.sleep(480);
            }
            String[] retry=cards();
            assertEquals(8+4*size,retry.length);
            for(String visible:retry)assertFalse("_".equals(visible));
            SystemClock.sleep(4200);
            for(String visible:cards())assertEquals("_",visible);
            for(int a=0;a<retry.length;a++){
                for(int b=a+1;b<retry.length;b++)if(retry[a].equals(retry[b])){
                    pick(a,size);
                    SystemClock.sleep(170);
                    assertEquals(retry[a],cards()[a]);
                    pick(b,size);
                    SystemClock.sleep(630);
                }
            }
            String clear=size==2?"Deep sea cleared ":"Reef cleared ";
            assertEquals(clear+(4+2*size),label());
            capture(size==0?"airCleared":"airCleared"+size);
        }
    }
}
