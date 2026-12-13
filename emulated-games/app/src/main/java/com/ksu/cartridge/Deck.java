// SPDX-License-Identifier: GPL-2.0-only
package com.ksu.cartridge;

import android.graphics.*;
import android.view.*;
import android.widget.Toast;
import java.nio.ByteBuffer;

final class Deck extends View {
    private static final int B=1, SELECT=4, START=8, UP=16, DOWN=32, LEFT=64, RIGHT=128, A=256;
    private static final int X=512,Y=2,L=1024,R=2048;
    private static final int MENU=4096, SOUND=4097, FAST=4098, RESUME=4099, BOOKMARK=4100,
        LOAD=4101, RESTART=4102, QUIT=4103, CANCEL=4104, CONFIRM=4105, NOTICE=4106, RUN=4107;
    static final boolean GBA=BuildConfig.SYSTEM.equals("GBA"), SNES=BuildConfig.SYSTEM.equals("SNES");
    private static final boolean AIM=BuildConfig.PROFILE.equals("point");
    private static final boolean SPRINT=BuildConfig.PROFILE.equals("sprint");
    private int aimId=-1;
    private float aimX,aimY;
    private int imageW,imageH;
    private static final int WHITE=0xfff7f6f1, INK=0xff141523, FAINT=0xffb3bbce;
    private static final boolean GOLD=BuildConfig.FLAVOR.equals("yellow");
    private final int bright=BuildConfig.ACCENT;
    private static final boolean MARIO=BuildConfig.PROFILE.equals("run");
    private static final boolean DIAGONAL=!BuildConfig.PROFILE.equals("cardinal");
    private static final boolean CHORD=BuildConfig.FLAVOR.equals("awakening");
    private boolean run;
    private final String heading=BuildConfig.TITLE.toUpperCase(java.util.Locale.ROOT);
    private final int shade=Color.rgb(Color.red(bright)/2,Color.green(bright)/2,Color.blue(bright)/2);
    private final int shell=GOLD ? 0xff3e3540 : 0xff383359;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pixels=new Paint();
    private final Typeface bold=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    private final Typeface display=Typeface.create("sans-serif-black",Typeface.NORMAL);
    private Bitmap frame;
    private final ByteBuffer latest=ByteBuffer.allocateDirect(Console.CAPACITY);
    private final Rect screen=GBA?new Rect(24,82,696,530):
        SNES?new Rect(36,61,684,547):new Rect(40,64,680,640);
    private final Path path=new Path();
    private final LinearGradient surface=new LinearGradient(0,660,320,1310,
            GOLD ? 0xff574550 : 0xff4c487c, GOLD ? 0xff292633 : 0xff23253e,Shader.TileMode.CLAMP);
    private final Play host;
    final Session session;
    private boolean changed, ready, menu, active;
    private float scale=1, ox, oy;
    private int held, keyboard, command, commandPointer=-1, confirm;
    private String fault;

    Deck(Play host) {
        super(host);
        this.host=host;
        setFocusable(true);
        setClickable(true);
        p.setTextAlign(Paint.Align.CENTER);
        pixels.setFilterBitmap(false);
        session=new Session(this);
    }

    void enter() {
        active=true;
        if (!menu) resumePlay();
    }

    void leave() {
        active=false;
        clear();
        session.suspend(true);
        setKeepScreenOn(false);
    }

    void resumePlay() {
        confirm=0;
        clear();
        menu=false;
        if (active && fault==null) {
            host.fullscreen();
            host.music(!session.muted && !session.fast);
            setKeepScreenOn(true);
            session.play();
        }
        invalidate();
    }

    void pause() {
        if (menu) return;
        clear();
        session.suspend(false);
        host.music(false);
        setKeepScreenOn(false);
        session.fast=false;
        menu=true;
        invalidate();
    }

    void back() {
        if (fault!=null) host.finish();
        else if (confirm!=0) { confirm=0; invalidate(); }
        else if (menu) resumePlay();
        else pause();
    }

