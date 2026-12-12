package com.ksu.phonegames.keeper41;

import android.app.*;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.test.InstrumentationTestCase;
import android.util.Log;
import android.view.*;
import java.io.*;
import java.util.Locale;
import static android.os.SystemClock.sleep;
import static android.view.MotionEvent.*;

/** Black-box inputs. Read activity state only for coordinates, timing and assertions. */
public class KeeperTour extends InstrumentationTestCase {
    private Instrumentation inst;
    private Activity host;
    private Dial dial;
    private File cache;
    private PrintWriter trace;
    private float sx,sy;
    private long down;
    private static final String TAG="K41Perf";

    private String config(String file,String fallback)throws IOException{
        File f=new File(cache,file);
        if(!f.isFile())return fallback;
        try(BufferedReader r=new BufferedReader(new FileReader(f))){
            String value=r.readLine();
            return value==null?fallback:value.trim();
        }
    }
    private Dial find(View v){
        if(v instanceof Dial)return (Dial)v;
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++){
                Dial d=find(g.getChildAt(i));
                if(d!=null)return d;
            }
        }
        return null;
    }
    private interface Reading{int get();}
    private int read(Reading r){
        int[] out={0};
        inst.runOnMainSync(()->out[0]=r.get());
        return out[0];
    }
    private int page(){return read(()->dial.getPage());}
    private int time(){return read(()->dial.getS().world.tick);}
    private int count(){return read(()->dial.getS().count);}
    private int floor(){return read(()->dial.getS().room.floor);}
    private int shown(){return read(()->dial.getShown().tick);}
    private void launch(){
        Intent i=inst.getTargetContext().getPackageManager().getLaunchIntentForPackage(inst.getTargetContext().getPackageName());
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);
        host=inst.startActivitySync(i);
        sleep(1200);
        inst.runOnMainSync(()->dial=find(host.getWindow().getDecorView()));
        assertNotNull(dial);
        sx=dial.getWidth()/360f;sy=dial.getHeight()/640f;
        assertEquals(720,dial.getWidth());assertEquals(1280,dial.getHeight());
        log("launch page "+page()+" floor "+floor()+" tick "+time());
    }
    private void log(String message){
        trace.println(SystemClock.uptimeMillis()+" "+message);
        trace.flush();
    }
    private void event(int action,float x,float y){
        long now=SystemClock.uptimeMillis();
        if(action==ACTION_DOWN)down=now;
        MotionEvent e=MotionEvent.obtain(down,now,action,x*sx,y*sy,0);
        e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try{inst.sendPointerSync(e);}finally{e.recycle();}
    }
    private void second(int action){
        PointerProperties[] p={new PointerProperties(),new PointerProperties()};
        PointerCoords[] c={new PointerCoords(),new PointerCoords()};
        for(int i=0;i<2;i++){
            p[i].id=i;p[i].toolType=TOOL_TYPE_FINGER;
            c[i].x=(i==0?45:100)*sx;c[i].y=(i==0?548:604)*sy;
            c[i].pressure=1;c[i].size=1;
        }
        MotionEvent e=MotionEvent.obtain(down,SystemClock.uptimeMillis(),action|(1<<ACTION_POINTER_INDEX_SHIFT),
            2,p,c,0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);
        try{inst.sendPointerSync(e);}finally{e.recycle();}
    }
    private void tap(float x,float y){
        event(ACTION_DOWN,x,y);sleep(22);event(ACTION_UP,x,y);sleep(83);
    }
    private void order(String id){
        float[] xy=new float[2];
        inst.runOnMainSync(()->{
            Room r=dial.getS().room;
            int c=r.nodes[r.index(id)].cell;
            xy[0]=dial.x(c);xy[1]=dial.y(c);
        });
        tap(xy[0],xy[1]);
        int tick=read(()->{
            Tape t=dial.getS().tapes[0];
            return t.size==0?-1:t.tick[t.size-1];
        });
        assertTrue("missed "+id,tick>=0);
        log("order "+id+" at "+tick);
    }
    private void until(int tick){
        long end=SystemClock.uptimeMillis()+35000;
        int t;
        while((t=time())<tick){
            if(SystemClock.uptimeMillis()>end)fail("stuck at "+t+" before "+tick+" page "+page());
            sleep(Math.max(12,Math.min(700,(tick-t-1)*32)));
        }
    }
    private void win(){
        long end=SystemClock.uptimeMillis()+30500;
        while(read(()->dial.getS().world.won?1:0)!=1){
            if(SystemClock.uptimeMillis()>end||time()>=900)fail("floor "+floor()+" failed at "+time());
            sleep(120);
        }
        log("win floor "+floor()+" tick "+time()+" echoes "+count());
        sleep(270);
    }
    private void select(int floor){
        if(page()==8)tap(180,370);
        else if(page()==1)tap(100,242);
        else if(page()==0){
            if(read(()->dial.getS().world.timeout||dial.getS().world.won?1:0)==1)tap(180,478);
            else{tap(310,29);tap(100,242);}
        }
        assertEquals(3,page());
        tap(78+102*((floor-1)%3),180+80*((floor-1)/3));
        assertEquals(0,page());assertEquals(floor,floor());
        if(count()!=0||time()!=0){tap(310,29);tap(96,301);}
        assertEquals(0,time());assertEquals(0,count());
        log("selected floor "+floor);
    }
    private void shot(String name)throws IOException{
        sleep(150);
        Bitmap b=inst.getUiAutomation().takeScreenshot();
        assertNotNull(b);
        try(FileOutputStream out=new FileOutputStream(new File(cache,name+".png"))){
            assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,out));
        }finally{b.recycle();}
    }
    private void keep(int expected){
        tap(96,605);
        assertEquals(expected,count());assertEquals(0,time());
    }
    private void back(){
        inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);sleep(180);
    }
    private void gestureChecks(){
        event(ACTION_DOWN,45,548);event(ACTION_CANCEL,45,548);sleep(200);
        assertEquals(0,time());
        event(ACTION_DOWN,45,548);second(ACTION_POINTER_DOWN);second(ACTION_POINTER_UP);
        event(ACTION_UP,45,548);sleep(300);
        assertTrue(time()>0);assertEquals(0,count());
        back();assertEquals(1,page());
        int t=time();sleep(550);assertEquals(t,time());
        back();assertEquals(0,page());
        sleep(250);assertTrue(time()>t&&time()<t+16);
        tap(211,547);assertEquals(0,time());
        log("cancel, secondary pointer, Back, frozen pause and resume passed");
    }
    private static float ruler(int t){return 53+282*t/900f;}
    private void scrub(int from,int to){
        event(ACTION_DOWN,ruler(from),440);
        for(int i=1;i<8;i++){
            event(ACTION_MOVE,ruler(from+(to-from)*i/8),438);
            sleep(12);
        }
        sleep(40);
        event(ACTION_MOVE,ruler(to),440);
        sleep(40);
        event(ACTION_UP,ruler(to),440);sleep(180);
        int actual=shown();
        log("scrub x="+(ruler(to)*sx)+" y="+(440*sy)+" target="+to+" actual="+actual);
        assertEquals(to,actual);
    }
    private void discovery()throws Exception{
        select(2);gestureChecks();
        order("W");until(68);
        assertTrue(read(()->dial.getS().world.actors[0].blocked)>=0);
        shot("02-blocked");keep(1);
        tap(45,548);until(72);
        assertTrue(read(()->dial.getS().world.actors[1].blocked)>=0);
        shot("02-blue-waiting");order("P");until(175);
        assertEquals(1,read(()->dial.getS().world.occupied[dial.getS().room.index("W")]?1:0));
        shot("02-through");order("X");win();shot("02-success");
        tap(180,410);assertEquals(0,time());assertEquals(1,count());
        order("P");until(83);
        assertEquals(1,read(()->dial.getS().world.occupied[dial.getS().room.index("W")]?1:0));
        tap(211,547);tap(45,548);until(900);
        assertEquals(1,read(()->dial.getS().world.timeout?1:0));
        assertTrue(read(()->dial.getS().world.actors[1].blocked)>=0);
        shot("02-no-power");tap(180,345);assertEquals(2,page());
        event(ACTION_DOWN,ruler(500),443);
        event(ACTION_MOVE,5,310);event(ACTION_UP,5,310);sleep(200);
        assertEquals(0,shown());
        scrub(800,105);shot("02-repair");
        tap(160,605);assertEquals(5,page());tap(180,357);
        assertEquals(1,read(()->dial.getS().assisted?1:0));
        assertEquals(1,count());assertTrue(time()>=105&&time()<135);
        order("P");until(188);order("X");win();
        assertTrue(read(()->dial.getS().fastest[1][2])>0);
        assertTrue(read(()->dial.getS().fastest[0][2])>0);
    }
    private void voices(){
        select(12);
        int n=0;
        for(String target:new String[]{"A","B","C"}){order(target);until(18);keep(++n);}
    }
    private void align(){
        order("P");until(150);order("D");
    }
    private void late()throws Exception{
        voices();align();until(488);shot("12-hold");until(550);
        shot("12-lit");order("X");win();shot("12-return");
        tap(180,345);assertEquals(2,page());scrub(552,525);shot("12-review");
        back();assertEquals(0,page());
        int t=time();inst.runOnMainSync(()->host.finish());sleep(550);
        launch();assertEquals(1,page());assertEquals(12,floor());assertEquals(t,time());
        assertEquals(3,count());assertEquals(1,read(()->dial.getS().solved(12)?1:0));
        shot("12-restored");
        log("activity recreation restored floor 12, three echoes, completion");
    }
    private void campaign()throws Exception{
        for(int f=1;f<=12;f++){
            select(f);
            String path=String.format(Locale.ROOT,"%02d.tape",f);
            try(BufferedReader r=new BufferedReader(new InputStreamReader(inst.getContext().getAssets().open(path)))){
                for(String line;(line=r.readLine())!=null;){
                    String[] cols=line.split(" ");
                    int slot=Integer.parseInt(cols[0]),tick=Integer.parseInt(cols[1]);
                    if(slot==0&&tick>0&&time()==0)tap(45,548);
                    until(tick);
                    if(cols[2].equals("cut"))keep(slot);else order(cols[2]);
                }
            }
            win();shot("won-"+f);
        }
    }
    private void mark(String kind){Log.i(TAG,kind+" "+System.nanoTime());}
    private void pace()throws Exception{
        int duration=Integer.parseInt(config("duration","721"));
        voices();
        order("P");
        long end=System.nanoTime()+1_000_000_000L*duration;
        mark("START");
        int loops=0;
        boolean holding=false;
        while(System.nanoTime()<end){
            int t=time();
            if(!holding&&t>=150){order("D");holding=true;}
            if(t>=630){
                assertEquals(1,read(()->dial.getS().world.power[dial.getS().room.at[dial.getS().room.exit]]?1:0));
                tap(211,548);assertEquals(3,count());order("P");
                loops++;holding=false;
            }
            sleep(167);
        }
        mark("END");
        log("four-keeper loops "+loops);
    }
    private void seek(boolean drag)throws Exception{
        voices();align();until(900);
        tap(180,345);assertEquals(2,page());sleep(900);
        mark("START");
        for(int i=0;i<100;i++){
            int offset=1+(417*i+133)%563;
            float x=53+offset*.5f;
            int target=Math.round(offset*900f/564);
            if(drag){
                log("gesture "+i+" "+System.nanoTime());
                event(ACTION_DOWN,ruler(300),449);
                for(int m=0;m<15;m++)event(ACTION_MOVE,ruler((i*67+m*389)%900),435);
                sleep(40);
                log("landing "+i+" "+System.nanoTime());
                event(ACTION_MOVE,x,435);
                sleep(40);
            }else event(ACTION_DOWN,x,435);
            long start=System.nanoTime();
            event(ACTION_UP,x,435);
            log("ruler x="+(x*sx)+" y="+(435*sy)+" target="+target);
            sleep(drag?135:265);
            int actual=shown();
            log("release "+i+" "+start+" "+target+" "+actual);
            assertEquals("release "+i,target,actual);
        }
        sleep(650);
        mark("END");
    }
    private void memory(){
        select(12);
        mark("START");sleep(3000);mark("BEFORE");sleep(3000);
        for(int i=0;i<100;i++){
            order("A");keep(1);
            order("P");until(4);
            tap(300,547);assertEquals(2,page());
            tap(53,426);tap(180,606);tap(180,359);
            assertEquals(1,read(()->dial.getS().assisted?1:0));
            tap(211,548);assertEquals(0,time());assertEquals(1,count());
            tap(310,29);tap(96,301);
            assertEquals(0,page());assertEquals(0,count());assertEquals(0,time());
        }
        sleep(3000);
        Log.i(TAG,"AFTER "+System.nanoTime()+" 100");
        sleep(3000);mark("END");
    }
    private void still()throws Exception{
        voices();align();until(551);
        tap(300,547);assertEquals(2,page());
        for(int t:new int[]{150,375,525,540}){
            scrub(551,t);shot("12-tick-"+t);
        }
    }
    private void waitFocus(boolean expected){
        long until=SystemClock.uptimeMillis()+30000;
        while(read(()->host.hasWindowFocus()?1:0)!=(expected?1:0)){
            if(SystemClock.uptimeMillis()>until)fail("focus did not reach "+expected+" in 30 seconds");
            sleep(100);
        }
    }
    private void systemKey(int code){
        UiAutomation automation=inst.getUiAutomation();
        long now=SystemClock.uptimeMillis();
        for(int action:new int[]{KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP}){
            KeyEvent key=new KeyEvent(now,SystemClock.uptimeMillis(),action,code,0);
            key.setSource(InputDevice.SOURCE_KEYBOARD);
            assertTrue(automation.injectInputEvent(key,true));
        }
    }
    private void screen(){
        select(2);
        order("W");until(44);
        host.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        waitFocus(false);sleep(400);
        int t=time();assertEquals(1,page());sleep(1500);assertEquals(t,time());
        Intent i=inst.getTargetContext().getPackageManager().getLaunchIntentForPackage(inst.getTargetContext().getPackageName());
        host.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP));
        waitFocus(true);sleep(300);assertEquals(t,time());
        log("Home and return paused at "+t);
        tap(180,180);until(t+15);
        android.os.PowerManager power=(android.os.PowerManager)host.getSystemService(android.content.Context.POWER_SERVICE);
        try{
            systemKey(KeyEvent.KEYCODE_SLEEP);
            sleep(1300);assertFalse(power.isInteractive());
            t=time();assertEquals(1,page());sleep(1700);assertEquals(t,time());
        }finally{
            systemKey(KeyEvent.KEYCODE_WAKEUP);
        }
        waitFocus(true);sleep(400);assertTrue(power.isInteractive());assertEquals(t,time());
        log("display off and on paused at "+t);
        tap(180,180);sleep(350);assertTrue(time()>t&&time()<t+35);
    }
    private void interrupt()throws Exception{
        voices();align();until(230);back();
        assertEquals(1,page());assertEquals(3,count());
        try(PrintWriter out=new PrintWriter(new File(cache,"saved-tick"))){out.println(time());}
        sleep(600);
    }
    private void restored()throws Exception{
        assertEquals(1,page());assertEquals(3,count());assertEquals(12,floor());
        int saved=Integer.parseInt(config("saved-tick","-1"));
        assertEquals(saved,time());sleep(1000);assertEquals(saved,time());
        tap(180,180);sleep(300);
        assertTrue(time()>saved&&time()<saved+30);
        until(580);order("X");win();shot("12-process-restored");
    }
    public void testLighthouse()throws Exception{
        inst=getInstrumentation();
        assertEquals("com.ksu.phonegames.keeper41.tour",inst.getTargetContext().getPackageName());
        cache=inst.getTargetContext().getCacheDir();
        String mode=config("measure",config("workload","tour"));
        try(PrintWriter out=new PrintWriter(new File(cache,"touch-"+mode+".txt"))){
            trace=out;
            launch();
            switch(mode){
                case "tour":discovery();late();break;
                case "campaign":campaign();break;
                case "pace":pace();break;
                case "seek":seek(false);break;
                case "drag":seek(true);break;
                case "memory":memory();break;
                case "still":still();break;
                case "screen":screen();break;
                case "interrupt":interrupt();break;
                case "restore":restored();break;
                default:fail("unknown workload");
            }
            log("pass "+mode);
        }finally{
            if(host!=null)inst.runOnMainSync(()->host.finish());
        }
    }
}
