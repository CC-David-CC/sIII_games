package com.ksu.phonegames.game42;

import android.app.*;
import android.content.Intent;
import android.os.SystemClock;
import android.test.InstrumentationTestCase;
import android.util.Log;
import android.view.*;
import java.io.*;

/** Replay input only. Production collision, timing, scoring and simulation stay in control. */
public class RoadTour extends InstrumentationTestCase {
    Instrumentation inst;
    Dash dash;
    Drive drive;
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
    static final class Input implements Drive.InputStream {
        final Tape tape;
        Input(Tape t){tape=t;}
        public void sample(Drive d,Controls out){tape.read(d,(int)d.ticks,out);}
    }
    void drive(int event,boolean capture)throws Exception{
        Tape t=Tape.load(inst.getContext().getAssets().open("e"+event+"m0.g42"));
        synchronized(drive){drive.feed=new Input(t);}
        tap(172,167+event*56);
        long end=SystemClock.uptimeMillis()+15000+t.duration*1000/60;
        int progress=-1;
        while(SystemClock.uptimeMillis()<end){
            int index;
            synchronized(drive){
                if(drive.screen==4)break;
                assertEquals("event "+event,event,drive.race.id);
                index=drive.race.index;
            }
            if(progress!=index){
                progress=index;
                Log.i("RoadTest","event="+event+" gate="+index+" tick="+drive.ticks);
                if(capture)shot("drive"+event+"-"+index);
            }
            SystemClock.sleep(120);
        }
        synchronized(drive){
            Race r=drive.race;
            Log.i("RoadTest","event="+event+" ticks="+r.time+" penalty="+r.penalty+" gate="+r.index+" practice="+r.practice+
                " mismatch="+t.firstMismatch+" xyz="+drive.player.x+","+drive.player.y+","+drive.player.z);
            drive.feed=null;
            assertTrue("Event "+event+" gate "+r.index,r.done);
            assertFalse("Unscored "+r.why,r.practice);
            assertEquals(t.duration,r.total());
        }
        if(capture)shot("end"+event);
    }
    public void testDrive()throws Exception{
        launch();
        assertTrue("isolated test package",inst.getTargetContext().getPackageName().endsWith(".tour"));
        if(marked("survey")){tap(301,97);RoadSurvey.run(this);return;}
        if(marked("touch")){TouchTour.run(this);return;}
        if(marked("restore")){TouchTour.verify(this);return;}
        tap(301,97);  // skip the first-drive banner
        if(marked("gear")){TouchTour.gears(this);return;}
        boolean all=marked("campaign");
        tap(303,35);
        for(int i=0;i<4;i++)if(marked(Drive.MODES[i])){
            tap(98+152*(i%2),310+60*(i/2));
            synchronized(drive){assertEquals(i,drive.mode);}
        }
        tap(96,500);
        if(new File(dir,"high").exists()){
            SystemClock.sleep(5200);
            dash.getScene().getPerf().start();
            drive(3,false);
            dash.getScene().getPerf().end();
        }else if(new File(dir,"bench").exists()){
            Workload route=new Workload(drive);
            Perf perf=dash.getScene().getPerf();
            int seconds=1020;
            try(BufferedReader r=new BufferedReader(new FileReader(new File(dir,"length")))){
                seconds=Integer.parseInt(r.readLine().trim());
            }catch(IOException ignored){}
            final int duration=seconds*60;
            SystemClock.sleep(5500);
            synchronized(drive){
                drive.feed=new Drive.InputStream(){
                    public void sample(Drive d,Controls c){
                        if(d.ticks==0)perf.start();
                        route.control(d,c);
                        if(d.ticks==duration-1)perf.end();
                    }
                };
            }
            tap(168,167);
            long limit=SystemClock.uptimeMillis()+seconds*1000L+12000;
            while(SystemClock.uptimeMillis()<limit){
                synchronized(drive){if(drive.ticks>=duration)break;}
                SystemClock.sleep(100);
            }
            assertTrue(drive.ticks>=duration);
            tap(301,34);
        }else if(all){
            for(int i=1;i<=6;i++){
                drive(i,false);
                if(i<6)tap(180,453);
            }
        }else drive(1,true);
    }
}
