package com.ksu.phonegames.tile_town;
import java.util.*;
public class TownTest{
    static final String[] PLANS={
        "R45 H35 H55 H46 . P36 .",
        "R34 R44 H33 H43 . R54 R64 R74 P32 . H73 .",
        "R46 R45 H36 H35 . H56 H55 . P37 .",
        "R35 R25 R24 H15 . R23 R26 R27 H13 . H17 P07 .",
        "R45 R46 H35 H55 . H36 H56 . P25 P65 ."
    };
    static void check(boolean b){if(!b)throw new AssertionError();}
    static boolean play(int i,String plan){
        Town y=new Town(i,false);
        for(String s:plan.split(" ")){
            if(s.equals(".")){
                if(!y.endDay())return false;
            }else{
                int k=s.charAt(1)-48+(s.charAt(2)-48)*9;
                int tool=" RHP".indexOf(s.charAt(0));
                if(!y.build(k,tool))return false;
            }
        }
        if(y.state==Town.WON){
            System.out.println("Town "+(i+1)+" day "+y.days+" balance "+y.coins);
            check(y.days==Town.PAR[i] && !y.undo() && !y.endDay());
            return true;
        }
        return false;
    }
    static String snapshot(Town t){
        return Arrays.toString(t.grid)+Arrays.toString(t.linked)+":"+t.homes+":"+t.parks+
            ":"+t.extra+":"+t.days+":"+t.coins+":"+t.used;
    }
    // Independent flood fill by repeated sweeps over the four board edges.
    static void verify(Town t){
        boolean[] ok=new boolean[90];
        ok[t.hall]=true;
        boolean changed=true;
        while(changed){
            changed=false;
            for(int k=0;k<90;k++)if(!ok[k] && t.grid[k]==1){
                if(k%9>0 && ok[k-1] || k%9<8 && ok[k+1] ||
                    k>=9 && ok[k-9] || k<81 && ok[k+9]){
                    ok[k]=true;changed=true;
                }
            }
        }
        int count=0;
        Set<Integer> yards=new HashSet<>(),homes=new HashSet<>();
        for(int k=0;k<90;k++)if(t.grid[k]==2){
            for(int n:Town.NB[k])if(t.grid[n]==1 && ok[n]){
                ok[k]=true;count++;
                for(int a:Town.NB[k])if(t.grid[a]==3){yards.add(a);homes.add(k);ok[a]=true;}
                break;
            }
        }
        check(t.income()==6*count && Arrays.equals(t.linked,ok));
        if(t.site==4)check(t.parks==Math.min(2,Math.min(yards.size(),homes.size())));
    }
    static void random(int i){
        Random r=new Random(2024+i);
        for(int j=0;j<200;j++){
            Town y=new Town(i,false);
            for(int x=0;x<60 && y.state==0;x++){
                String before=snapshot(y);
                int k=r.nextInt(90),tool=1+r.nextInt(3);
                boolean[] plan=new boolean[90];
                int forecast=y.preview(k,tool,plan);
                check(snapshot(y).equals(before));
                boolean day=r.nextInt(6)==0;
                boolean ok=day?y.endDay():y.build(k,tool);
                if(ok && !day){
                    check((y.linked[k]?y.homes:-1)==forecast);
                    check(java.util.Arrays.equals(plan,y.linked));
                }
                if(ok && y.state==0){
                    check(y.undo() && snapshot(y).equals(before));
                    if(day)y.endDay();else y.build(k,tool);
                }else if(!ok)check(snapshot(y).equals(before));
                verify(y);
                check(y.coins>=0 && y.used<=4);
            }
        }
    }
    public static void main(String[] args){
        for(int i=0;i<5;i++){
            check(play(i,PLANS[i]));
            if(i!=0)check(!play(i,PLANS[0]));
            Town t=new Town(i,false);
            for(int j=0;j<t.cap;j++)check(t.endDay());
            check(t.state==Town.LOST && !t.endDay());
            Town p=new Town(i,true);
            for(int k=0;k<90;k++){
                boolean clear=p.grid[k]==0;
                check(p.build(k,1)==clear && !p.build(k,2));
            }
            verify(p);
            check(!p.endDay());
            Random rand=new Random(34+i);
            for(int trial=0;trial<100;trial++){
                p=new Town(i,true);
                for(int k=0;k<90;k++)p.build(k,1+rand.nextInt(3));
                verify(p);
                int tool=1+trial%3;
                String value=p.draft(tool);
                Town.Draft saved=Town.openDraft(i,value);
                check(saved!=null && saved.tool==tool && saved.town.practice);
                check(value.equals(saved.town.draft(tool)));
                check(Town.openDraft((i+1)%5,value)==null);
                check(Town.openDraft(i,value.substring(0,value.length()-1))==null);
                check(Town.openDraft(i,"2"+value.substring(1))==null);
                do {
                    check(snapshot(p).equals(snapshot(saved.town)));
                    boolean changed=p.undo();
                    check(saved.town.undo()==changed);
                    if(!changed)break;
                }while(true);
            }
            random(i);
        }
        Town t=new Town(0,false);
        check(t.build(49,1) && t.build(67,2) && t.endDay() && t.coins==20);
        check(t.build(58,1) && t.endDay() && t.coins==22);
        check(t.build(59,1) && t.build(68,1) && t.endDay() && t.coins==20);
        check(t.undo() && t.coins==14);
        check(t.undo() && t.coins==18);
        check(!t.build(40,1));
        System.out.println("Deadlines, previews, tax, terrain, practice and refunds passed.");
    }
}
