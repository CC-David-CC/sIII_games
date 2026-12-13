package com.ksu.phonegames.game42;

/** Exercise the actual indexed geometry on the host, including the two sky palettes. */
public final class ShowcaseTest {
    static void check(Batch b) {
        b.publish(false);
        b.publish(true);
        for(int i=0;i<b.nv;i++)for(int j=0;j<3;j++)
            assert Float.isFinite(b.vertices.getFloat(i*16+j*4));
        for(int i=0;i<b.nf;i++)assert (b.faces.get(i)&65535)<b.nv;
        for(int i=0;i<b.nl;i++)assert (b.lines.get(i)&65535)<b.nv;
    }
    public static void main(String[] args){
        World world=new World();
        java.nio.ByteBuffer tile=Harbor.materials();
        int[] cover=new int[3];
        assert tile.remaining()==128*128*4;
        for(int i=0;i<128*128;i++){
            int sum=0;
            for(int k=0;k<3;k++){
                int a=tile.get(4*i+1+k)&255;
                sum+=a;
                cover[k]+=a;
            }
            assert sum<=255;
        }
        for(int mask:cover)assert mask>0;
        for(World.Mark m:world.marks){
            assert Math.hypot(m.x1-m.x0,m.z1-m.z0)>1e-4;
            assert m.width>0&&(m.color==0xfff8f0ce||m.color==0xffffb444);
        }
        System.out.println(world.marks.size()+" painted strips, "+world.signs.size()+" two-sided signs");
        Batch sky=new Batch(320,true);
        for(int i=0;i<2;i++){
            sky.clear();
            Harbor.sky(sky,new Chase(),i!=0);
            check(sky);
        }
        // Scene allocates a new 5400-vertex chunk after 3400 vertices.
        Batch art=new Batch(2000);
        int largest=0;
        for(World.Solid s:world.solids)if(s.kind==World.BUILDING||s.name.startsWith("Sail")){
            art.clear();
            Harbor.detail(art,s);
            check(art);
            largest=Math.max(largest,art.nv);
            // Very thin wall overlays turn into intermittent slivers on the horizon.
            if(s.kind==World.BUILDING&&!s.name.equals("Tower")&&!s.name.equals("Gantry")){
                Batch shell=new Batch(48);
                Harbor.shell(shell,s);
                shell.box(0,0,0,1,1,1,0xffffff);
                check(shell);
                assert shell.nv==48;
                for(int j=0;j<shell.nv;j++){
                    int tag=shell.vertices.get(16*j+15)&255;
                    if(j<4||j>=20)assert tag==255;
                    else {
                        assert (tag>=128)==(j>=12);
                        assert tag%128==1+Math.round(4*s.top)%48;
                    }
                }
                for(int i=0;i<art.nv;i++){
                    double x=Math.abs(art.vertices.getFloat(i*16)-s.x)-s.width/2;
                    double y=art.vertices.getFloat(i*16+4);
                    double z=Math.abs(art.vertices.getFloat(i*16+8)-s.z)-s.length/2;
                    if(y>s.bottom+.2&&y<s.top-.1)
                        // Only exposed geometry can cover a wall. The back
                        // of each canopy sits inside the solid building.
                        assert Math.max(x,z)<0||Math.max(x,z)>.1
                            :s.name+" has a thin wall overlay at "+x+", "+y+", "+z;
                }
            }
        }
        for(World.Sign sign:world.signs){
            art.clear();
            Harbor.sign(art,sign);
            check(art);
            // A sign has exactly two painted faces. Projecting separate
            // glyph planes over the backing shimmers when seen edge-on.
            int[] samples=new int[2];
            for(int k=0;k<art.nv;k++){
                double x=art.vertices.getFloat(16*k)-sign.x;
                double z=art.vertices.getFloat(16*k+8)-sign.z;
                double d=x*Math.sin(sign.yaw)-z*Math.cos(sign.yaw);
                assert Math.abs(Math.abs(d)-.06)<.0001:sign.text+" sign plane at "+d;
                samples[d>0?1:0]++;
            }
            assert samples[0]>0&&samples[0]==samples[1];
        }
        art.clear();
        Harbor.harbor(art);
        art.box(0,0,0,1200,.1,1400,0x26839c);
        check(art);
        Batch moving=new Batch(14000,true),ghost=new Batch(256);
        Pose pose=new Pose();
        for(int i=0;i<9;i++){
            Car car=new Car(i%3);
            car.place(0,0,0,0);
            pose.capture(car);
            ghost.clear();
            pose.draw(ghost,car,1,0x35ffca,false);
            check(ghost);
            int start=moving.nv;
            pose.draw(moving,car,1,0x35ffca,true);
            check(moving);
            if(car.model==0){
                int above=0;
                for(int j=start;j<moving.nv;j++)
                    if(Math.abs(moving.vertices.getFloat(j*16+4)-car.height-.008)<1e-5)above++;
                assert above==8:"Roof stripes intersect the cabin";
            }
        }
        System.out.println("Vertices: backdrop "+sky.nv+", largest landmark "+largest+
                ", sea "+art.nv+", nine close cars "+moving.nv);
    }
}
