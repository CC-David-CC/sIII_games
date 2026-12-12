package com.ksu.phonegames.pocket_nonogram;
public class PatternTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[]args){
        for(int l=0;l<Pattern.NAMES.length;l++){
            Pattern p=new Pattern(l);
            // Stop when every square, including empties, is forced by clues.
            int steps=0;
            while(steps<p.n*p.n){
                int[] h=p.deduction();
                check(h!=null && p.cells[h[1]]==0);
                p.cells[h[1]]=(byte)h[2];steps++;
            }
            p.update();
            check(p.solved());
            for(byte s:p.state)check(s==1);
            for(int i=0;i<p.cells.length;i++)if(p.cells[i]==2)p.cells[i]=0;
            check(p.solved());
            System.out.println(Pattern.NAMES[l]+" "+steps+" cells deduced");
        }
        Pattern p=new Pattern(0);
        byte[] before=p.cells.clone();
        for(int i=5;i<10;i++)p.cells[i]=1;
        p.commit(before);
        check(p.strokes==1 && p.state[1]==1);
        check(p.back() && !p.back() && p.state[1]==0);
        p.cells[0]=1;p.cells[1]=1;p.update();
        check(p.state[0]==-1 && p.help()[1]==0 && p.assisted);
    }
}
