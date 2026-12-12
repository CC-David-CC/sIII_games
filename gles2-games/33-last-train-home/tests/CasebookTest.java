package com.ksu.phonegames.last_train_home;
import java.io.*;
public class CasebookTest{
    private static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        for(String bad:new String[]{"0,0,", "0,3,nan,0,-1,0,0,0", "99,1,0,0,0,0,0,0",
                "2,4,1,0,1,7,1,0","3,7,1,0,-1,100,0,0","4,0,1,0,1,200,0,0"}){
            check(new Casebook.Progress(bad).save().equals(new Casebook.Progress("").save()));
        }
        String[][] chains={{"23","25","01","67"},{"34","25","01","78"},{"34","25","17","67"}};
        int[][] answers={{1,2,2,1},{0,1,2,0},{0,2,1,1}};
        for(int i=0;i<3;i++){
            Casebook c=new Casebook(new FileInputStream("app/src/main/assets/case"+i+".txt"));
            check(c.header.length==4 && c.ending.length==7);
            for(String[] f:c.files)check(f.length>=5);
            for(String[] r:c.round)check(r.length==4);
            int attempts=0;
            for(int step=0;step<4;step++){
                int matches=0;
                for(int a=0;a<6+step;a++)for(int b=a+1;b<6+step;b++)for(int who=0;who<=(step==3?1:2);who++){
                    Casebook.Progress p=new Casebook.Progress("");
                    p.step=step;
                    check(!p.toggle(p.count()) && p.toggle(a) && p.toggle(b));
                    p=new Casebook.Progress(p.save());
                    check(p.full() && p.pinned(a) && p.pinned(b));
                    int preview=c.submit(p,-1);
                    int result=c.submit(p,who);
                    boolean pair=chains[i][step].equals(""+a+b);
                    boolean right=pair && answers[i][step]==who;
                    if(step!=3)check(preview==(pair?4:0));
                    check(result==(right?(step==3?3:1):pair?(step==3?2:5):0));
                    check(p.step==(right?step+1:step));
                    check(!p.full()==right);
                    check(p.errors==(right?0:1)+(pair && step!=3?0:1));
                    if(right)matches++;
                    attempts++;
                }
                check(matches==1);
            }
            Casebook.Progress p=new Casebook.Progress("");
            for(int ending=0;ending<2;ending++){
                p.hints=ending==0?1:0;
                for(int j=0;j<4;j++){
                    String key=chains[i][j];
                    check(!p.resolve(0));
                    p.toggle(key.charAt(1)-48);
                    p.toggle(key.charAt(0)-48);
                    c.submit(p,answers[i][j]);
                    p=new Casebook.Progress(p.save());
                    check(p.step==j+1);
                }
                check(p.resolve(ending) && !p.resolve(1-ending));
                p=new Casebook.Progress(p.save());
                check(p.choice==ending && p.medal==(ending==1));
                p.restart();
                check(p.history==(ending==0?1:3) && p.step==0 && p.choice==-1);
            }
            System.out.println("Case "+(i+1)+" passed "+attempts+" evidence and suspect combinations and both endings.");
        }
    }
}
