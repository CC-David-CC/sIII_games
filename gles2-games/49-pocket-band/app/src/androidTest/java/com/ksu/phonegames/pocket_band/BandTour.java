package com.ksu.phonegames.pocket_band;

import android.app.Instrumentation;
import android.content.Intent;
import android.os.SystemClock;
import android.test.InstrumentationTestCase;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.io.*;

public class BandTour extends InstrumentationTestCase {
    private void tap(int x,int y){
        long t=SystemClock.uptimeMillis();
        for(int action=0;action<=1;action++){
            MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),action,x*2,y*2,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getInstrumentation().sendPointerSync(e);
            e.recycle();
            SystemClock.sleep(action==0?70:105);
        }
    }
    private void launch(){
        Instrumentation i=getInstrumentation();
        String p=i.getTargetContext().getPackageName();
        assertTrue(p.endsWith(".tour"));
        Intent intent=i.getTargetContext().getPackageManager().getLaunchIntentForPackage(p);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
        i.startActivitySync(intent);
        SystemClock.sleep(1100);
    }
    private String description(AccessibilityNodeInfo node){
        if(node==null)return "";
        if(node.getContentDescription()!=null)return node.getContentDescription().toString();
        for(int i=0;i<node.getChildCount();i++){
            String child=description(node.getChild(i));if(!child.isEmpty())return child;
        }
        return "";
    }
    private void see(String expected){
        long end=SystemClock.uptimeMillis()+15500;
        String s="";
        do{
            s=description(getInstrumentation().getUiAutomation().getRootInActiveWindow());
            if(s.contains(expected))return;
            SystemClock.sleep(70);
        }while(SystemClock.uptimeMillis()<end);
        fail("Expected "+expected+" on "+s);
    }
    private void capture(String name)throws IOException{
        Instrumentation i=getInstrumentation();
        android.graphics.Bitmap screen=i.getUiAutomation().takeScreenshot();
        File f=new File(i.getTargetContext().getCacheDir(),name+".png");
        try(FileOutputStream out=new FileOutputStream(f)){
            assertTrue(screen.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out));
        }finally{screen.recycle();}
    }
    private void play(String sheet){
        for(char c:sheet.toCharArray())if(c!='-'){
            int n=c-'0';
            tap(65+n%3*115,362+n/3*87);
        }
    }
    public void testBand()throws Exception{
        launch();see("Studio");
        // Start from an empty score even on a repeated tour with saved notes.
        String s=description(getInstrumentation().getUiAutomation().getRootInActiveWindow());
        if(!s.contains(" 0 notes")){
            tap(300,595);see("Clear all");tap(165,410);see(" 0 notes");
        }
        tap(65,111);see("Studio Bells 0 notes");
        capture("studio");
        play("0");see("Bells 1 notes Stop");
        tap(65,111);
        play("1");see("Bells 2 notes Stop");see("Tap Drums or Horns to join Bells");
        play("234532");see("Bells 8 notes Loop");capture("bells");
        tap(180,124);see("Drums 8 notes Loop");see("Tap Record to add Drums");
        tap(60,247);see("Drums 8 notes Stop Record");
        play("120210");
        see("Drums 14 notes");capture("drums");
        tap(146,535);see("Drums 14 notes Loop");
        tap(292,126);see("Horns 14 notes Loop");tap(50,528);
        play("5");see("Horns 15 notes Loop");capture("layers");
        tap(320,24);see("Paused 15 notes");capture("pause");
        tap(158,384);see("Horns 15 notes Loop");tap(310,528);
        see("Horns 14 notes Stop");
        tap(89,596);see("Patterns");capture("songs");
        String[] patterns={"0-0-2---","1-3-1-3-","023-32--","0-235-3-","44-224-0","5-310132","121-343-","00422451","53025310"};
        tap(57,245);
        for(int i=0;i<patterns.length;i++){
            see("Listen "+(i+1));
            if(i==0||i==5){SystemClock.sleep(650);capture("listen"+i);}
            see("Repeat "+(i+1)+" pad");
            if(i==0){
                play("3");see("Repeat 1 pad 1");capture("hint");
                tap(182,528);see("Listen 1");see("Repeat 1 pad 1");
            }
            play(patterns[i]);
            see("Solved "+(i+1)+" medal "+(i==0?1:2));
            if(i<8)tap(107,534);
        }
        capture("finish");
        tap(266,533);see("Replace Horns");
        tap(180,415);see("Studio Horns 22 notes");
        tap(144,535);see("22 notes Loop");capture("mix");
        launch();see("Studio Horns 22 notes Stop");
        tap(90,591);see("Patterns 9");capture("album");
    }
}
