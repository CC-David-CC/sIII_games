package com.ksu.phonegames.marble_maze;

/** X increases to the right of the portrait display. Z increases downscreen. */
final class Roll implements java.io.Serializable {
    static final double R=.30, LIMIT=4.2, STEP=1.0/120;
    static final String[] NAMES={"Sun deck","Switchback","Canals","The fork","Courtyard","Spiral"};
    static final String[] TIPS={"Roll along the edge to the mint ring","Go right first, then cross back",
        "Use the gaps above and below","Take the rim or thread the center",
        "Leave the outer path for the courtyard","Follow the outer rim, then turn in"};
    // Inner walls use center X, Z and two half extents for rendering and contacts.
    static final double[][][] WALLS={
        {{0,0,1.45,.42}},
        {{-1.1,1.5,3.4,.21},{1.1,-1.5,3.4,.21}},
        {{-1.5,1.1,.21,3.4},{1.5,-1.1,.21,3.4}},
        {{-1.6,0,.24,2.65},{1.6,0,.24,2.65}},
        {{0,1.8,2.5,.2},{0,-1.8,2.5,.2},{-2.3,0,.2,1.8}},
        {{-1,2.1,3.5,.2},{2.3,0,.2,2.1},{0,-2.1,2.5,.2},{-2.3,-1.55,.2,.55}}
    };
    static final double[][][] PITS={
        {{-2.2,-1.7}},
        {{0,3.0},{-1.5,-3}},
        {{-3,.8},{3,-1.5}},
        {{-.82,1.3},{.82,-1.3},{-3,-1}},
        {{-2.3,3},{-.8,-3.1},{1,3.1}},
        {{-.9,3.2},{3.15,-1.2},{-3.05,1.5},{.95,-.83}}
    };
    static final double[][] POINTS={{-4.2,4.2,4.2,-4.2},{-4.2,4.2,4.2,-4.2},
        {-4.2,4.2,4.2,-4.2},{0,4.2,0,-4.2},{-4.2,4.2,0,0},{-4.2,4.2,0,0}};
    final int level;
    final boolean practice;
    double x,z,vx,vz,time,delay,carry,ax,az;
    int falls;
    boolean won,hit;
    Roll(int level,boolean practice){
        this.level=level;this.practice=practice;
        reset();
    }
    void reset(){x=POINTS[level][0];z=POINTS[level][1];vx=vz=ax=az=0;}
    boolean lost(){return falls>=3 && !practice;}
    static double tilt(double component){
        return Math.copySign(Math.min(1,Math.max(0,Math.abs(component)-.18)/2.4),component);
    }
    static double right(double rawX,double neutralX){return tilt(neutralX-rawX);}
    static double down(double rawY,double neutralY){return tilt(rawY-neutralY);}
    // Accelerometer samples in m/s². The resting phone may be angled toward
    // the player. Project pitch onto the tangent of gravity in the Y/Z plane,
    // so steering toward the bottom still works with the screen near upright.
    static final class Neutral {
        static final int COUNT=18;
        int samples;
        private double x,y,z;
        void reset(){samples=0;x=y=z=0;}
        boolean ready(){return samples==COUNT;}
        boolean valid(double a,double b,double c){
            double length2=a*a+b*b+c*c;
            return length2>=49 && length2<=169;
        }
        void add(double a,double b,double c){
            if(ready())return;
            if(!valid(a,b,c)){reset();return;}
            double dx=a-x,dy=b-y,dz=c-z;
            if(dx*dx+dy*dy+dz*dz>.48*.48)reset();
            samples++;
            x+=(a-x)/samples;
            y+=(b-y)/samples;
            z+=(c-z)/samples;
        }
        double horizontal(double rawX){return ready()?right(rawX,x):0;}
        double vertical(double rawY,double rawZ){
            if(!ready())return 0;
            double length=Math.sqrt(y*y+z*z);
            if(length<2)return down(rawY,y);
            return tilt((rawY*z-rawZ*y)/length);
        }
    }
    void contact(double nx,double nz,double depth){
        x+=nx*depth;z+=nz*depth;
        double v=vx*nx+vz*nz;
        if(v<0){
            hit|=v< -1.65;
            double impulse=v*(v< -1.65?1.17:1);
            vx-=impulse*nx;vz-=impulse*nz;
        }
    }
    private void step(double u,double v){
        if(delay>0){delay-=STEP;return;}
        time+=STEP;
        double scale=Math.max(1,Math.sqrt(u*u+v*v));
        ax+=(u/scale-ax)*.17;
        az+=(v/scale-az)*.17;
        double speed=practice?3.1:4.6;
        // Viscous drag caps travel per substep at 0.039, well below a rail.
        vx+=(speed*ax-vx)*.043;
        vz+=(speed*az-vz)*.043;
        x+=vx*STEP;z+=vz*STEP;
        for(int pass=0;pass<2;pass++){
            if(x>LIMIT)contact(-1,0,x-LIMIT);
            if(x< -LIMIT)contact(1,0,-LIMIT-x);
            if(z>LIMIT)contact(0,-1,z-LIMIT);
            if(z< -LIMIT)contact(0,1,-LIMIT-z);
            for(double[] w:WALLS[level]){
                double dx=x-Math.max(w[0]-w[2],Math.min(w[0]+w[2],x));
                double dz=z-Math.max(w[1]-w[3],Math.min(w[1]+w[3],z));
                double sq=dx*dx+dz*dz;
                if(sq<R*R && sq>0){
                    double d=Math.sqrt(sq);
                    contact(dx/d,dz/d,R-d);
                }
            }
        }
        for(double[] pit:PITS[level])if(near(pit[0],pit[1],.47)){
            falls++;delay=1;reset();return;
        }
        won=near(POINTS[level][2],POINTS[level][3],.67);
    }
    boolean near(double a,double b,double radius){
        return (a-x)*(a-x)+(b-z)*(b-z)<=radius*radius;
    }
    void tick(double dt,double u,double v){
        hit=false;
        carry+=dt;
        while(carry>=STEP && !won && !lost()){
            carry-=STEP;
            step(u,v);
        }
    }
}
