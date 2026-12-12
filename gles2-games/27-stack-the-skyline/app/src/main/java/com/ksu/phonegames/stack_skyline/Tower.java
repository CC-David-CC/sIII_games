package com.ksu.phonegames.stack_skyline;

final class Tower implements java.io.Serializable {
    static final String[] NAMES={"Harbor","Midtown","Air bridge","Neon pier","Observatory"};
    static final String[] CUES={"Smooth approach","Straight sweep","Alternating pace","Slow near center","Quick through center"};
    static final double BASE=4, SNAP=.32;
    final int level, goal;
    final boolean practice;
    final double[] x=new double[14],z=new double[14],w=new double[14],d=new double[14];
    double age,offset,flash;
    int n, streak, perfect;
    boolean lost;
    String message="Line up the two bars";
    Tower(int level,boolean practice){
        this.level=level;
        this.practice=practice;
        goal=6+level*2- (level==4?1:0);
        w[0]=d[0]=BASE;
        update(0);
    }
    boolean alongX(){return n%2==0;}
    boolean won(){return n==goal;}
    double size(){return alongX()?w[n]:d[n];}
    void update(double delta){
        if(lost || won())return;
        age+=delta*(practice?.62:1);
        flash=Math.max(0,flash-delta);
        double a=age*(level==0?1.18:level==2 && n%2==1?1.68:1.42);
        double v=Math.cos(a);
        switch(level){
            case 1: v=Math.asin(v)*2/Math.PI;break;
            case 3: v=v*(.52+.48*v*v);break;
            case 4: v=Math.cos(a-.09*Math.sin(2*a));break;
        }
        offset=v*4.6*((n%4<2)?1:-1);
    }
    void place(){
        if(lost || won() || age<.16)return;
        double off=Math.abs(offset);
        if(off>=size()){
            lost=true;
            message="No overlap • wait for the bars to meet";
            return;
        }
        boolean snap=off<=SNAP;
        if(snap){off=0;perfect++;}
        double shift=snap?0:offset*.5;
        int i=n+1;
        x[i]=x[n]+(alongX()?shift:0);
        z[i]=z[n]+(alongX()?0:shift);
        w[i]=w[n]-(alongX()?off:0);
        d[i]=d[n]-(alongX()?0:off);
        streak=off<=.68?streak+1:0;
        message=snap?"Perfect • no trim":streak>0?"Clean landing":"Edge trimmed";
        if(streak>0 && streak%3==0 && (w[i]<BASE || d[i]<BASE)){
            w[i]=Math.min(BASE,w[i]+.65);
            d[i]=Math.min(BASE,d[i]+.65);
            message="Restored • three clean drops";
        }
        n=i;
        flash=.65;
        age=0;
        update(0);
    }
}
