package com.ksu.phonegames.paddle_duel;
import java.util.Random;

class MatchTest {
    static void check(boolean ok){ if(!ok)throw new AssertionError(); }
    static Match shot(int offset){
        Match m=new Match(0,false,2);
        m.delay=0;
        m.x=180+offset;
        m.y=Match.HOME-Match.R-Match.END-1;
        m.vx=0;
        m.vy=396;
        return m;
    }
    static void boundaries(){
        for(int offset=-35;offset<=35;offset++){
            Match m=shot(offset);
            double target=m.returnTarget();
            check(m.tick()==Match.PLAYER);
            check(Math.abs(target-m.project(Match.AWAY+Match.END+Match.R))<1e-6);
        }
        Match center=shot(0);
        check(center.tick()==Match.PLAYER);
        check(center.vx==0 && center.vy<0);
        check(center.tick()==Match.NONE);
        Match edge=shot(39);
        while(edge.rally==0 && edge.against==0) edge.tick();
        check(edge.vx>180 && edge.vy<0);
        Match late=shot(54);
        while(late.y<Match.HOME+1) late.tick();
        late.drag(late.x);
        while(late.against==0)late.tick();
        for(int i=0;i<150;i++) late.tick();
        check(late.against==1 && late.hitCount==0);
        for(int i=0;i<1000;i++) {
            Match m=new Match(i%3,false,i*997L);
            double end=m.landing();
            m.drag(end<180?320:40);
            while(m.y<Match.HOME-Match.R-Match.END)m.tick();
            check(Math.abs(end-m.x)<2);
        }
    }

    static void steadyReturns(int rival,boolean alternate){
        // A uniform edge drill once outlasted the phone tour's entire deadline.
        int longest=0;
        for(int seed=0;seed<500;seed++){
            Match m=new Match(rival,false,seed);
            boolean ready=true;
            while(!m.over() && m.elapsed<160){
                if(m.vy>0 && ready){
                    int aim=(int)m.landing();
                    int edge=Math.min(aim-29,331-aim);
                    int offset=rival==0?32:(int)((edge+(rival==2?62:0))/7.4);
                    m.drag(aim+(alternate?(m.hitCount%2==0?32:-32):(aim<180?offset:-offset)));
                    ready=false;
                }
                if(m.vy<0)ready=true;
                m.tick();
            }
            if(!m.won())throw new AssertionError(Match.NAMES[rival]+" return drill, seed "+seed);
            longest=Math.max(longest,(int)Math.ceil(m.elapsed));
        }
        System.out.println(Match.NAMES[rival]+" 500 matches, alternate="+alternate+" longest "+longest+" seconds");
    }

    public static void main(String[] args){
        boundaries();
        steadyReturns(1,true);
        for(int i=0;i<3;i++)steadyReturns(i,false);
        for(int i=0;i<300;i++) {
            Match idle=new Match(i%3,false,17L*i);
            for(int j=0;j<180*120 && !idle.over();j++)idle.tick();
            check(idle.over() && !idle.won());
        }
        for(int style=0;style<3;style++){
            int wins=0,high=0,hits=0;
            double total=0;
            for(int seed=0;seed<40;seed++){
                Match m=new Match(style,false,seed);
                Random rng=new Random(seed);
                int next=0;
                for(int i=0;i<180*190 && !m.over();i++){
                    if(i==next) {
                        next+=36+rng.nextInt(23);
                        if(m.vy>0){
                            double px=m.landing();
                            m.drag(px+(m.hitCount%2==0?32:-32)+rng.nextDouble()*12-6);
                        }
                    }
                    m.tick();
                    check(m.x>=29 && m.x<=331 && m.cpu>=56 && m.cpu<=304);
                }
                check(m.over());
                if(m.won())wins++;
                hits+=m.hitCount;
                total+=m.elapsed;
                high=Math.max(high,m.longest);
            }
            check(wins>=34);
            System.out.println(style+" wins="+wins+" average="+total/40+" hits="+hits/40+" longest="+high);
        }
    }
}
