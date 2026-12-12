package com.ksu.phonegames.game42;

import java.util.ArrayList;
import static java.lang.Math.*;

/** Source geometry shared by the vehicle, road signs, events, camera and renderer. */
final class World {
    static final int WALL=1, RAIL=2, PILLAR=3, DECK=4, BUILDING=5;
    static final int ASPHALT=0, LOOSE=1, DAMP=2, CURB=3;
    static final int QUAY=0, YARD=1, HEIGHTS=2;
    final double startX=0,startY=0,startZ=0,startYaw=0;
    final ArrayList<Solid> solids=new ArrayList<>();
    final ArrayList<Road> roads=new ArrayList<>();
    final ArrayList<Mark> marks=new ArrayList<>();
    final ArrayList<Sign> signs=new ArrayList<>();
    Solid tower;
    static class Sign {
        double x,y,z,yaw;
        int area;
        String text;
    }
    static class Solid {
        int id,kind;
        String name;
        double x,z,yaw,width,length,bottom,top;
        private int visited;
        private double ex,ez;
    }
    static class Road {
        double[] x,y,z;
        double nx,ny,nz;
        int deck,material,id,area;
        String name;
        private double plane,x0,z0,x1,z1;
    }
    /** Painted stripe endpoints, with width across the stripe. */
    static class Mark {
        double x0,y0,z0,x1,y1,z1,width;
        int color;
    }
    static class Hit {
        double y,nx,ny,nz;
        int deck,material,id;
    }

