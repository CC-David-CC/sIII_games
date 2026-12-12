package com.ksu.phonegames.game42;

import java.util.ArrayList;
import static java.lang.Math.*;

/** Survey lines for navigation and traffic. No projection or constraint on player motion.
 * Each row contains x,y,z in metres. The middle of a turn follows a circular arc. */
final class Routes {
    private Routes(){}
    static final class Line {
        private double x,y,z;
        private final ArrayList<double[]> list=new ArrayList<>();
        Line(double x,double y,double z){point(x,y,z);}
        Line point(double x,double y,double z){
            this.x=x;this.y=y;this.z=z;
            list.add(new double[]{x,y,z});
            return this;
        }
        Line to(double x1,double z1){return grade(x1,y,z1,false);}
        Line grade(double x1,double y1,double z1,boolean ease){
            double x0=x,y0=y,z0=z;
            int n=(int)ceil(hypot(x1-x,z1-z)/(ease?4:8));
            for(int i=1;i<=n;i++){
                double f=i/(double)n;
                point(x0+(x1-x0)*f,y0+(y1-y0)*(ease?World.ease(f):f),z0+(z1-z0)*f);
            }
            return this;
        }
        Line arc(double cx,double cz,double degrees){
            double dx=x-cx,dz=z-cz;
            int n=(int)ceil(abs(degrees)/15);
            for(int i=1;i<=n;i++){
                double a=toRadians(degrees*i/n);
                point(cx+dx*cos(a)-dz*sin(a),y,cz+dx*sin(a)+dz*cos(a));
            }
            return this;
        }
        Line follow(double[][] line){
            for(int i=1;i<line.length;i++)point(line[i][0],line[i][1],line[i][2]);
            return this;
        }
        double[][] points(){return list.toArray(new double[list.size()][]);}
    }
    static final double[][] HIGH=new Line(0,0,0).to(0,-60)
        .grade(0,7,-126,true).to(0,-174).grade(0,12,-236,true).to(0,-250).points();

    // Physical centerline of the climb. Shared cross-section stations also drive the mesh.
    static final double[][] BENDS=new Line(-100,0,-150)
        .grade(-169,4,-150,true).arc(-169,-168,180)
        .grade(-79,8.5,-186,true).arc(-79,-204,-180)
        .grade(-139,12,-222,true).arc(-139,-236,90).points();

    static final double[][] LOW=new Line(0,0,0).to(0,-36)
        .arc(14,-36,90).to(64,-50).arc(64,-64,-90)
        .to(78,-136).arc(64,-136,-90)
        .to(-100,-150).follow(BENDS).arc(-139,-236,90)
        .to(0,-250).points();

    static final double[][] TOWER=new Line(0,12,-250)
        .arc(-12,-250,-90).arc(-12,-274,90)
        .to(-24,-288).arc(0,-288,180)
        .to(24,-274).arc(12,-274,90).arc(12,-250,-90).points();

    static final double[][] EXPRESS=new Line(0,0,0).to(0,-36)
        .arc(14,-36,90).arc(14,-64,-90).to(28,-136).arc(14,-136,-90)
        .to(-18,-150).arc(-18,-164,90).grade(-32,12,-236,true)
        .arc(-18,-236,90).to(0,-250).points();

    static final double[][] SCENIC=new Line(0,0,0).to(0,77)
        .arc(28,77,-90).to(178,105).arc(178,63,-90)
        .to(220,-100).grade(220,12,-236,true)
        .arc(206,-236,-90).to(0,-250).points();

    /** First centerline and last centerline point coincide on a loop. */
    static double[][] shift(double[][] line,double distance,boolean reverse){
        int n=line.length;
        boolean loop=hypot(line[0][0]-line[n-1][0],line[0][2]-line[n-1][2])<.001;
        double[][] out=new double[n][3];
        for(int i=0;i<n;i++){
            double[] a=line[i>0?i-1:loop?n-2:0],b=line[i+1<n?i+1:loop?1:n-1];
            double dx=b[0]-a[0],dz=b[2]-a[2];
            double scale=(reverse?-distance:distance)/hypot(dx,dz);
            double[] p=out[reverse?n-1-i:i];
            p[0]=line[i][0]-scale*dz;p[1]=line[i][1];p[2]=line[i][2]+scale*dx;
        }
        return out;
    }

