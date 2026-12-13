package com.ksu.phonegames.golf_solitaire;

import android.app.Instrumentation;
import android.content.Intent;
import android.os.SystemClock;
import android.test.InstrumentationTestCase;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.util.Log;

/** S III end-to-end run. Reads the same prompts as a screen reader and
 * sends ordinary presses at the visible controls. */
public class FairwayTour extends InstrumentationTestCase {
    private void tap(int px,int py) {
        press(px,py,70);
    }

    private void press(int px,int py,long duration) {
        long t = SystemClock.uptimeMillis();
        for (int action : new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}) {
            MotionEvent e = MotionEvent.obtain(t,SystemClock.uptimeMillis(),action,px,py,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getInstrumentation().sendPointerSync(e);
            e.recycle();
            SystemClock.sleep(action==0 ? duration : 45);
        }
    }

    private String prompt(AccessibilityNodeInfo node) {
        if (node == null) return "";
        CharSequence description = node.getContentDescription();
        if (description != null) return description.toString();
        for (int i = 0; i < node.getChildCount(); i++) {
            String label = prompt(node.getChild(i));
            if (!label.isEmpty()) return label;
        }
        return "";
    }

    private void capture(String name) throws java.io.IOException {
        Instrumentation inst = getInstrumentation();
        android.graphics.Bitmap screen = inst.getUiAutomation().takeScreenshot();
        java.io.File target = new java.io.File(inst.getTargetContext().getCacheDir(), name + ".png");
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(target)) {
            assertTrue(screen.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out));
        } finally {
            screen.recycle();
        }
    }

    private String label() {
        for (int i=0;i<12;i++) {
            String label=prompt(getInstrumentation().getUiAutomation().getRootInActiveWindow());
            if (!label.isEmpty()) return label;
            SystemClock.sleep(50);
        }
        return "";
    }

    private void launch() {
        Instrumentation inst=getInstrumentation();
        Intent intent=inst.getTargetContext().getPackageManager()
            .getLaunchIntentForPackage(inst.getTargetContext().getPackageName());
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
        inst.startActivitySync(intent);
        SystemClock.sleep(1200);
    }

    private void waitFor(String prefix){
        long limit=SystemClock.uptimeMillis()+2500;
        String current;
        do{
            current=label();
            if(current.startsWith(prefix))return;
            SystemClock.sleep(65);
        }while(SystemClock.uptimeMillis()<limit);
        throw new AssertionError(prefix+" missing from "+current);
    }
    private void play(int[] heights,String path){
        for(char c:path.toCharArray()){
            if(c=='d')tap(94,883);
            else{
                int col=c-'0';
                tap(60+100*col,314+84*(--heights[col]));
            }
            SystemClock.sleep(93);
        }
    }
    public void testCourse()throws Exception{
        int[][] heights={{4,4,4,4,4,4,4},{1,1,2,5,5,5,5},{2,2,2,4,4,4,4},
            {5,5,5,5,5,5,5},{5,5,5,5,5,5,5},{5,5,5,5,5,5,5}};
        String[] paths={
            "10000111d2222d333354444555d6666",
            "051522d333336d6dd44444d656565",
            "200264444666d11dd3333dd5555",
            "32553d6d66dd305216445d13134dd00101262d5d24d04",
            "30d352013362240010d4d5d1d35d25d64d5d6dd26414d16",
            "5340103042d034131dd662d2d465d05d2d35dd1d2665dd41",
        };
        launch();
        tap(79,445);
        capture("menu");
        tap(360,897);
        waitFor("13 cards|5|1");
        capture("practice");
        tap(60,264);
        waitFor("13 cards|5|1|Play the lowest");
        int[] drill={3,1,3,3,1,1,1};
        play(drill,"0d");
        waitFor("12 cards|A|0");
        tap(160,314);
        waitFor("12 cards|A|0|Ace and king");
        capture("king");
        play(drill,"222333004561");
        waitFor("Cleared|0|1");
        capture("lesson");
        tap(360,701);
        waitFor("28 cards|5|23");
        tap(625,65);
        waitFor("Paused");
        capture("paused");
        tap(360,701);
        waitFor("28 cards|5|23");
        for(int i=0;i<23;i++){tap(94,883);SystemClock.sleep(65);}
        waitFor("No moves|28|23");
        capture("stuck");
        tap(360,701);
        waitFor("28 cards|7|1");
        tap(625,65);
        waitFor("Paused");
        tap(360,841);
        waitFor("28 cards|5|23");
        for(int stage=0;stage<6;stage++){
            SystemClock.sleep(260);
            capture("deal"+stage);
            play(heights[stage],paths[stage]);
            waitFor("Cleared|0|");
            capture("won"+stage);
            if(stage<5)tap(360,700);
        }
        tap(360,979);
        waitFor("Golf Solitaire");
        capture("records");
        tap(360,1025);
        waitFor("35 cards");
        String original=label();
        capture("random");
        tap(94,883);
        tap(152,1122);
        waitFor(original);
        tap(467,1124);
        capture("hint");
        tap(625,65);
        waitFor("Paused");
        tap(360,841);
        waitFor(original);
        capture("retry");
        finishShuffle();
    }
    private boolean terminal(String text){
        return text.startsWith("No moves|")||text.startsWith("Cleared|0|");
    }
    private void finishShuffle() throws Exception{
        // A shuffle can be unwinnable. Try exposed cards in order, then draw.
        // Read only public card counts, without peeking at the hidden columns.
        int[] height={5,5,5,5,5,5,5};
        int left=35;
        for(int move=0;move<52;move++){
            String status=label();
            if(terminal(status))break;
            assertTrue(status,status.startsWith(left+" cards|"));
            boolean played=false;
            for(int col=0;col<7;col++)if(height[col]>0){
                tap(60+100*col,314+84*(height[col]-1));
                SystemClock.sleep(105);
                String next=label();
                if(terminal(next)||next.startsWith((left-1)+" cards|")){
                    height[col]--;left--;played=true;
                    break;
                }
                assertTrue(next,next.startsWith(left+" cards|"));
            }
            if(!played){
                tap(94,883);
                SystemClock.sleep(105);
            }
        }
        String result=label();
        assertTrue(result,terminal(result));
        assertTrue(result,result.split("[|]")[1].equals(Integer.toString(left)));
        capture("shuffleEnd");
    }
}