    // Each occupied cell stores only an ordered set of local references.
    // 16 m cells fit a normal near-camera sweep. IDs do not depend on cell size.
    private static final int N=64;
    private static final class Cell {
        final ArrayList<Solid> boxes=new ArrayList<>();
        final ArrayList<Road> ground=new ArrayList<>();
    }
    private final Cell[] cells=new Cell[N*N];
    private int token;
    private static int tile(double x){return (int)floor(x/16);}
    private Cell cell(int i,int j,boolean create){
        int k=(i & (N-1))+N*(j & (N-1));
        if(cells[k]==null && create)cells[k]=new Cell();
        return cells[k];
    }
    private void insert(double x0,double z0,double x1,double z1,Road road,Solid box){
        int ix=tile(x0-1e-6), iz=tile(z0-1e-6);
        int lastX=min(ix+N-1,tile(x1+1e-6)),lastZ=min(iz+N-1,tile(z1+1e-6));
        for(int i=ix;i<=lastX;i++)for(int j=iz;j<=lastZ;j++){
            Cell c=cell(i,j,true);
            if(road!=null)c.ground.add(road);else c.boxes.add(box);
        }
    }
    World(){this(false);}
    World(boolean blank){if(!blank)city();}
    Solid box(String name,int kind,double x,double z,double yaw,double width,double length,double bottom,double top){
        Solid o=new Solid();
        o.name=name;o.id=solids.size();o.kind=kind;
        o.x=x;o.z=z;o.yaw=yaw;o.width=width;o.length=length;o.bottom=bottom;o.top=top;
        if(!(width>0 && length>0 && top>bottom))throw new IllegalArgumentException(name);
        double c=abs(cos(yaw)),s=abs(sin(yaw));
        o.ex=(c*width+s*length)/2;o.ez=(s*width+c*length)/2;
        solids.add(o);
        insert(x-o.ex,z-o.ez,x+o.ex,z+o.ez,null,o);
        return o;
    }
    /** xyz triples around the rim in either winding. Flat or uniformly sloped. */
    Road road(String name,int deck,int material,double... xyz){
        Road r=new Road();
        int n=xyz.length/3;
        r.id=roads.size();r.deck=deck;r.material=material;r.name=name;
        r.x=new double[n];r.y=new double[n];r.z=new double[n];
        for(int i=0;i<n;i++){
            r.x[i]=xyz[i*3];r.y[i]=xyz[i*3+1];r.z[i]=xyz[i*3+2];
        }
        double ax=r.x[1]-r.x[0],ay=r.y[1]-r.y[0],az=r.z[1]-r.z[0];
        double bx=r.x[2]-r.x[0],by=r.y[2]-r.y[0],bz=r.z[2]-r.z[0];
        double nx=ay*bz-az*by,ny=az*bx-ax*bz,nz=ax*by-ay*bx;
        if(abs(ny)<1e-10 || n<3 || n>4)throw new IllegalArgumentException(name);
        if(ny<0){
            swap(r.x,1,n-1);swap(r.y,1,n-1);swap(r.z,1,n-1);
        }
        double scale=copySign(1/sqrt(nx*nx+ny*ny+nz*nz),ny);
        r.nx=nx*scale;r.ny=ny*scale;r.nz=nz*scale;
        r.plane=r.nx*r.x[0]+r.ny*r.y[0]+r.nz*r.z[0];
        r.x0=r.x1=r.x[0];r.z0=r.z1=r.z[0];
        for(int i=1;i<n;i++){
            if(abs(r.nx*r.x[i]+r.ny*r.y[i]+r.nz*r.z[i]-r.plane)>1e-6)
                throw new IllegalArgumentException("Non-planar "+name);
            r.x0=min(r.x0,r.x[i]);r.x1=max(r.x1,r.x[i]);
            r.z0=min(r.z0,r.z[i]);r.z1=max(r.z1,r.z[i]);
        }
        roads.add(r);
        insert(r.x0,r.z0,r.x1,r.z1,r,null);
        return r;
    }
    Road flat(String name,int deck,int material,double x0,double z0,double x1,double z1,double y){
        return road(name,deck,material,x0,y,z0,x0,y,z1,x1,y,z1,x1,y,z0);
    }
    private static void swap(double[] a,int i,int j){
        double t=a[i];a[i]=a[j];a[j]=t;
    }
    /** Per-simulation spatial traversal, stable in creation order for contact ties. */
    int query(double x,double z,double radius,Solid[] out){
        int count=0;
        if(++token==0){
            for(int i=0;i<solids.size();i++)solids.get(i).visited=0;
            token=1;
        }
        int ix=tile(x-radius),iz=tile(z-radius);
        int lastX=min(ix+N-1,tile(x+radius)),lastZ=min(iz+N-1,tile(z+radius));
        for(int i=ix;i<=lastX;i++)for(int j=iz;j<=lastZ;j++){
            Cell c=cell(i,j,false);
            if(c==null)continue;
            for(int k=0;k<c.boxes.size();k++){
                Solid o=c.boxes.get(k);
                if(o.visited==token)continue;
                o.visited=token;
                if(abs(o.x-x)>radius+o.ex || abs(o.z-z)>radius+o.ez)continue;
                if(count==out.length)throw new IllegalArgumentException("World query overflow near "+o.name);
                int n=count++;
                while(n>0 && out[n-1].id>o.id){out[n]=out[n-1];n--;}
                out[n]=o;
            }
        }
        return count;
    }
    boolean sample(double x,double z,double ceiling,Hit out){
        Cell cell=cell(tile(x),tile(z),false);
        if(cell==null)return false;
        double best=-Double.MAX_VALUE;
        Road found=null;
        scan:for(int k=0;k<cell.ground.size();k++){
            Road r=cell.ground.get(k);
            if(x<r.x0-1e-7 || z<r.z0-1e-7 || x>r.x1+1e-7 || z>r.z1+1e-7)continue;
            double y=(r.plane-r.nx*x-r.nz*z)/r.ny;
            if(y>ceiling+1e-8 || y<best-1e-8)continue;
            for(int i=0,j=r.x.length-1;i<r.x.length;j=i++){
                if((r.x[i]-r.x[j])*(z-r.z[j])-(r.z[i]-r.z[j])*(x-r.x[j])>1e-7)
                    continue scan;
            }
            found=r;
            best=y;
        }
        if(found==null)return false;
        out.y=best;out.nx=found.nx;out.ny=found.ny;out.nz=found.nz;
        out.deck=found.deck;out.material=found.material;out.id=found.id;
        return true;
    }
    private static final int WHITE=0xfff8f0ce, AMBER=0xffffb444;
    private void paint(double x0,double y0,double z0,double x1,double y1,double z1,double width,int color){
        Mark m=new Mark();
        m.x0=x0;m.y0=y0;m.z0=z0;m.x1=x1;m.y1=y1;m.z1=z1;
        m.width=width;m.color=color;
        marks.add(m);
    }
    private void bays(double x,double z,double width,double length,int color){
        for(int s:new int[]{-1,1}){
            paint(x-width/2,0,z+s*length/2,x+width/2,0,z+s*length/2,.18,color);
            paint(x+s*width/2,0,z-length/2,x+s*width/2,0,z+length/2,.18,color);
        }
    }
    private void ground(){
        // Partition rather than laying coplanar tarmac over dirt or painted areas.
        flat("Quay",0,ASPHALT,-235,-12,235,56,0);
        flat("Salt apron",0,ASPHALT,-235,56,34,66,0);
        flat("Wet test strip",0,DAMP,34,56,128,66,0);
        flat("Salt apron",0,ASPHALT,128,56,235,66,0);
        flat("Bays",0,ASPHALT,-235,66,235,83,0);
        flat("Scree",0,LOOSE,-195,83,-19,94,0);
        flat("Scree",0,LOOSE,19,83,195,94,0);
        flat("Market",0,ASPHALT,-19,83,19,94,0);
        for(int s:new int[]{-1,1})flat("Promenade",0,ASPHALT,s*195,83,s*235,94,0);
        flat("Promenade",0,ASPHALT,-235,94,235,112,0);
        flat("Sea walk",0,ASPHALT,-235,114.1,235,123,0);
        // Continuous raised lip on the sea side. No rigid wall until the far edge.
        road("Kerb up",0,CURB,-235,0,112,-235,.12,112.6,235,.12,112.6,235,0,112);
        flat("Kerb",0,CURB,-235,112.6,235,113.5,.12);
        road("Kerb down",0,CURB,-235,.12,113.5,-235,0,114.1,235,0,114.1,235,.12,113.5);
        flat("Freight",0,ASPHALT,-235,-236,235,-158,0).area=YARD;
        flat("Rain barrel",0,DAMP,-87,-158,-50,-142,0).area=YARD;
        flat("Depot",0,ASPHALT,-235,-158,-87,-142,0).area=YARD;
        flat("East Yards",0,ASPHALT,-50,-158,235,-142,0).area=YARD;
        flat("Freight",0,ASPHALT,-235,-142,235,-114,0).area=YARD;
        flat("Pier west",0,ASPHALT,-235,-114,137,-100,0).area=YARD;
        flat("Pier east",0,ASPHALT,159,-114,235,-100,0).area=YARD;
        flat("Freight",0,ASPHALT,-235,-100,235,-12,0).area=YARD;
        // A drive-over dock kicker. The outer flanks feather down to the bypass.
        // Four triangles per side keep wheel contact continuous approaching sideways.
        double[] zs={-114,-105,-100};
        double[] ys={0,1.3,0};
        for(int i=0;i<2;i++){
            double z=zs[i],zz=zs[i+1],y=ys[i],yy=ys[i+1];
            road("Kicker",0,ASPHALT,144,y,z,152,y,z,152,yy,zz,144,yy,zz).area=YARD;
            for(int s:new int[]{-1,1}){
                double inner=148+s*4,outer=148+s*11;
                double[] a={inner,y,z},b={outer,0,z},c={inner,yy,zz},d={outer,0,zz};
                // Diagonal through the raised corner avoids a false step at the lip.
                triangle("Kicker flank",0,ASPHALT,a,b,i==0?c:d).area=YARD;
                triangle("Kicker flank",0,ASPHALT,c,d,i==0?b:a).area=YARD;
                paint(inner,y,z,inner,yy,zz,.23,AMBER);
            }
        }
        for(int i=0;i<3;i++){
            double z=-113+2.4*i,y=1.3*(z+114)/9;
            for(int sign:new int[]{-1,1})
                paint(148+2*sign,y,z,148,y+1.3/9,z+1,.24,WHITE);
        }
    }
    private void proving(){
        ground();
        bays(0,0,6,11,AMBER);
        bays(-72,45,11,5,AMBER);
        bays(-7,27,11,5,AMBER);
        for(int i=-170;i<=190;i+=10){
            double w=(i+170)%50==0?3:1;
            paint(i,0,41,i,0,41-w,.18,WHITE);
            paint(i,0,49,i,0,49+w,.18,WHITE);
        }
        for(int i=0;i<6;i++){
            int x=-150+i*25,z=i%2==0?23:31;
            paint(x,0,z-3,x,0,z+3,.24,AMBER);
        }
        for(int x=-180;x<=180;x+=5)bays(x,74,4.8,8,WHITE);
    }
    static double bridgeY(double z){
        return ease((-z-60)/66)*7 + ease((-z-174)/62)*5;
    }
    /** Constant grade with quadratic easing for the first and last fifth. */
    static double ease(double f){
        if(f<=0)return 0;
        if(f>=1)return 1;
        if(f<.2)return f*f/.32;
        if(f>.8)return 1-(1-f)*(1-f)/.32;
        return (f-.1)/.8;
    }
    private void bridge(){
        double last=-60;
        for(int i=1;i<=44;i++){
            double next=last-4;
            double a=bridgeY(last),b=bridgeY(next);
            road("Sail Bridge",1,ASPHALT,-8,a,last,8,a,last,8,b,next,-8,b,next).area=YARD;
            if((i&1)==1)paint(0,a,last,0,b,next,.16,AMBER);
            for(int s:new int[]{-1,1}){
                paint(s*6.5,a,last,s*6.5,b,next,.18,WHITE);
                box("Sail rail",RAIL,s*7.9,(last+next)/2,0,.34,4,min(a,b)-.28,max(a,b)+.84);
                if(next>=-126 || last<=-174){
                    if(min(a,b)>.10)box("Sail abutment",WALL,s*7.9,(last+next)/2,0,.34,4,-.2,min(a,b));
                }
            }
            last=next;
        }
        box("Sail soffit",DECK,0,-150,0,16,48,6.24,6.88);
        for(double z:new double[]{-128,-140,-160,-172})for(int s:new int[]{-1,1})
            box("Sail pier",PILLAR,s*6.6,z,0,1.45,1.9,-.1,6.3);
        for(int s:new int[]{-1,1})
            box("Sail end",WALL,0,-150+s*25,0,16,2,-.2,6.78);
    }
    /** Swept cross-sections. Stations connect at exactly shared xyz vertices,
     * even where banking changes sign. From left to right the center seam lies
     * on the surveyed line. Inner and outer rails follow the two outside rims. */
    private void ribbon(String name,double[][] line,double half,double endYaw,int bank){
        double[][] prev=null;
        for(int i=0;i<line.length;i++){
            double[] a=line[max(0,i-1)],p=line[i],b=line[min(i+1,line.length-1)];
            double dx=b[0]-a[0],dz=b[2]-a[2],len=hypot(dx,dz);
            double east=-dz/len,south=dx/len;
            if(i==line.length-1){east=cos(endYaw);south=sin(endYaw);}
            // Left-hand second hairpin rises 6% toward the outside.
            double cross=bank>0 && p[0]>-79 && p[2]<-185
                    ? .06*min(1,(p[0]+79)/9):0;
            double[][] curr=new double[3][3];
            for(int j=0;j<3;j++){
                double side=(j-1)*half;
                curr[j]=new double[]{p[0]+side*east,p[1]+side*cross,p[2]+side*south};
            }
            if(prev!=null){
                for(int j=0;j<2;j++){
                    double[] l=prev[j],r=prev[j+1],u=curr[j],v=curr[j+1];
                    triangle(name,1,ASPHALT,l,r,v).area=HEIGHTS;
                    triangle(name,1,ASPHALT,l,v,u).area=HEIGHTS;
                    double[] f=prev[j*2],g=curr[j*2];
                    double ex=g[0]-f[0],ez=g[2]-f[2];
                    box(name+" rail",RAIL,(f[0]+g[0])/2,(f[2]+g[2])/2,
                        atan2(ex,-ez),.36,hypot(ex,ez)+.08,-.1,max(f[1],g[1])+.79);
                    double t=1.05/half;
                    paint(f[0]+(a[0]-f[0])*t,f[1]+(a[1]-f[1])*t,f[2]+(a[2]-f[2])*t,
                          g[0]+(p[0]-g[0])*t,g[1]+(p[1]-g[1])*t,g[2]+(p[2]-g[2])*t,.14,WHITE);
                }
                if((i&1)==1)paint(a[0],a[1],a[2],p[0],p[1],p[2],.18,AMBER);
            }
            prev=curr;
        }
    }
    private Road triangle(String name,int deck,int material,double[] a,double[] b,double[] c){
        return road(name,deck,material,a[0],a[1],a[2],b[0],b[1],b[2],c[0],c[1],c[2]);
    }
    private void seawall(){
        box("Promenade",RAIL,0,123,0,470,.48,-.30,1.05);
        box("North parapet",WALL,0,-345,0,470,.5,11.7,13.6);
        for(int s:new int[]{-1,1}){
            box("Breakwater",RAIL,s*235,11.5,0,.45,224,-.20,1.05);
            box("High park parapet",WALL,s*235,-240,0,.6,211,-.4,13.4);
            box("Sea wall",WALL,s*235,-117,0,.6,36,-.2,5);
            double[][] causeway=new Routes.Line(s*220,0,-100).grade(s*220,12,-236,true).points();
            ribbon(s<0?"Crow Head":"East Bluff",causeway,10,0,0);
        }
        // Real openings for the two coast roads, the switchback and Sail Bridge.
        double[] edge={-235,-230,-210,-160,-146,-37.5,-26.5,-8,8,210,230,235};
        for(int i=0;i<edge.length;i+=2){
            double w=edge[i+1]-edge[i];
            box("Beacon retaining wall",WALL,edge[i]+w/2,-236,0,w,.46,-.2,12.95);
        }
    }
    /** Architectural footprint dimensions are the collision dimensions. */
    private void block(String name,double x0,double z0,double x1,double z1,double h){
        double base=z1<=-236?12:0;
        box(name,BUILDING,(x0+x1)*.5,(z0+z1)*.5,0,x1-x0,z1-z0,base-.10,base+h);
    }
    private void sign(String text,double x,double y,double z,double yaw,int area){
        Sign s=new Sign();s.x=x;s.y=y;s.z=z;s.yaw=yaw;s.text=text;s.area=area;
        signs.add(s);
        box(text+" post",PILLAR,x,z,yaw,.18,.18,y-.08,y+2.55);
    }
    private void blocks(){
        // Corners set back for the long van. The two 7 m alleys are optional.
        for(int s:new int[]{-1,1}){
            block("Foundry",min(12*s,38.5*s),-35,max(12*s,38.5*s),-15,8);
            block("Lofts",min(45.5*s,65*s),-35,max(45.5*s,65*s),-15,11);
            block("Cold store",min(92*s,134*s),-39,max(92*s,134*s),-10,5);
            block("Market",min(162*s,204*s),-39,max(162*s,204*s),-11,7);
            block("Ferry",min(96*s,187*s),9,max(96*s,187*s),14,3.2);
            for(int along:new int[]{35,78,127,164}){
                box("Gantry",BUILDING,s*along,118,0,4,4,-.1,5);
            }
            // Beacon blocks. Link lanes x = +/-92 continue to the ridge road.
            block("Beacon steps",min(37*s,80*s),-305,max(37*s,80*s),-264,10);
            block("Tide House",min(105*s,193*s),-300,max(105*s,193*s),-265,7);
            block("Summit",min(24*s,177*s),-341,max(24*s,177*s),-332,11);
        }
        block("Cooper",12,-135,17,-66,4.5);
        block("Ice house",39,-136,68,-103,8);
        block("Lamp works",39,-99,68,-63,6);
        block("Lamp yard",90,-137,125,-64,5);
        block("Sail loft",169,-140,201,-65,8);
        block("Forge",90,-222,129,-160,9);
        block("Forge",167,-218,205,-156,10);
        block("Boathouse",19,-219,75,-169,6);
        block("Rock", -208,-135,-166,-64,6);
        block("Loading dock",-131,-132,-95,-63,3);
        block("Refuse",-90,-140,-86,-64,6);
        block("Warehouse",-65,-142,-15,-63,8);
        // Reverse pocket with a broad turning head at x=-148, z=-116.
        box("Dead end",WALL,-148,-133,0,36,.5,-.1,1.9);
        for(int x:new int[]{-160,-155,-150,-145,-140,-135})bays(x,-127,4.9,8,WHITE);

        // Alternating loading noses leave at least 10 m of asphalt between the pillars.
        block("Gate north",46,-167,52,-155,4.2);
        block("Gate south",32,-145,39,-142,2.6);
        box("Dock wall",WALL,42,-158,0,76,.6,-.1,2);
        box("Gate north post",PILLAR,50,-155,0,1.2,1,-.1,5);
        box("Gate south post",PILLAR,35,-145,0,1.2,1,-.1,4);
        // Tunnel ends remain clear of Express's turning radii.
        box("Rain Barrel",DECK,-68.5,-150,0,37,16,4.35,5.25);
        box("Tunnel south",WALL,-68.5,-142.4,0,37,.8,-.1,4.4);
        box("Tunnel north",WALL,-68.5,-157.6,0,37,.8,-.1,4.4);

        sign("SAIL",12,0,-62,PI,YARD);
        sign("DEPOT",66,0,-58,PI,YARD);
        sign("EXPRESS",-40,0,-160,PI/2,YARD);
        sign("BENDS",-92,0,-158,PI/2,YARD);
        sign("QUAY",10,12,-240,0,HEIGHTS);
        sign("BEACON",-12,12,-241,PI,HEIGHTS);
        sign("PIER",135,0,-118,0,YARD);
        sign("GARAGE",12,0,13,0,QUAY);
        sign("PORT",-197,0,86,PI/2,QUAY);
    }
    /** Center dashes stop short of junctions. The narrower service lanes,
     * apron and tower plaza remain unmarked. Ramps have their own stripes. */
    private void streets(){
        for(double[][] line:Routes.streets()){
            if(line==Routes.TOWER)continue;
            for(int i=2;i<line.length-1;i++){
                double[] a=line[i-1],b=line[i];
                double x=(a[0]+b[0])*.5,z=(a[2]+b[2])*.5;
                if(a[1]!=b[1] || (a[1]!=0&&a[1]!=12))continue;
                if(abs(x)<1&&z>0 || abs(x)==42&&z<0&&z>-50)continue;
                double dx=(b[0]-a[0])*.25,dz=(b[2]-a[2])*.25;
                paint(x-dx,a[1],z-dz,x+dx,a[1],z+dz,.16,AMBER);
            }
        }
    }
    private void city(){
        proving();
        streets();
        bridge();
        ribbon("Switchback",Routes.BENDS,7,0,1);
        ribbon("Express",new Routes.Line(-32,0,-164).grade(-32,12,-236,true).points(),5.5,0,0);
        seawall();
        flat("Beacon Hill",1,ASPHALT,-235,-345,235,-236,12).area=HEIGHTS;
        blocks();
        tower=box("Tower",BUILDING,0,-282,0,14,14,11.8,26);
    }
}
