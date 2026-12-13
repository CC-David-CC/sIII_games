package com.ksu.phonegames.sudoku;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.test.InstrumentationTestCase;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import java.io.*;

/** Recorded touches on real boards. The strings below contain only the missing entries. */
public class SudokuTour extends InstrumentationTestCase {
    private static final String[] PLAYS = {
        "...1............0.0.1.5.10.5.3...014",
        "...63...1....94.8..30.....2.5..54.....8..4.25.....637...924.1.5.28.3.0..8......2..9.............4..7",
        ".....9.7.0...628C0..1.F.8.....A...D.BC....F.E..4.8E.D...B7...CF3.....D8...3.AB4.........AC102....5.....A..8DF...D..8.......B.......58B..7.6..4.....C53...8....6...........C9.A.E..8..7...15...CD8...7A.1.F..9...3.....9DC..1...........2...7............5...6.32",
        ".1..0.2.45.31...3..35.424..351....20",
        "...3.682..1.8.5.904.68.....9.3.91.2....6.16092..844....0..959.2...05.8.5.7.1.4..2.4.195.70....78.6..",
        "..1..4.86C.7.D0.75D29F..B8E...3.4...6...9D0F..5.0............8E.91A.5B..E.C..782.8...6..7...A.D.6.57...FA4...3..BC.E...7.F.2.4..F09.1A3.DB.....5..6...F.....C9A.3AB.8.49C.F.....D42.....8..A..FE8BE47...F0...5.CC..3.D...7....2A..FA.825..B.7....2..4.90..6.FEB.",
        "15342..04.1.542.03.3.25.4.5.3.3.05.2",
        "3....56.429..428031762...47..507..5..6.828.0..5..47596...20...6...48.98.0.96.57319.8673.50.37..2.186",
        "..0BF.856..92..1D.C6A.E7....9B8071.3..D6B82FA.E...921C3......6D.9.D5BEAC.1367.0..63.5.F42..7..A.ABE....0.F85.21...8.631...A.5.9E4..1.B.9.C.DEA2..D.9.72.3A50..4...7A..C1...80...3.B.854.1.6E.9C7B.1.2.7.06..4F580.A...BE85.C....5.F.0.63A.D2.E7...2DCF.8.74130.."
    };

