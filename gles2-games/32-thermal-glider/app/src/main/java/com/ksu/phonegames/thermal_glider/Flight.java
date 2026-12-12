package com.ksu.phonegames.thermal_glider;

import static java.lang.Math.*;

/** Fixed-step sailplane. Y is height, zero heading flies toward negative Z. */
final class Flight implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    static final double STEP = 1./60, SPAN = 1.32, FLOOR = .25;
    static final double CLIMB_GOAL = 16;
    final int level;
    double x,y,z,yaw,bank,pitch,vertical=-.95,elapsed,speed=7;
    double bearing,distance,goalHeight,goalX,goalZ,missTime,precision;
    int passed, hintX,hintY,score;
    boolean lift, returning, won;
    String failure="";
    boolean done() { return won || !failure.isEmpty(); }
    Route route() { return Route.ALL[level]; }
    Flight(int level) {
        this.level=level;
        y=route().height;
        guide();
    }

    static double wrap(double angle) { return atan2(sin(angle),cos(angle)); }
    static double clamp(double value) { return max(-1,min(1,value)); }

    // The hoop is a light marker. Test wing clearance at the interpolated
    // crossing, including the bank angle and the direction of travel.
    double crossing(Route.Gate g,double ox,double oy,double oz) {
        double before=g.along(ox,oz),after=g.along(x,z);
        if (before>=0 || after<0) return -1;
        double t=-before/(after-before);
        double side=g.side(ox+t*(x-ox),oz+t*(z-oz));
        double height=oy+t*(y-oy)-g.y;
        double roll=bank*.78;
        double forward=sin(yaw)*g.nx-cos(yaw)*g.nz;
        if (forward<=0) return -2;
        // A diagonal passage puts the two wing tips through the plane at
        // different times. Project each along the current flight direction.
        double tipX=SPAN*cos(roll)/forward;
        double delay=tipX*(cos(yaw)*g.nx+sin(yaw)*g.nz)/speed;
        double tipY=-SPAN*sin(roll)-vertical*delay;
        double far=max(hypot(side+tipX,height+.18+tipY),hypot(side-tipX,height+.18-tipY));
        if (far>Route.OPENING-.09 || hypot(side,height)>Route.OPENING-.42) return -2;
        return hypot(side,height);
    }

    void step(double horizontal,double noseUp) {
        if (done()) return;
        Route r=route();
        double ox=x,oy=y,oz=z;
        elapsed+=STEP;
        missTime=max(0,missTime-STEP);
        bank+=(clamp(horizontal)-bank)*.12;
        pitch+=(clamp(noseUp)-pitch)*.10;
        speed+=(7-.8*pitch-speed)*.045;
        yaw=wrap(yaw+bank*1.10*STEP);
        x+=speed*sin(yaw)*STEP;
        z-=speed*cos(yaw)*STEP;
        lift=hypot(x-r.liftX,z-r.liftZ)<Route.LIFT_RADIUS;
        double rate=-.95+(pitch>0?.63:1.55)*pitch-.22*bank*bank;
        if (lift) rate+=3.05;
        vertical+=(rate-vertical)*.14;
        y=min(30,y+vertical*STEP);
        if (passed<r.gates.length) {
            double d=crossing(r.gates[passed],ox,oy,oz);
            if (d>=0) {
                passed++;
                precision+=max(0,1-d/Route.OPENING);
                missTime=0;
                returning=false;
            } else if (d==-2) missTime=2;
        }
        if (r.bank && passed==r.gates.length || r.climb && lift && y>=CLIMB_GOAL) win();
        else if (y<=FLOOR) {
            double t=(oy-FLOOR)/(oy-y);
            x=ox+(x-ox)*t;
            z=oz+(z-oz)*t;
            y=FLOOR;
            land();
        } else if (abs(x)>95 || z>60 || z<r.stripZ-75 || elapsed>120) {
            failure="Outside the flight zone. Turn toward the arrow.";
        }
        guide();
    }

    void land() {
        Route r=route();
        if (r.climb) failure="Bank inside the turquoise column to gain lift.";
        else if (passed<r.gates.length) failure="Aim through the amber hoop before descending.";
        else if (z>r.stripZ) failure="Short of the runway. Raise the nose earlier.";
        else if (z<r.stripZ-Route.RUNWAY) failure="Long landing. Lower the nose after the last hoop.";
        else if (abs(x-r.stripX)>Route.HALF_WIDTH-SPAN) failure="Line up with the runway center stripe.";
        else if (abs(bank)>.45 || abs(yaw)>.63) failure="Level the wings and face down the runway.";
        else if (vertical< -1.8) failure="Hard landing. Ease the nose up before touchdown.";
        else win();
    }

    private void win() {
        won=true;
        double accuracy=route().climb?1:precision/route().gates.length;
        double quality=route().landing?1-abs(x-route().stripX)/Route.HALF_WIDTH:accuracy;
        score=(int)round(500*accuracy+250*quality+250*min(1,route().par/elapsed));
    }

    void guide() {
        Route r=route();
        double turn=0,desired=0;
        if (r.climb) {
            goalX=r.liftX;
            goalZ=r.liftZ;
            goalHeight=CLIMB_GOAL;
        } else if (passed<r.gates.length) {
            Route.Gate g=r.gates[passed];
            double ahead=g.along(x,z);
            if (ahead>=0) returning=true;
            if (ahead< -14) returning=false;
            goalX=g.x-(returning?21*g.nx:0);
            goalZ=g.z-(returning?21*g.nz:0);
            goalHeight=g.y;
        } else {
            goalX=r.stripX;
            goalZ=r.stripZ-16;
            goalHeight=FLOOR;
        }
        double dx=goalX-x,dz=goalZ-z;
        distance=hypot(dx,dz);
        bearing=wrap(atan2(dx,-dz)-yaw);
        turn=clamp(bearing*1.65);
        if (r.climb) {
            if (distance<6.5 && lift) turn=1;
            else if (lift) turn=clamp((bearing-.86)*1.35);
            desired=.5;
        } else {
            double seconds=max(.55,distance/speed);
            double required=(goalHeight-y)/seconds;
            double change=required+.95+.22*bank*bank-(lift?3.05:0);
            desired=clamp(change/(change>0?.63:1.55));
            if (passed==r.gates.length && r.landing) {
                turn=clamp(wrap(atan2(dx,max(9,-dz*.55))-yaw)*1.7);
                if (z<r.stripZ && y<1.35) desired=.25;
            }
        }
        hintX=(int)round(turn*6);
        hintY=(int)round(desired*6);
    }
}
