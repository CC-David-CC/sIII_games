package com.ksu.phonegames.game42;

import android.app.*;
import android.content.Intent;
import android.os.SystemClock;
import android.media.AudioManager;
import android.test.InstrumentationTestCase;
import android.util.Log;
import android.view.*;
import java.io.*;

/** Replay input only. Production collision, timing, scoring and simulation stay in control. */
public class ShiftTour extends InstrumentationTestCase {
    Instrumentation inst;
    Dash dash;
    Shift drive;
    File dir;
    private Dash find(View v){
        if(v instanceof Dash)return (Dash)v;
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++){
                Dash child=find(g.getChildAt(i));
                if(child!=null)return child;
            }
        }
        return null;
    }
    void launch(){
        inst=getInstrumentation();
        dir=inst.getTargetContext().getCacheDir();
        Intent i=inst.getTargetContext().getPackageManager().getLaunchIntentForPackage(inst.getTargetContext().getPackageName());
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);
        Activity a=inst.startActivitySync(i);
        SystemClock.sleep(1700);
        dash=find(a.getWindow().getDecorView());
        drive=dash.getD();
    }
    boolean marked(String key){return new File(dir,key).exists();}
    void tap(int x,int y){
        long t=SystemClock.uptimeMillis();
        for(int a=0;a<2;a++){
            MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),a,x*dash.getWidth()/360f,y*dash.getHeight()/640f,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            inst.sendPointerSync(e);e.recycle();SystemClock.sleep(90);
        }
        SystemClock.sleep(185);
    }
    void shot(String name)throws IOException{
        android.graphics.Bitmap b=inst.getUiAutomation().takeScreenshot();
        try(FileOutputStream out=new FileOutputStream(new File(dir,name+".png"))){
            assertTrue(b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out));
        }finally{b.recycle();}
    }
    private long down;
    private void send(int action,int... points){
        int n=points.length/3;
        MotionEvent.PointerProperties[] ids=new MotionEvent.PointerProperties[n];
        MotionEvent.PointerCoords[] xy=new MotionEvent.PointerCoords[n];
        for(int i=0;i<n;i++){
            ids[i]=new MotionEvent.PointerProperties();
            ids[i].id=points[3*i];
            ids[i].toolType=MotionEvent.TOOL_TYPE_FINGER;
            xy[i]=new MotionEvent.PointerCoords();
            xy[i].x=points[3*i+1]*dash.getWidth()/360f;
            xy[i].y=points[3*i+2]*dash.getHeight()/640f;
            xy[i].pressure=1;xy[i].size=.08f;
        }
        long now=SystemClock.uptimeMillis();
        if(action==MotionEvent.ACTION_DOWN)down=now;
        MotionEvent e=MotionEvent.obtain(down,now,action,n,ids,xy,0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);
        inst.sendPointerSync(e);
        e.recycle();
    }
    private static final int DOWN=MotionEvent.ACTION_DOWN,MOVE=MotionEvent.ACTION_MOVE,
        UP=MotionEvent.ACTION_UP,ADD=MotionEvent.ACTION_POINTER_DOWN|256,
        FIRST=MotionEvent.ACTION_POINTER_UP,SECOND=FIRST|256;
    City city(){return drive.getCity();}
    void until(int tick){
        long end=SystemClock.elapsedRealtime()+30000;
        for(;;){
            synchronized(drive){if(city().tick>=tick)return;}
            assertTrue("clock stalled",SystemClock.elapsedRealtime()<end);
            SystemClock.sleep(9);
        }
    }
    private void expectAudio(boolean active)throws Exception {
        java.lang.reflect.Field running=Motor.class.getDeclaredField("running");
        running.setAccessible(true);
        long deadline=SystemClock.uptimeMillis()+2000;
        while(running.getBoolean(dash.getMotor())!=active && SystemClock.uptimeMillis()<deadline)
            SystemClock.sleep(20);
        assertEquals(active,running.getBoolean(dash.getMotor()));
    }
    private void interruptAudio()throws Exception {
        tap(180,414);
        until(city().tick+30);
        expectAudio(true);
        AudioManager audio=(AudioManager)inst.getTargetContext().getSystemService("audio");
        AudioManager.OnAudioFocusChangeListener other=change->{};
        assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED,
            audio.requestAudioFocus(other,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN_TRANSIENT));
        try{expectAudio(false);}finally{audio.abandonAudioFocus(other);}
        expectAudio(true);
        inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
        expectAudio(false);
        assertEquals(1,drive.getScreen());
    }
    public void testStreet()throws Exception{
        assertTrue(getInstrumentation().getTargetContext().getPackageName().endsWith(".tour"));
        if(new File(getInstrumentation().getTargetContext().getCacheDir(),"campaign").exists()){
            new PhoneCampaign(getInstrumentation().getTargetContext()).play();return;
        }
        if(new File(getInstrumentation().getTargetContext().getCacheDir(),"collision").exists()){
            try(DataInputStream in=new DataInputStream(getInstrumentation().getTargetContext().getAssets().open("city.nn"))){
                StreetChecks.bytes=new byte[PolicyBank.BYTES];in.readFully(StreetChecks.bytes);
            }
            StreetChecks.main(new String[0]);return;
        }
        launch();
        if(marked("bench")){new ShiftRun(this).run();return;}
        if(marked("interrupt")){interruptAudio();return;}
        shot("title");
        tap(180,414);
        assertEquals(0,drive.getScreen());
        shot("quay");
        send(DOWN,1,86,494);until(city().tick+87);send(UP,1,86,494);
        assertTrue(city().people[0].z>=2.36&&city().people[0].z<2.48);
        shot("blocked");
        tap(50,453);until(city().tick+26);
        assertEquals(0,city().people[0].car);
        if(marked("gear")){
            Car car=city().cars[0];
            tap(167,451);assertTrue(car.reverse);
            shot("reverse");
            send(DOWN,1,287,490);until(city().tick+48);send(UP,1,287,490);
            assertTrue(car.speed()<-.5);
            tap(167,451);
            assertTrue(car.reverse&&drive.getInput().reverse&&car.brake==0);
            send(DOWN,1,287,620);until(city().tick+100);send(UP,1,287,620);
            assertTrue(car.reverse&&Math.abs(car.speed())<.3);
            tap(328,40);tap(180,414);until(city().tick+20);
            assertTrue(car.reverse);
            tap(167,451);assertFalse(car.reverse);
            return;
        }
        shot("cab");
        send(DOWN,0,90,550);
        send(ADD,0,90,550,1,289,496);
        until(city().tick+70);
        assertTrue(city().cars[0].speed()>1);
        while(city().cars[0].z> -25&&city().tick<1200)SystemClock.sleep(12);
        send(MOVE,0,90,550,1,289,620);
        until(city().tick+150);
        send(SECOND,0,90,550,1,289,620);send(UP,0,90,550);
        tap(292,454);
        assertTrue(city().notice+" z="+city().cars[0].z,city().completed);
        tap(50,454);until(city().tick+24);
        assertEquals(-1,city().people[0].car);
        shot("delivery");
        send(DOWN,1,85,496);send(MotionEvent.ACTION_CANCEL,1,85,496);
        assertEquals(0.0,drive.getFootY(),.01);
        tap(328,40);
        int now=city().tick;
        tap(80,464);
        send(DOWN,1,290,505);send(MOVE,1,35,505);send(UP,1,35,505);
        tap(320,60);tap(66,550);
        assertEquals(2,drive.getScreen());
        assertTrue(drive.getFrame()<city().history.size/2);
        shot("replay");tap(125,600);tap(208,601);shot("impact");
        assertEquals(city().crash,city().history.tick(drive.getFrame()));
        tap(177,550);shot("records");tap(294,590);
        assertEquals(now,city().tick);
        tap(300,601);tap(240,468);tap(175,326);
        assertEquals(1,city().player);
        assertNotNull(drive.getOriginal());
        until(city().tick+190);
        tap(286,452);
        shot("officer");
        tap(322,40);tap(180,570);
        assertEquals(0,city().player);assertEquals(now,city().tick);
        tap(180,573);tap(180,420);
        assertEquals(1,city().shift);
        drive.getStore().flush();
        assertNull(drive.getStore().getError());
        assertEquals(1,City.restore(city().policies,drive.getStore().load()).shift);
        Log.i("SecondShift","shift=2 tick="+city().tick+" score="+city().score+" identity="+city().player);
    }
}
