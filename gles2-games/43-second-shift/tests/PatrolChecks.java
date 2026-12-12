package com.ksu.phonegames.game42;

public final class PatrolChecks {
    // Batch.block emits top then four sides then bottom. Check the mount
    // actually meets the rendered roof, without using car pose math as oracle.
    static double face(Batch b,int offset,int axis){
        double sum=0;
        for(int i=0;i<4;i++)sum+=b.vertices.getFloat(16*(offset+i)+4*axis);
        return sum/4;
    }
    public static void main(String[] args){
        Batch b=new Batch(4096);
        Car c=new Car(1);
        Pose pose=new Pose();
        int cases=0;
        for(double heading:new double[]{0,1.25,3.1,-3.12})for(int slope=-1;slope<=1;slope++){
            c.place(14,7,-149,heading);
            c.pitch=.2*slope;c.roll=-.1*slope;c.steer=.42;
            pose.capture(c);
            c.x+=1.7;c.z+=.12;c.y+=.13;c.yaw=Chase.wrap(heading+.13);
            c.pitch+=.04;c.roll+=.07;c.steer=-.36;
            for(int i=0;i<=10;i++)for(int detail=0;detail<2;detail++){
                b.clear();
                Patrol.draw(b,pose,c,i*.1,detail==1,true,2*i);
                int feet=b.nv-6*24;
                for(int axis=0;axis<3;axis++){
                    double surface=face(b,3*24,axis);
                    double center=(face(b,feet+20,axis)+face(b,feet+44,axis))*.5;
                    assert Math.abs(surface-center)<.00003:"Floating mount "+detail;
                }
                cases++;
            }
        }
        System.out.println(cases+" roof checks passed for tilted, steering and interpolated near and far patrol cars");
    }
}
