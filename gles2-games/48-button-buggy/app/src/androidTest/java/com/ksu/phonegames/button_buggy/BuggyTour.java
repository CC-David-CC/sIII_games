package com.ksu.phonegames.button_buggy;

import android.app.Instrumentation;
import android.content.Intent;
import android.os.SystemClock;
import android.test.InstrumentationTestCase;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.io.*;

public class BuggyTour extends InstrumentationTestCase {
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
    public void testTrail()throws Exception{
        launch();see("Workshop");
        tap(34,302);
        for(int i=0;i<3;i++)tap(67,395+i*59);
        see("Workshop 1 000");
        capture("garage");
        tap(40,588);tap(315,590);capture("guide");
        tap(180,589);see("Driving 1");
        tap(323,30);see("Paused");
        capture("pause");tap(179,255);see("Driving");
        for(int i=1;i<=3;i++){
            see("Driving "+i);
            tap(180,551);
            see("stars "+i);
            capture("trail"+i);
        }
        see("Arrived 1 stars 3 repairs 0");capture("home");
        tap(180,435);see("Workshop 2 000");
        tap(180,589);
        for(int j=0;j<3;j++){
            see("Pit "+(j+1));capture("fix"+j);
            tap(j<2?180:295,524);
            see("Driving "+(j+1));
        }
        see("Arrived 2 stars 0 repairs 3");
        tap(180,435);see("Workshop 3");
        tap(295,396);tap(295,454);tap(180,511);
        see("Workshop 3 221");capture("paddles");
        tap(189,590);see("Driving");
        SystemClock.sleep(1350);capture("stream");
        see("Driving 3");SystemClock.sleep(2400);capture("balloon");
        see("Arrived 3 stars 0 repairs 0");
        launch();see("Workshop 3 221");capture("return");
        // Choose each remaining trail from its visible tab. No mid-run repair
        // is needed for a correct build, even if a child never uses the jump.
        String[] builds={"022","101","210"};
        for(int i=0;i<builds.length;i++){
            int course=i+4;
            tap(37+57*(course-1),302);
            for(int row=0;row<3;row++){
                int column=builds[i].charAt(row)-'0';
                tap(65+115*column,396+row*59);
            }
            see("Workshop "+course+" "+builds[i]);
            tap(180,589);
            for(int stretch=1;stretch<=3;stretch++)see("Driving "+stretch);
            see("Arrived "+course+" stars 0 repairs 0");
            capture("finish"+course);
            tap(180,581);see("Workshop "+course);
        }
        launch();see("Workshop 6 210");capture("lastBuild");
    }
}
