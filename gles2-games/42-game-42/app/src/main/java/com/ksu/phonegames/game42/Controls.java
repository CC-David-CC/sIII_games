package com.ksu.phonegames.game42;

import static java.lang.Math.*;

/** Analog commands are latched only at simulation boundaries. */
final class Controls {
    double steer,gas,brake,hand;
    boolean reverse,look;
    void set(double steer,double gas,double brake,double hand,boolean reverse,boolean look){
        this.steer=Chase.clip(steer,1);this.gas=max(0,min(1,gas));this.brake=max(0,min(1,brake));
        this.hand=max(0,min(1,hand));this.reverse=reverse;this.look=look;
    }
    void copy(Controls other){set(other.steer,other.gas,other.brake,other.hand,other.reverse,other.look);}
    void clear(){set(0,0,0,0,false,false);}
    // Reject the tap before it enters the clock queue. Include sideways drift.
    boolean shift(Car car){
        if(car.vx*car.vx+car.vz*car.vz>=.3*.3)return false;
        reverse=!reverse;
        return true;
    }
    void apply(Car c){
        c.steering=steer;c.gas=gas;c.brake=brake;c.hand=hand;
        if(c.reverse!=reverse){
            if(abs(c.speed())<.3)c.reverse=reverse;
            else {c.brake=max(.6,brake);c.gas=0;}
        }
    }
}
