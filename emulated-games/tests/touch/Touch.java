// SPDX-License-Identifier: GPL-2.0-only
package com.ksu.carttouch;
import android.app.*;
import android.os.*;
import android.content.Intent;
import android.graphics.Bitmap;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import java.io.*;

public class Touch extends Instrumentation {
    private String sequence,variant,target;
    private UiAutomation ui;
    private static final String KEYS="mvxseabudlrpkotqynfhLRXYBPD";
    private static final int[][] XY={{130,730},{360,730},{590,730},{471,1152},{249,1152},{610,889},
        {447,990},{178,840},{178,1042},{76,940},{280,940},{360,817},{191,921},{532,922},{192,1024},
        {530,1020},{531,1080},{190,1080},{438,837},{360,1230},
        {128,609},{592,609},{522,836},{405,944},{522,1052},{490,350},{360,609}};
    public void onCreate(Bundle args) {
        super.onCreate(args);
        sequence=args.getString("keys");
        variant=args.getString("game");
        start();
    }
    private void focus() {
        AccessibilityNodeInfo root=ui.getRootInActiveWindow();
        if(root==null) { SystemClock.sleep(120); root=ui.getRootInActiveWindow(); }
        String name=root==null?"":String.valueOf(root.getPackageName());
        if(!name.matches("com[.]ksu[.]cartridge[.][a-z0-9]+[.]tour") ||
                (target!=null && !target.equals(name))) throw new IllegalStateException("Test lost focus");
        target=name;
    }
    private void shot(String tag) throws IOException {
        if(variant==null || !tag.matches("[a-z0-9]+")) throw new IllegalArgumentException();
        Bitmap image=ui.takeScreenshot();
        focus();
        if(image==null || image.getWidth()!=720 || image.getHeight()!=1280)throw new IOException("Capture failed");
        try(FileOutputStream f=getContext().openFileOutput(variant+"-"+tag+".png",0)){
            if(!image.compress(Bitmap.CompressFormat.PNG,100,f))throw new IOException("PNG failed");
        }
        image.recycle();
    }
    private void motion(long start,int action,int... points) {
        int n=points.length/2;
        MotionEvent.PointerProperties[] props=new MotionEvent.PointerProperties[n];
        MotionEvent.PointerCoords[] coords=new MotionEvent.PointerCoords[n];
        for(int j=0;j<n;j++){
            props[j]=new MotionEvent.PointerProperties();
            props[j].id=j;
            props[j].toolType=MotionEvent.TOOL_TYPE_FINGER;
            coords[j]=new MotionEvent.PointerCoords();
            coords[j].x=points[j*2];coords[j].y=points[j*2+1];
            coords[j].size=coords[j].pressure=1;
        }
        MotionEvent e=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,n,props,coords,
             0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);
        boolean ok=ui.injectInputEvent(e,true); e.recycle();
        if(!ok) throw new IllegalStateException("Touch rejected");
    }
    private void tap(String item){
        long t=SystemClock.uptimeMillis();
        if(item.equals("jump")){
            motion(t,0,280,940);SystemClock.sleep(310);
            motion(t,261,280,940,610,889);SystemClock.sleep(170);
            motion(t,262,280,940,610,889);SystemClock.sleep(300);
            motion(t,1,280,940);
        } else {
            int n=item.length()==1 ? 86 : Integer.parseInt(item.substring(1));
            int[] point=XY[KEYS.indexOf(item.charAt(0))];
            motion(t,0,point); SystemClock.sleep(n); motion(t,1,point);
        }
        SystemClock.sleep(145);
    }
    public void onStart() {
        Bundle result=new Bundle();
        try {
            ui=getUiAutomation();
            if(variant!=null) {
                if(!variant.matches("[a-z0-9]+"))throw new IllegalArgumentException();
                target="com.ksu.cartridge."+variant+".tour";
                Intent i=new Intent(Intent.ACTION_MAIN).setClassName(target,"com.ksu.cartridge.Play")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(i);
                long until=SystemClock.uptimeMillis()+10000;
                while(true){
                    AccessibilityNodeInfo root=ui.getRootInActiveWindow();
                    if(root!=null && target.contentEquals(String.valueOf(root.getPackageName())))break;
                    if(SystemClock.uptimeMillis()>until)throw new IllegalStateException("Target unavailable");
                    SystemClock.sleep(90);
                }
                SystemClock.sleep(1250);
            } else SystemClock.sleep(120);
            for(String item:sequence.split(",")){
                if(Character.isDigit(item.charAt(0))){SystemClock.sleep(Integer.parseInt(item));continue;}
                focus();
                if(item.startsWith("pic"))shot(item.substring(3));
                else tap(item);
            }
            result.putString("stream","PASS "+sequence);
            finish(-1,result);
        } catch(Exception e) {
            result.putString("stream","ERROR "+android.util.Log.getStackTraceString(e));
            finish(0,result);
        }
    }
}
