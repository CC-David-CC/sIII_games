package com.ksu.phonegames.game42;

/** Mount the light bar on the interpolated coupe roof, independent of wheel detail. */
final class Patrol {
    static void draw(Batch b,Pose last,Car car,double t,boolean near,boolean responding,long tick){
        last.draw(b,car,t,0x21416a,near);
        // The near mesh leaves the drawing frame on its last wheel.
        b.frame(Pose.mix(last.x,car.x,t),Pose.mix(last.y,car.y,t),Pose.mix(last.z,car.z,t),
                last.yaw+Chase.wrap(car.yaw-last.yaw)*t,
                Pose.mix(last.pitch,car.pitch,t),Pose.mix(last.roll,car.roll,t));
        double roof=car.height, center=-.068*car.length;
        b.box(-.45,roof+.026,center,.15,.052,.21,0x101c2b);
        b.box(.45,roof+.026,center,.15,.052,.21,0x101c2b);
        b.box(0,roof+.082,center,1.27,.06,.265,0x172135);
        boolean blue=responding&&tick%32<16;
        b.box(-.394,roof+.178,center,.46,.132,.24,blue?0x91faff:0x2576de);
        b.box(.394,roof+.178,center,.46,.132,.24,responding&&!blue?0xffad85:0xf04436);
        b.box(0,roof+.167,center,.32,.11,.22,0xefdcb5);
    }
}
