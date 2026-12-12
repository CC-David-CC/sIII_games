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
        }
        for(World.Sign sign:world.signs){
            art.clear();
            Harbor.sign(art,sign);
            check(art);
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
