package com.ksu.arcade.playcheck;

import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityNodeInfo;

/** Only isolated game variants. No permissions, screenshots or access to app files. */
public final class Probe extends Instrumentation {
    private String target, mode, sequence;
    private UiAutomation ui;
    private boolean sleepOnInput;
    private final StringBuilder trace = new StringBuilder();
    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        target=args.getString("game","");
        mode=args.getString("mode","");
        sleepOnInput="true".equals(args.getString("sleepOnInput"));
        sequence=args.getString("sequence","");
        start();
    }
    private static void require(boolean ok,String message) {
        if (!ok) throw new IllegalStateException(message);
    }
    private long now() {return SystemClock.uptimeMillis();}
    private void waitMs(int ms){SystemClock.sleep(ms);}
    private String description(AccessibilityNodeInfo n) {
        if (n.getContentDescription()!=null) return n.getContentDescription().toString();
        for (int i=0;i<n.getChildCount();i++){
            AccessibilityNodeInfo child=n.getChild(i);
            if(child==null)continue;
            String value=description(child);
            child.recycle();
            if(!value.isEmpty())return value;
        }
        return "";
    }
    private String read(long timeout,String expected) {
        long until=now()+timeout;
        String seen="";
        do {
            AccessibilityNodeInfo root=ui.getRootInActiveWindow();
            if(root!=null){
                boolean active=target.contentEquals(String.valueOf(root.getPackageName()));
                if (active)seen=description(root);
                root.recycle();
                if (active && seen.contains(expected))return seen;
            }
            waitMs(25);
        }while(now()<until);
        throw new IllegalStateException("Missing target or label "+expected+" (last game label "+seen+")");
    }
    private void focus(){read(350,"");}
    private void note(String s){trace.append(now()).append(' ').append(s).append('\n');}
    private void event(long t,int action,int... xy){
        int count=xy.length/2;
        MotionEvent.PointerProperties[] props=new MotionEvent.PointerProperties[count];
        MotionEvent.PointerCoords[] points=new MotionEvent.PointerCoords[count];
        for(int i=0;i<count;i++){
            props[i]=new MotionEvent.PointerProperties();
            props[i].id=i;
            props[i].toolType=MotionEvent.TOOL_TYPE_FINGER;
            points[i]=new MotionEvent.PointerCoords();
            points[i].x=xy[2*i];points[i].y=xy[2*i+1];
            points[i].size=points[i].pressure=1;
        }
        MotionEvent e=MotionEvent.obtain(t,now(),action,count,props,points,0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);
        try {require(ui.injectInputEvent(e,true),"Input rejected");}
        finally {e.recycle();}
    }
    private void tap(int x,int y,int duration) {
        focus();
        long t=now();
        event(t,0,x,y);waitMs(duration);event(t,1,x,y);
    }
    private void cold(long start){
        require(target.equals("com.ksu.phonegames.last_train_home.tour"),"Wrong mystery title");
        read(12000,"Last Train Home");
        long menu=now();
        note("menu_ms="+(menu-start));
        tap(360,626,55);
        long released=now();
        note("first_response="+read(3500,"INTRO"));
        note("after_release_ms="+(now()-released)+" from_menu_ms="+(now()-menu));
        tap(360,1020,55);
        note("notebook="+read(2500,"Notebook"));
    }
    private void gestures(){
        String[] opens=sequence.split("_");
        for (String op:opens){
            String[] fields=op.split("x");
            int x=Integer.parseInt(fields[0]),y=Integer.parseInt(fields[1]);
            require(x>=0&&x<720&&y>=0&&y<1280,"Out of bounds");
            tap(x,y,60);waitMs(340);
        }
        note("started="+read(1200,""));
        focus();
        long t=now();
        event(t,0,360,763);
        event(t,2,388,791);
        event(t,3,388,791);
        note("cancel="+read(500,""));
        t=now();
        event(t,0,170,780);
        event(t,261,170,780,542,910);
        event(t,2,65,708,620,922);
        event(t,262,65,708,620,922);
        event(t,2,-22,710);
        event(t,1,-22,710);
        note("multi_and_drag_off="+read(500,""));
        for(int i=0;i<3;i++)tap(480,740,21);
        note("rapid="+read(650,""));
        AudioManager audio=(AudioManager)getContext().getSystemService("audio");
        AudioManager.OnAudioFocusChangeListener callback=change->{};
        int granted=audio.requestAudioFocus(callback,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN_TRANSIENT);
        require(granted==AudioManager.AUDIOFOCUS_REQUEST_GRANTED,"Focus request refused");
        try {waitMs(630);} finally {audio.abandonAudioFocus(callback);}
        waitMs(550);
        note("after_audio_interruption="+read(900,""));
    }
    // Time only steering/playing. Menus, countdowns and retries earn no endless credit.
    private void dodge(long minimum){
        read(4500,"Route 1");
        long active=0, lastLog=-30000;
        int attempts=0;
        for(int route=1;route<=4;route++){
            read(2000,"Route "+route);
            tap(364,990,70);
            for(;;){
                String next=read(2000,"");
                long deadline=now()+5000;
                while(!next.equals("Hold")&&!next.equals("Switch")){
                    require(now()<deadline,"No route in progress "+next);
                    waitMs(80);next=read(1100,"");
                }
                long last=now();
                int presses=0;
                attempts++;
                require(attempts<300,"Repeated impacts");
                while(true) {
                    next=read(1000,"");
                    if(next.equals("Impact")||next.equals("Delivered"))break;
                    require(next.equals("Hold")||next.equals("Switch"),"Unexpected route state "+next);
                    if(route==4){
                        active+=now()-last;
                        if(active-lastLog>=30000){
                            lastLog=active;note("endless_ms="+active+" switches="+presses);
                        }
                        if(active>=minimum){
                            tap(640,74,65);
                            read(1200,"Paused");
                            note("active_ms="+active+" attempts="+attempts);
                            return;
                        }
                    }
                    last=now();
                    if(next.equals("Switch")){
                        waitMs(100);tap(341,1135,58);presses++;
                    }
                    waitMs(75);
                }
                note("route="+route+" presses="+presses+" result="+next+" endless_ms="+active);
                waitMs(450);tap(355,575,70);waitMs(285);
                if(next.equals("Delivered"))break;
            }
        }
        throw new IllegalStateException("Endless ended early");
    }
    private void jam(long minimum){
        final String name=target.split("[.]")[3];
        String label;
        switch(name){
            case "tap_to_dodge": dodge(minimum);return;
            case "tile_town":
                tap(360,1044,60);waitMs(400);tap(360,622,60);label="Free build";break;
            case "tinker_treehouse":
                tap(360,980,60);label="Build 11|";break;
            case "firefly_choir": label="Free play";break;
            case "paint_puddle": label="Paint ";break;
            case "pocket_band":
                for(int i=0;i<8;i++){
                    tap(130+230*(i%3),724+174*(i%2),80);waitMs(200);
                }
                label="8 notes Loop";break;
            default:throw new IllegalArgumentException(name);
        }
        note("enter="+read(3000,label));
        long start=now(),lastLog=-30000;
        int k=0;
        while(now()-start<minimum) {
            switch(name){
                case "tile_town":
                    tap(128+(k%3)*232,1108,60);waitMs(260);
                    tap(120,324+(k%5)*80,60);read(1000,"Preview");waitMs(390);
                    tap(326,1210,60);read(1000,"Building");waitMs(750);
                    tap(110,1216,60);break;
                case "tinker_treehouse":
                    tap(108+(k/5%3)*168,992,70);waitMs(350);
                    tap(112+(k%4)*124,308+(k/4%5)*124,60);break;
                case "firefly_choir":
                    int j=(k+k/3+k/7)%4;
                    tap(184+352*(j%2),470+300*(j/2),65);
                    if(k%24==23){
                        waitMs(190);tap(132,1070,65);read(1400,"Watch and listen");
                        read(15000,label);
                    }
                    break;
                case "paint_puddle":
                    if(k%4==3)tap(532,1178,60);
                    else if(k%4==0)tap(70+((k/4)%5)*140,891,60);
                    else tap(60+(k*73)%595,240+(k*61)%502,100);
                    break;
                case "pocket_band":
                    if(k%8==0)tap(130+(k/8%3)*230,222,60);
                    tap(130+230*(k%3),724+174*((k+k/3)%2),60);break;
            }
            k++;
            waitMs(name.equals("pocket_band")||name.equals("firefly_choir")?380:870);
            if(now()-start-lastLog>=30000){
                lastLog=now()-start;
                note("active_ms="+lastLog+" cycles="+k+" label="+read(1000,label));
            }
        }
        note("end="+read(1800,label)+" active_ms="+(now()-start)+" cycles="+k);
    }
    @Override public void onStart() {
        Bundle result=new Bundle();
        try {
            require(target.matches("com[.]ksu[.]phonegames[.][a-z0-9_]+[.]tour"),"Target must be an arcade tour");
            Intent intent=getContext().getPackageManager().getLaunchIntentForPackage(target);
            require(intent!=null&&target.equals(intent.getComponent().getPackageName()),"No target activity");
            ui=getUiAutomation();
            long start=now();
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            getContext().startActivity(intent);
            if(mode.equals("cold"))cold(start);
            else if(mode.equals("endurance")){
                note("launch="+read(12000,""));waitMs(1450);
                jam(900000L);
            } else if(mode.equals("gesture")){
                note("launch="+read(12000,""));waitMs(1450);gestures();
            } else throw new IllegalArgumentException("Unknown check");
            focus();
            if (sleepOnInput && mode.equals("gesture")) {
                // Do this immediately. Transferring a screenshot first can
                // outlast an entire round on an early Galaxy handset.
                note("sleep_at="+read(250,""));
                long startKey=now();
                for(int action:new int[]{KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP}) {
                    KeyEvent key=new KeyEvent(startKey,now(),action,KeyEvent.KEYCODE_SLEEP,0);
                    require(ui.injectInputEvent(key,true),"Sleep event rejected");
                }
            }
            result.putString("stream",trace+"PASS "+mode+" "+target+"\n");
            finish(-1,result);
        } catch(Exception e) {
            result.putString("stream",trace+"FAILED "+android.util.Log.getStackTraceString(e));
            finish(0,result);
        }
    }
}