    static final double[][] FIGURE8_CENTER=new Line(0,World.bridgeY(-64),-64)
        .grade(0,7,-126,true).to(0,-174).grade(0,12,-236,true)
        .arc(-14,-236,-90).to(-18,-250).arc(-18,-236,-90)
        .grade(-32,0,-164,true).arc(-18,-164,-90)
        .to(64,-150).arc(64,-136,90).to(78,-64).arc(64,-64,90)
        .to(14,-50).arc(14,-64,90).points();
    static {
        for(double[] p:FIGURE8_CENTER)if(abs(p[0])<1e-6 && p[2]<=-64)p[1]=World.bridgeY(p[2]);
    }
    static final double[][] FIGURE8=shift(FIGURE8_CENTER,2.2,false);

    static final double[][] CITY=new Line(0,0,0).to(-64,0)
        .arc(-64,-14,90).to(-78,-36).arc(-64,-36,90)
        .to(64,-50).arc(64,-36,90).to(78,-14)
        .arc(64,-14,90).to(0,0).points();

    static final double[][] COAST=new Line(0,0,105).to(-178,105)
        .arc(-178,63,90).to(-220,-100).grade(-220,12,-236,true)
        .to(-220,-278).arc(-178,-278,90).to(178,-320)
        .arc(178,-278,90).to(220,-236).grade(220,0,-100,true)
        .to(220,63).arc(178,63,90).to(0,105).points();

    static final double[][] APRON=new Line(-170,0,45).to(180,45).points();
    static final double[][] SLALOM=new Line(-175,0,27).to(-150,23).to(-125,31)
        .to(-100,23).to(-75,31).to(-50,23).to(-25,31).to(-10,27).points();

    static final double[][] ALLEY=new Line(58,0,-50).arc(58,-34,-90)
        .to(42,-16).arc(26,-16,90).to(0,0).points();

    static final double[][] JUMP=new Line(148,0,-150).to(148,-114)
        .grade(148,1.3,-105,false).grade(148,0,-100,false)
        .to(148,0).points();

    /** Undirected street links. Endpoints are junctions or dead ends.
     * Keep grade-separated crossings inside a link. The apron is open space. */
    static ArrayList<double[][]> streets(){
        ArrayList<double[][]> links=new ArrayList<>();
        across(links,0,0,-220,-148,-78,-42,0,42,78,148,220);
        across(links,0,-50,-220,-148,-78,-42,0,28,42,78,148,220);
        across(links,0,-150,-100,-32,28,78,148);
        across(links,12,-250,-220,-153,-92,-32,0,92,220);
        across(links,12,-320,-92,92);
        for(int s:new int[]{-1,1}){
            along(links,s*42,0,0,-50);
            along(links,s*78,0,0,-50,s>0?-150:-130);
            along(links,s*148,0,0,-50);
            along(links,s*92,12,-250,-320);
            along(links,s*220,0,0,-50);
            links.add(new Line(0,0,105).to(s*178,105).arc(s*178,63,-90*s).to(s*220,0).points());
            links.add(new Line(s*220,0,-50).to(s*220,-100)
                .grade(s*220,12,-236,true).to(s*220,-250).points());
            links.add(new Line(s*220,12,-250).to(s*220,-278)
                .arc(s*178,-278,-90*s).to(s*92,-320).points());
        }
        along(links,-148,0,-50,-116);
        along(links,28,0,-50,-150);
        along(links,0,0,105,0,-50);
        links.add(new Line(0,0,-50).to(0,-60).grade(0,7,-126,true)
            .to(0,-174).grade(0,12,-236,true).to(0,-250).points());
        links.add(new Line(148,0,-150).to(148,-114).grade(148,1.3,-105,false)
            .grade(148,0,-100,false).to(148,-50).points());
        links.add(new Line(-32,0,-150).to(-32,-164)
            .grade(-32,12,-236,true).to(-32,-250).points());
        links.add(new Line(-100,0,-150).follow(BENDS).to(-153,-250).points());
        links.add(TOWER);
        return links;
    }
    private static void along(ArrayList<double[][]> links,int x,int y,int... z){
        for(int i=1;i<z.length;i++)links.add(new Line(x,y,z[i-1]).to(x,z[i]).points());
    }
    private static void across(ArrayList<double[][]> links,int y,int z,int... x){
        for(int i=1;i<x.length;i++)links.add(new Line(x[i-1],y,z).to(x[i],z).points());
    }
}
