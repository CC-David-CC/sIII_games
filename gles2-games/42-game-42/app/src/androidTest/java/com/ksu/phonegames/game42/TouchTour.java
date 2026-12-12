package com.ksu.phonegames.game42;

import android.content.*;
import android.os.SystemClock;
import android.util.Log;
import android.view.*;
import static junit.framework.Assert.*;
import static java.lang.Math.*;

/** Physical touchscreen coordinates, including independently moving pointer IDs.
 * This test never installs a feed, changes a simulated pose or writes a record. */
final class TouchTour {
    private final RoadTour tour;
    private final Drive d;
    private final Context app;
    private final SharedPreferences prefs;
    private long down;
    private static final String KEY="v1.1.0";
    private TouchTour(RoadTour t){
        tour=t; d=t.drive;app=t.inst.getTargetContext();
        prefs=app.getSharedPreferences("harbor",0);
    }
    static void run(RoadTour t)throws Exception{new TouchTour(t).exercise();}
    static void verify(RoadTour t){
        TouchTour s=new TouchTour(t);
        assertTrue(s.prefs.getBoolean("learned",false));
        assertTrue(s.prefs.getInt(KEY,0)>0);
        assertEquals(2,s.d.model);
        assertEquals(0,s.d.race.id);
        s.released();
        Log.i("RoadTest","restored to garage, van, best ticks="+s.prefs.getInt(KEY,0));
    }
    private void tap(int x,int y){tour.tap(x,y);}
    private void send(int action,int... points){
        int n=points.length/3;
        MotionEvent.PointerProperties[] ids=new MotionEvent.PointerProperties[n];
        MotionEvent.PointerCoords[] xy=new MotionEvent.PointerCoords[n];
        for(int i=0;i<n;i++){
            ids[i]=new MotionEvent.PointerProperties();
            ids[i].id=points[3*i];
            ids[i].toolType=MotionEvent.TOOL_TYPE_FINGER;
            xy[i]=new MotionEvent.PointerCoords();
            xy[i].x=points[3*i+1]*tour.dash.getWidth()/360f;
            xy[i].y=points[3*i+2]*tour.dash.getHeight()/640f;
            xy[i].pressure=1;xy[i].size=.08f;
        }
        long now=SystemClock.uptimeMillis();
        if(action==MotionEvent.ACTION_DOWN)down=now;
        MotionEvent e=MotionEvent.obtain(down,now,action,n,ids,xy,0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);
        tour.inst.sendPointerSync(e);
        e.recycle();
    }
    private static final int DOWN=MotionEvent.ACTION_DOWN,MOVE=MotionEvent.ACTION_MOVE,
        UP=MotionEvent.ACTION_UP,ADD=MotionEvent.ACTION_POINTER_DOWN|256,
        FIRST=MotionEvent.ACTION_POINTER_UP,SECOND=FIRST|256;
    private void released(){
        synchronized(d){
            Controls c=d.controls;
            assertTrue(c.gas==0&&c.brake==0&&c.hand==0&&c.steer==0&&!c.look);
        }
    }
    private void lesson()throws Exception{
        assertFalse("requires fresh isolated save",prefs.getBoolean("learned",false));
        tour.shot("lesson");
        send(DOWN,4,284,452);
        SystemClock.sleep(750);
        send(ADD,4,284,452,9,65,530);
        send(MOVE,4,284,452,9,102,530);
        SystemClock.sleep(360);
        synchronized(d){assertTrue(d.controls.gas>.9&&d.controls.steer>.4&&d.player.speed()>1);}
        send(SECOND,4,284,452,9,102,530);
        send(MOVE,4,287,610);
        SystemClock.sleep(1200);
        send(UP,4,287,610);
        send(DOWN,6,171,39);
        SystemClock.sleep(450);
        synchronized(d){assertTrue(d.cam.back>1.3);}
        send(UP,6,171,39);
        tap(301,34);tap(225,189);
        assertTrue("completed hands-on lesson",prefs.getBoolean("learned",false));
        released();
        Log.i("RoadTest","lesson completed with two pointers and rear view");
    }
    static void gears(RoadTour tour)throws Exception{new TouchTour(tour).gears();}
    private void gears()throws Exception{
        tap(90,452);
        synchronized(d){assertTrue(d.player.reverse);}
        tour.shot("reverse");
        send(DOWN,1,286,449);SystemClock.sleep(800);send(UP,1,286,449);
        synchronized(d){assertTrue(d.player.speed()<-.5);}
        tap(90,452);
        synchronized(d){assertTrue(d.player.reverse&&d.controls.reverse&&d.player.brake==0);}
        send(DOWN,1,286,617);SystemClock.sleep(1600);send(UP,1,286,617);
        synchronized(d){assertTrue(d.player.reverse&&abs(d.player.speed())<.3);}
        tap(300,35);tap(180,122);
        synchronized(d){assertTrue(d.player.reverse);}
        tap(90,452);
        synchronized(d){assertFalse(d.player.reverse);}
    }
    private void fingers(){
        send(DOWN,1,72,529);send(ADD,1,72,529,7,280,453);
        send(MOVE,1,315,514,7,57,452);
        SystemClock.sleep(110);
        synchronized(d){assertTrue(d.controls.steer>.95&&d.controls.gas==0);}
        send(MOVE,1,4,529,7,206,555);
        SystemClock.sleep(110);
        synchronized(d){assertTrue(d.controls.steer<-.9&&d.controls.hand==1);}
        send(FIRST,1,4,529,7,206,555);
        send(MOVE,7,281,452);
        SystemClock.sleep(90);
        synchronized(d){assertTrue(d.controls.steer==0&&d.controls.gas>.9);}
        send(MotionEvent.ACTION_CANCEL,7,281,452);
        SystemClock.sleep(90);
        released();
        send(DOWN,4,282,452);
        send(ADD,4,282,452,7,300,33);
        send(SECOND,4,282,452,7,300,33);
        send(UP,4,282,452);
        SystemClock.sleep(300);
        synchronized(d){assertEquals(1,d.screen);}
        released();
        tap(180,122);
        released();
        Log.i("RoadTest","pointer ownership, cancellation and pause passed");
    }
    private void settings(){
        tour.inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
        SystemClock.sleep(450);
        tap(94,435);
        synchronized(d){assertEquals(5,d.screen);}
        tap(89,157);tap(255,157);tap(90,223);tap(250,223);
        assertTrue(prefs.getBoolean("mirror",false));
        assertTrue(prefs.getBoolean("mute",false));
        assertFalse(d.ghost.visible);
        tap(184,535);tap(184,123);
        send(DOWN,1,263,530);send(ADD,1,263,530,3,86,451);
        send(MOVE,1,299,530,3,86,451);
        SystemClock.sleep(220);
        synchronized(d){assertTrue(d.controls.steer>.3&&d.controls.gas>.9);}
        send(SECOND,1,299,530,3,86,451);send(UP,1,299,530);
        tap(300,36);tap(94,435);
        tap(89,157);tap(255,157);tap(255,157);tap(90,223);tap(250,223);
        tap(184,535);tap(184,123);
        released();
        assertTrue(!prefs.getBoolean("mirror",true)&&!prefs.getBoolean("mute",true));
        assertTrue(prefs.getFloat("gain",0)==1f&&d.ghost.visible);
    }
    private void views(){
        tap(300,37);tap(180,245);
        long at;
        synchronized(d){assertEquals(2,d.screen);at=d.ticks;}
        for(int i=0;i<4;i++){
            tap(45+89*i,605);
            tap(173,487);
            synchronized(d){assertEquals(i,d.mode);assertEquals(at,d.ticks);}
        }
        send(DOWN,8,129,308);send(MOVE,8,217,353);send(UP,8,217,353);
        SystemClock.sleep(200);
        synchronized(d){assertTrue(abs(d.cam.orbit)>.2);}
        tap(175,37);
        synchronized(d){assertEquals(at+1,d.ticks);}
        tap(55,37);
        synchronized(d){assertEquals(0,d.screen);assertTrue(d.cam.orbit==0);}
    }
    /** Follow the compact Stop Line drive using the real pedal hit area.
     * The final approach applies proportional braking from measured distance. */
    private int stopLine()throws Exception{
        tap(300,37);tap(96,500);
        tap(180,51);assertEquals(1,prefs.getInt("car",-1));
        tap(70,51);tap(171,224);
        synchronized(d){assertEquals(1,d.race.id);assertNull(d.feed);}
        send(DOWN,4,285,451);
        int y=451;
        long until=SystemClock.uptimeMillis()+25000;
        while(SystemClock.uptimeMillis()<until){
            double v,left;
            synchronized(d){
                if(d.screen==4)break;
                v=d.player.speed();left=-72-d.player.x;
            }
            double target=sqrt(max(0,8.8*(left-.18*v)));
            if(left<1.3)target=max(0,left);
            double delta=target-v;
            double pedal=left<.65?-1:delta>0?min(1,.07+.45*delta):max(-1,.42*delta);
            int pos=(int)round(pedal>0?520-56*pedal:534-62*pedal);
            if(pos!=y){send(MOVE,4,285,pos);y=pos;}
            SystemClock.sleep(80);
        }
        send(UP,4,285,y);
        SystemClock.sleep(300);
        int best=prefs.getInt(KEY,0);
        synchronized(d){
            assertTrue("stop near x="+d.player.x,d.race.done&&!d.race.practice);
            assertEquals(d.race.total(),best);
        }
        tour.shot("touch-result");
        Log.i("RoadTest","automated touch Stop Line best ticks="+best);
        return best;
    }
    private void exercise()throws Exception{
        lesson();fingers();views();settings();
        int best=stopLine();
        tap(180,376);
        synchronized(d){assertTrue(d.ghost.ready());assertEquals(1,d.race.id);}
        send(DOWN,3,286,453);SystemClock.sleep(1100);send(UP,3,286,453);
        tap(300,36);tap(252,185);
        synchronized(d){assertTrue(d.race.practice);}
        tap(300,36);tap(253,507);
        tap(300,36);tap(253,507);
        assertEquals(best,prefs.getInt(KEY,0));
        Log.i("RoadTest","invalidated attempt and restarts preserved best");
        send(DOWN,5,287,450);
        SystemClock.sleep(220);
        Intent home=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        app.startActivity(home);
        SystemClock.sleep(1200);
        released();
        synchronized(d){assertEquals(1,d.screen);}
        Intent reopen=app.getPackageManager().getLaunchIntentForPackage(app.getPackageName());
        reopen.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        app.startActivity(reopen);
        SystemClock.sleep(1600);
        assertEquals(best,prefs.getInt(KEY,0));
        released();
        tap(96,500);tap(285,50);tap(170,167);
        synchronized(d){assertEquals(2,d.model);assertEquals(0,d.race.id);}
        Log.i("RoadTest","resume, save and car switch passed");
    }
}
