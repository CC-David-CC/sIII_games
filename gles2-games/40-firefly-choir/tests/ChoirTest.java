package com.ksu.phonegames.firefly_choir;
public class ChoirTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static String hear(Choir c){
        String result="";
        for(int j=0;j<1000 && c.listening;j++){
            int n=c.tick(.04);
            if(n>=0)result+=n;
        }
        check(!c.listening);
        return result;
    }
    public static void main(String[] args){
        Choir c=new Choir();
        check(Choir.validTune("") && Choir.validTune("012301230123"));
        check(!Choir.validTune(null) && !Choir.validTune("0x") && !Choir.validTune("0123012301234"));
        for(int i=0;i<16;i++)c.press(i%4);
        check(c.song.equals("012301230123"));
        for(int mode=1;mode<=3;mode++)for(int l=0;l<15;l++)for(int trial=0;trial<2;trial++){
            c.open(mode,l);
            c.slow=trial==1;
            String s=c.challenge();
            check(c.press(0)==0);
            String expected=mode==2?s.substring(0,s.length()-1):s;
            check(hear(c).equals(expected));
            if(mode==2)check(s.substring(s.length()/2).equals(Choir.LOOPS[l]));
            while(!c.done){
                int next=s.charAt(c.index)-'0';
                if(trial==1){
                    int before=c.index;
                    check(c.press((next+1)%4)==-1 && c.index==before);
                    c.listen(true);check(hear(c).equals(expected));
                }
                check(c.press(next)>0);
            }
            check(c.rating()==2-trial && c.press(0)==0);
            c.listen(false);check(hear(c).equals(s));
        }
        System.out.println("30 challenges, duet, replay, missed notes and both tempos passed");
    }
}