    void error(String msg) { post(() -> { fault=msg; pause(); invalidate(); }); }
    void notice(String msg) {
        post(() -> Toast.makeText(host,msg,Toast.LENGTH_SHORT).show());
    }

    void publish(ByteBuffer source,int w,int h) {
        synchronized (latest) {
            latest.clear();
            imageW=w; imageH=h;
            source.clear();
            source.limit(w*h*2);
            latest.put(source);
            source.clear();
            changed=true;
        }
        postInvalidateOnAnimation();
    }

    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh) {
        scale=Math.min(w/720f,h/1280f);
        ox=(w-scale*720f)/2;
        oy=(h-scale*1280f)/2;
    }

    private void rect(Canvas c,float l,float t,float r,float b,float rad,int color) {
        p.setColor(color);
        c.drawRoundRect(l,t,r,b,rad,rad,p);
    }

    private void disc(Canvas c,float x,float y,float rad,int color) {
        p.setColor(color);
        c.drawCircle(x,y,rad,p);
    }

    private void text(Canvas c,String s,float x,float y,float size,int color,boolean heavy) {
        p.setTypeface(heavy ? display : bold);
        p.setTextSize(size);
        p.setColor(color);
        c.drawText(s,x,y-(p.ascent()+p.descent())/2,p);
    }

    private void button(Canvas c,int id,String s,float x,float y,float w,boolean light) {
        boolean down=id>=MENU?command==id:(held&id)!=0;
        float top=y-34+(down?5:0);
        rect(c,x-w/2,y-33,x+w/2,y+40,21,INK);
        rect(c,x-w/2,top,x+w/2,top+68,20,light?bright:0xff49495e);
        text(c,s,x,top+33,25,light?INK:WHITE,true);
    }

    private void pad(Canvas c) {
        c.save();
        c.translate(178,943);
        disc(c,0,0,157,0x44000000);
        disc(c,0,0,153,0x44393b54);
        for (int i=0;i<4;i++) {
            c.rotate(i==0?0:90);
            boolean down=(held & (i==0?UP:i==1?RIGHT:i==2?DOWN:LEFT))!=0;
            rect(c,-54,-150,54,14,16,INK);
            rect(c,-49,-146,49,9,14,down?shade:0xff101222);
            rect(c,-47,down?-134:-144,47,3,13,down?bright:0xff36384b);
            path.rewind();
            path.moveTo(0,-118); path.lineTo(21,-93); path.lineTo(-21,-93); path.close();
            p.setColor(down?INK:FAINT);
            c.drawPath(path,p);
        }
        rect(c,-47,-47,47,47,9,0xff36384b);
        disc(c,0,0,29,0xff222335);
        disc(c,0,3,24,0xff2e3043);
        c.restore();
    }

    private void action(Canvas c,int id,int x,int y,String label) {
        boolean down=(held&id)!=0;
        disc(c,x,y+4,85,0x55000000);
        disc(c,x,y+2,79,INK);
        disc(c,x,y+4,71,shade);
        int cy=y+(down?5:-6);
        disc(c,x,cy,69,down?0xfffbf9fa:bright);
        disc(c,x,cy-1,62,down?0x08000000:0x10ffffff);
        text(c,label,x,cy-2,59,INK,true);
    }

    private void face(Canvas c,int id,int x,int y,String label) {
        boolean down=(held&id)!=0;
        disc(c,x,y+3,62,INK);
        disc(c,x,y+3,57,shade);
        disc(c,x,y+(down?3:-4),54,down?WHITE:(id==Y||id==X)?0xffc9c7fa:bright);
        text(c,label,x,y+(down?3:-4),44,INK,true);
    }

    private void small(Canvas c,int id,int x,String s) {
        boolean down=(held&id)!=0;
        rect(c,x-83,1126,x+83,1184,29,INK);
        rect(c,x-78,down?1138:1128,x+78,down?1180:1171,24,down?bright:0xff636678);
        text(c,s,x,1213,26,WHITE,true);
    }

    private void controls(Canvas c) {
        button(c,MENU,"Pause",131,730,197,false);
        button(c,SOUND,session.fast?"Quiet  2×":session.muted?"Sound off":"Sound on",360,730,197,!session.fast&&!session.muted);
        button(c,FAST,session.fast?"Speed  2×":"Speed  1×",589,730,197,session.fast);
        pad(c);
        if(GBA || SNES) {
            button(c,L,"L",128,609,198,(held&L)!=0);
            button(c,R,"R",592,609,198,(held&R)!=0);
            if(SPRINT) button(c,RUN,run?"Run on":"Run off",360,609,198,run);
            else text(c,BuildConfig.SYSTEM,360,610,26,FAINT,true);
        }
        if(AIM) {
            text(c,"Tap picture",432,829,24,bright,true);
            if(aimId>=0){
                disc(c,aimX,aimY,14,INK);
                disc(c,aimX,aimY,10,bright);
            }
        }
        if(MARIO) button(c,RUN,run?"Run on":"Run off",438,837,157,run);
        if(CHORD) button(c,A+B+SELECT+START,"Save keys",438,837,157,(held&269)==269);
        if(SNES){
            face(c,X,522,836,"X");
            face(c,Y,405,944,"Y");
            face(c,A,639,944,"A");
            face(c,B,522,1052,"B");
        } else {
            action(c,B,448,989,"B");
            action(c,A,612,889,"A");
        }
        small(c,SELECT,249,"SELECT");
        small(c,START,471,"START");
        for (int i=0;i<5;i++) {
            rect(c,36+17*i,1148,44+17*i,1212,4,0x77000000);
            rect(c,608+17*i,1148,616+17*i,1212,4,0x77000000);
        }
    }

    private void paused(Canvas c) {
        if (fault!=null) {
            text(c,fault,360,822,28,WHITE,false);
            button(c,QUIT,"Close",360,1050,580,true);
        } else if (confirm!=0) {
            text(c,confirm==LOAD?"Load bookmark?":confirm==BOOKMARK?"Replace bookmark?":"Return to title?",360,802,38,WHITE,true);
            text(c,confirm==RESTART?(session.battery?"Keep in-game saves and the bookmark.":"Restart while keeping the bookmark."):
                    confirm==LOAD?(session.battery?"This also restores the older in-game save.":"Return to the bookmarked moment."):"Replace the previous saved moment.",360,887,27,WHITE,false);
            text(c,confirm==RESTART?"Unsaved progress will be lost.":confirm==LOAD?"Your current progress will be replaced.":"Your game will stay here.",360,937,26,FAINT,false);
            button(c,CANCEL,"Cancel",190,1080,286,true);
            button(c,CONFIRM,confirm==RESTART?"Restart":confirm==LOAD?"Load":"Replace",530,1080,286,false);
        } else {
            text(c,"Paused",360,722,34,WHITE,true);
            button(c,RESUME,"Resume",360,819,620,true);
            button(c,BOOKMARK,session.hasBookmark?"Update bookmark":"Save bookmark",192,921,295,false);
            if (session.hasBookmark) button(c,LOAD,"Load bookmark",528,921,295,false);
            else text(c,"No bookmark",528,921,25,FAINT,false);
            button(c,RESTART,"Restart game",192,1023,295,false);
            button(c,QUIT,"Save & close",528,1023,295,false);
            text(c,"Progress saves automatically on pause.",360,1120,26,WHITE,false);
            text(c,session.battery?"Also use the game’s own save when available.":"No battery save. Use a bookmark for backup.",360,1161,24,FAINT,false);
            button(c,NOTICE,"Astra test only   ·   Source & terms",360,1230,570,false);
        }
    }

    @Override protected void onDraw(Canvas c) {
        c.drawColor(INK);
        c.save();
        c.translate(ox,oy); c.scale(scale,scale);
        p.setShader(surface);
        c.drawRect(0,0,720,1280,p);
        p.setShader(null);
        rect(c,10,8,710,670,34,0xff151526);
        rect(c,14,10,706,661,31,0xff262536);
        rect(c,32,56,688,648,10,0xff0b0c13);
        disc(c,52,34,8,menu?FAINT:bright);
        for(int i=0;i<4;i++) rect(c,609+19*i,26,622+19*i,42,4,i==3?bright:0xff61627a);
        p.setLetterSpacing(.12f);
        p.setTypeface(display);
        p.setTextSize(23);
        text(c,heading,360,32,Math.min(23,23*466/Math.max(1,p.measureText(heading))),bright,true);
        p.setLetterSpacing(0);
        synchronized(latest) {
            if(changed) {
                if(frame==null || frame.getWidth()!=imageW || frame.getHeight()!=imageH)
                    frame=Bitmap.createBitmap(imageW,imageH,Bitmap.Config.RGB_565);
                latest.flip();
                frame.copyPixelsFromBuffer(latest);
                if(BuildConfig.TOUR && !ready) android.util.Log.i("Pocket",BuildConfig.FLAVOR+" video="+imageW+"x"+imageH);
                changed=false; ready=true;
            }
        }
        if (ready) c.drawBitmap(frame,null,screen,pixels);
        else text(c,"Starting…",360,352,32,WHITE,false);
        if(menu) paused(c);
        else {
            controls(c);
            text(c,"ASTRA   /   DEV TEST ONLY",360,1256,18,FAINT,true);
        }
        c.restore();
    }

    private int hit(float x,float y) {
        if (x<0 || x>720 || y>1280) return 0;
        if ((SNES||GBA) && !menu && y>=557 && y<663)
            return x<=241?L:x>=479?R:SPRINT?RUN:0;
        if(y<674)return 0;
        if(menu) {
            if(fault!=null) return Math.abs(y-1050)<48?QUIT:0;
            if(confirm!=0) return Math.abs(y-1080)<48?(x<360?CANCEL:CONFIRM):0;
            if(y>1183 && x>60 && x<660) return NOTICE;
            if(Math.abs(y-819)<48) return RESUME;
            if(Math.abs(y-921)<48) return x<360?BOOKMARK:session.hasBookmark?LOAD:0;
            if(Math.abs(y-1023)<48) return x<360?RESTART:QUIT;
            return 0;
        }
        if(y<785) return x<245?MENU:x<475?SOUND:FAST;
        if(y>1105) return x>136 && x<360?SELECT:x>=360 && x<584?START:0;
        if(x<351) {
            float dx=x-178, dy=y-943;
            if(Math.max(Math.abs(dx),Math.abs(dy))<26) return 0;
            if(DIAGONAL && Math.min(Math.abs(dx),Math.abs(dy))>.61f*Math.max(Math.abs(dx),Math.abs(dy)))
                return (dx>0?RIGHT:LEFT)|(dy>0?DOWN:UP);
            return Math.abs(dx)>Math.abs(dy)?(dx>0?RIGHT:LEFT):(dy>0?DOWN:UP);
        }
        if(SNES) {
            int hit=0;
            if(inside(x,y,405,944)) hit|=Y;
            if(inside(x,y,639,944)) hit|=A;
            if(inside(x,y,522,836)) hit|=X;
            if(inside(x,y,522,1052)) hit|=B;
            return hit;
        }
        if(x>=352 && x<521 && y<883) {
            if(MARIO) return RUN;
            if(CHORD) return A+B+SELECT+START;
        }
        float a=(x-612)*(x-612)+(y-889)*(y-889);
        float b=(x-448)*(x-448)+(y-989)*(y-989);
        return Math.min(a,b)>11664?0:a<b?A:B;
    }

    private boolean inside(float x,float y,int cx,int cy) {
        return (x-cx)*(x-cx)+(y-cy)*(y-cy)<89*89;
    }

    private void execute(int id) {
        switch(id) {
            case MENU: pause(); break;
            case NOTICE: host.notice(); break;
            case RUN: run=!run; send(held); break;
            case SOUND:
                if (session.fast) session.fast=false;
                else session.muted=!session.muted;
                host.getSharedPreferences("controls",0).edit().putBoolean("muted",session.muted).apply();
                host.music(!session.muted); break;
            case FAST: session.fast=!session.fast; host.music(!session.fast&&!session.muted); break;
            case RESUME: resumePlay(); break;
            case BOOKMARK: if(session.hasBookmark) confirm=id; else session.bookmark(); break;
            case LOAD: case RESTART: confirm=id; break;
            case CANCEL: confirm=0; break;
            case CONFIRM:
                if(confirm==BOOKMARK) session.bookmark();
                else session.rewind(confirm==RESTART);
                confirm=0; break;
            case QUIT: host.finish(); break;
        }
        invalidate();
    }

    private void clear() {
        aimId=-1; session.point(0,0,false);
        run=false;
        held=keyboard=command=0; commandPointer=-1;
        session.buttons(0);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int type=e.getActionMasked(), at=e.getActionIndex();
        if(type==MotionEvent.ACTION_CANCEL) { clear(); invalidate(); return true; }
        boolean down=type==MotionEvent.ACTION_DOWN || type==MotionEvent.ACTION_POINTER_DOWN;
        boolean up=type==MotionEvent.ACTION_UP || type==MotionEvent.ACTION_POINTER_UP;
        int state=0, action=0;
        for(int i=0;i<e.getPointerCount();i++) {
            int id=e.getPointerId(i);
            float x=(e.getX(i)-ox)/scale, y=(e.getY(i)-oy)/scale;
            if (AIM && !menu) {
                if (down && i==at && aimId==-1 && screen.contains((int)x,(int)y)) aimId=id;
                if (id==aimId) {
                    aimX=Math.max(screen.left,Math.min(x,screen.right));
                    aimY=Math.max(screen.top,Math.min(y,screen.bottom));
                    int ax=Math.round((aimX-screen.left)*65534/screen.width())-32767;
                    int ay=Math.round((aimY-screen.top)*65534/screen.height())-32767;
                    if (i==at && up) aimId=-1;
                    session.point(ax==0?1:ax,ay,aimId!=-1);
                    continue;
                }
            }
            int button=hit(x,y);
            if(i==at && down && button>=MENU && commandPointer<0) {
                command=button; commandPointer=id;
            }
            if(id==commandPointer) {
                if(button!=command) command=0;
                if(i==at && up) { action=command; command=0; commandPointer=-1; }
            } else if(!(up && i==at) && button<MENU) state |= button;
        }
        if (!menu) send(state|keyboard);
        if (action!=0) execute(action);
        invalidate();
        return true;
    }

    private void send(int buttons) {
        if((buttons&48)==48) buttons&=~48;
        if((buttons&192)==192) buttons&=~192;
        held=buttons;
        // Run assist holds B only while moving, leaving menus and normal taps free.
        session.buttons(run && (held & (LEFT|RIGHT))!=0 ? held|(SPRINT?Y:B) : held);
    }

    boolean key(KeyEvent e) {
        if(menu) return false;
        int k;
        switch(e.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_UP: k=UP; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: k=DOWN; break;
            case KeyEvent.KEYCODE_DPAD_LEFT: k=LEFT; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: k=RIGHT; break;
            case KeyEvent.KEYCODE_BUTTON_A: case KeyEvent.KEYCODE_Z: k=A; break;
            case KeyEvent.KEYCODE_BUTTON_B: case KeyEvent.KEYCODE_X: k=B; break;
            case KeyEvent.KEYCODE_BUTTON_L1: k=L; break;
            case KeyEvent.KEYCODE_BUTTON_R1: k=R; break;
            case KeyEvent.KEYCODE_BUTTON_X: k=X; break;
            case KeyEvent.KEYCODE_BUTTON_Y: k=Y; break;
            case KeyEvent.KEYCODE_BUTTON_SELECT: case KeyEvent.KEYCODE_SPACE: k=SELECT; break;
            case KeyEvent.KEYCODE_BUTTON_START: case KeyEvent.KEYCODE_ENTER: k=START; break;
            default: return false;
        }
        int touch=held&~keyboard;
        if(e.getAction()==KeyEvent.ACTION_DOWN) keyboard|=k; else keyboard&=~k;
        send(touch|keyboard); invalidate();
        return true;
    }
}