    private Activity activity;
    private String description;
    private void launch() {
        Instrumentation inst=getInstrumentation();
        Intent i=inst.getTargetContext().getPackageManager().getLaunchIntentForPackage(inst.getTargetContext().getPackageName());
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK|Intent.FLAG_ACTIVITY_NEW_TASK);
        activity=inst.startActivitySync(i);
        SystemClock.sleep(800);
    }
    private String read() {
        getInstrumentation().runOnMainSync(() -> {
            ViewGroup container=activity.findViewById(android.R.id.content);
            View v=container.getChildAt(0);
            description=String.valueOf(v.getContentDescription());
        });
        return description;
    }
    private void expect(String wanted){
        long end=SystemClock.uptimeMillis()+2200;
        while(SystemClock.uptimeMillis()<end){
            if(read().contains(wanted))return;
            SystemClock.sleep(35);
        }
        fail("Expected "+wanted+" on screen, saw "+read());
    }
    private void event(long t,int action,int x,int y) {
        MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),action,x,y,0);
        e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        getInstrumentation().sendPointerSync(e);
        e.recycle();
    }
    private void tap(int x,int y){
        long t=SystemClock.uptimeMillis();
        event(t,0,x,y);
        SystemClock.sleep(37);
        event(t,1,x,y);
        SystemClock.sleep(61);
    }
    private void capture(String name)throws Exception {
        SystemClock.sleep(180);
        Instrumentation inst=getInstrumentation();
        Bitmap b=inst.getUiAutomation().takeScreenshot();
        try(FileOutputStream f=new FileOutputStream(new File(inst.getTargetContext().getCacheDir(),name+".png"))){
            assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,f));
        }finally{b.recycle();}
    }
    private void solve(int size) { solve(size,0); }
    private void solve(int index,int difficulty) {
        int id=index*90+difficulty*30+1;
        int n=new int[]{6,10,16}[index],unit=672/n,keys=n==6?6:n/2;
        String moves=PLAYS[index+difficulty*3];
        assertEquals(n*n,moves.length());
        int remaining=moves.replace(".","").length();
        for(int i=0;i<n*n;i++){
            int d="0123456789ABCDEF".indexOf(moves.charAt(i));
            if(d<0)continue;
            tap(24+unit*(i%n)+unit/2,180+unit*(i/n)+unit/2);
            tap(24+(d%keys*2+1)*336/keys,n==6?1140:1093+(d/keys)*109);
            if(--remaining>0)expect(remaining+" empty.");
        }
        expect("Solved "+id+". 0 helps");
        android.util.Log.i("SudokuTour","stage="+id+" digit entries="+moves.replace(".","").length());
    }
    public void testAllSizes()throws Exception{
        launch();
        expect("Gentle. 0 solved");
        capture("menu");
        tap(504,1195);expect("How to play");capture("rules");tap(360,1180);
        tap(320,621);expect("12 empty.");
        long t=SystemClock.uptimeMillis();
        event(t,0,190,1130);event(t,MotionEvent.ACTION_CANCEL,190,1130);
        tap(80,234);tap(190,1130);expect("Printed clue");
        tap(420,234);tap(490,974);tap(80,1130);tap(190,1130);
        expect("Notes.");
        tap(490,974);tap(80,1130);expect("Repeated symbol");
        capture("conflict");
        tap(83,980);expect("12 empty.");
        tap(214,980);expect("11 empty.");
        tap(345,980);expect("12 empty.");
        solve(0);capture("win");
        tap(350,928);expect("Sudoku 2.");
        tap(88,58);tap(514,670);expect("Restart puzzle?");
        tap(351,870);expect("Paused 2");
        tap(365,1074);expect("Gentle. 1 solved");
        tap(312,822);expect("33 empty.");capture("decimal");
        solve(1);
        tap(350,1198);expect("Gentle. 2 solved");
        tap(312,1012);expect("83 empty.");capture("hex");
        tap(88,57);tap(188,670);expect("Notes.");
        tap(614,135);expect("Zoom.");capture("zoom");
        tap(572,783);tap(140,783);expect("Zoom.");
        tap(610,134);tap(489,975);tap(80,978);
        solve(2);capture("hexwin");
        tap(350,1190);expect("Gentle. 3 solved");
        tap(582,457);tap(617,1012);expect("Puzzles 241 to 270");capture("book");
        tap(620,1005);expect("Sudoku 270.");
        tap(622,981);expect("Only");capture("deduction");
        tap(622,981);tap(431,136);expect("Every entry is correct");
        tap(85,59);tap(491,670);tap(370,1005);expect("Sudoku 270.");
        tap(90,60);tap(378,1074);tap(134,458);tap(610,620);tap(98,491);
        expect("Solved 1. 0 helps");
        tap(350,1190);expect("Gentle. 3 solved");
        String[] levels={"Gentle","Steady","Tricky"};
        for(int difficulty=1;difficulty<=2;difficulty++){
            tap(141+219*difficulty,456);
            for(int size=0;size<3;size++){
                int id=size*90+difficulty*30+1;
                int completed=difficulty*3+size;
                expect(levels[difficulty]+". "+completed+" solved");
                tap(616,620+size*200);
                expect("Puzzles "+id+" to "+(id+29));
                tap(96,490);expect("Sudoku "+id+".");
                solve(size,difficulty);
                // Reopening a win must never count it twice.
                tap(530,1064);expect("Puzzles "+id+" to "+(id+29));
                tap(96,490);expect("Solved "+id+". 0 helps");
                tap(350,1190);expect(levels[difficulty]+". "+(completed+1)+" solved");
            }
        }
    }
}
