package com.ksu.phonegames.button_buggy;

import java.io.Serializable;

/** Three field trials in one run. All distances are in the same units as the road. */
final class Trail implements Serializable {
    private static final long serialVersionUID=1L;
    static final int BUILD=0, DRIVE=1, PIT=2, HOME=3;
    static final int LENGTH=450, TEST=320, COIN=151;
    static final String[] NAMES={"Honey Hill","Pebble Path","Splash Bay","Daisy Downs","Bluebell Ridge","Moon Lake"};
    static final String[] PARTS={"Roller","Grip","Paddle","Lamp","Gears","Fan","Spring","Balloon","Magnet"};
    static final String[] TESTS={"Fast track","Boulders","Pond","Dark cave","Steep hill","Headwind","High fence","Long gap","Lost nut"};
    static final String[] TIPS={"Roll faster","Grip the rocks","Float on water","Light the tunnel","Push uphill","Beat the wind","Bounce high","Stay in the air","Pull the nut"};
    static final int[][] ROUTES={{0,3,6},{1,4,8},{2,5,7},{0,5,8},{1,3,7},{2,4,6}};
    // Rows are the installed wheel. Columns are boardwalk, rough rock and stream.
    private static final int[][] ROLL={{135,60,41},{96,124,48},{85,69,115}};
    private static final int[] MASS={0,5,3}, THRUST={0,4,9};
    static final double DT=1./60;
    int state,course,paint,stage,medals,repairs;
    final int[] parts={0,0,0};
    double x,speed,angle,hop,vertical,carry,light,field;
    int motion;
    boolean armed,coin,cleared;
    boolean fit(int group,int item){
        if(group<0||group>2||item<0||item>2)return false;
        if(state!=BUILD && (state!=PIT||group!=stage))return false;
        parts[group]=item;
        if(state==PIT){repairs++;launch();}
        return true;
    }
    void build(int n){
        if(n<0||n>=ROUTES.length)return;
        course=n;state=BUILD;stage=medals=repairs=0;
        reset();
    }
    void start(){
        stage=medals=repairs=0;
        launch();
    }
    private void reset(){
        x=speed=angle=hop=vertical=carry=light=field=0;
        armed=cleared=false;motion=0;
        coin=(medals&(1<<stage))!=0;
    }
    private void launch(){reset();state=DRIVE;}
    int trial(){return ROUTES[course][stage];}
    int part(int row){return row*3+parts[row];}
    double radius(){return parts[0]==0?17:parts[0]==1?20:19;}
    // Side profile, positive upwards. Both wheels sample this profile.
    double road(double u){
        if(u<=0||u>=LENGTH)return 0;
        double k=Math.min(1,Math.min(u,LENGTH-u)/65);
        switch(trial()){
            case 1:return k*(11*Math.sin(u*.054)+4*Math.cos(u*.137));
            case 2:return -k*Math.max(0,Math.min(1,Math.min(u-75,420-u)/45))*(parts[0]==2?5:29);
            case 4:return 77*Math.max(0,Math.min(1,Math.min((u-120)/190,(450-u)/100)));
            default:return 4*k*Math.sin(u*.037);
        }
    }
    double axle(double u){return (road(u-37)+road(u+37))*.5;}
    double pitch(){return Math.atan2(road(x+37)-road(x-37),74);}
    private double target(){
        int trial=trial();
        int bonus=THRUST[parts[1]]-MASS[parts[2]];
        if(trial<3)return ROLL[parts[0]][trial]+bonus;
        int cruise=114+bonus-3*parts[0];
        if(trial==4 && x>=120 && x<322)return cruise-(parts[1]==1?17:69);
        if(trial==5 && x>=100 && x<340)return cruise-(parts[1]==2?9:65);
        return cruise;
    }
    double need(){
        switch(trial()){
            case 0:return 118;
            case 1:case 2:return 99;
            case 3:return .92;
            case 4:case 5:return 83;
            case 6:return 86;
            case 7:return 54;
            default:return 105;
        }
    }
    double gauge(){
        switch(trial()){
            case 3:return light;
            case 6:case 7:
            case 8:return field;
            default:return speed;
        }
    }
    boolean jump(){
        if(state!=DRIVE || hop>0 || vertical>0 || (stage==2&&x>=204))return false;
        // Tapping in advance is fine. Take off as the gold marker reaches the rear wheel.
        if(x<108){armed=true;return true;}
        vertical=344;return true;
    }
    boolean suggestedJump(){return state==DRIVE && !coin && x<160 && hop==0 && !armed;}
    void advance(double dt){
        if(state!=DRIVE||!Double.isFinite(dt)||dt<=0)return;
        carry+=Math.min(dt,.25);
        while(state==DRIVE&&carry>=DT){carry-=DT;step();}
    }
    private void step(){
        int test=trial();
        double last=x;
        speed+=Math.max(-4,Math.min(4,(target()-speed)*.14));
        x+=speed*DT;
        angle+=speed*DT/radius();
        motion++;
        if(armed&&x>=108){armed=false;vertical=344;}
        hop+=vertical*DT;
        if(hop<=0){hop=0;vertical=0;}
        else vertical-=780*DT;
        if(!coin && Math.abs(x-COIN)<27 && hop>38){
            coin=true;medals|=1<<stage;
        }
        if(test==3&&x>120)light=Math.min(1,light+DT*(parts[1]==0?.92:.18));
        if(stage==2){
            if(last<218&&x>=218){hop=vertical=0;}
            double d=x-224;
            // The spring throws a short high arc. The balloon stays up longer.
            if(test==8){
                double reach=parts[2]==2?137:36;
                if(d>0)field=Math.min(reach,field+DT*193);
            }else if(d>0){
                if(parts[2]==0){
                    double u=d/171;
                    field=Math.max(0,4*111*u*(1-u));
                }else if(parts[2]==1)field=Math.max(0,67*Math.min(1,Math.min(d/40,(212-d)/38)));
            }
        }
        int boundary=test==7?375:TEST;
        if(!cleared && x>=boundary){
            if(gauge()<need()){
                state=PIT;return;
            }
            cleared=true;
        }
        if(x>=LENGTH){
            if(stage==2){x=LENGTH;state=HOME;speed=0;}
            else{stage++;launch();}
        }
    }
    double lift(){return hop+(trial()==6||trial()==7?field:0);}
}
