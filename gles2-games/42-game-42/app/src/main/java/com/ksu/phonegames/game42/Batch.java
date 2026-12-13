package com.ksu.phonegames.game42;

import static java.lang.Math.*;

/** Indexed geometry. Vertex colors are packed RGBA little endian. Same indices feed depth and edge passes. */
final class Batch {
    final java.nio.ByteBuffer vertices;
    final java.nio.ShortBuffer faces,lines;
    int nv,nf,nl,objects;
    boolean detail;
    void signFace(boolean lettering){
        surfaceAlpha=lettering?0xc8000000:0xff000000;
    }
    private int surfaceAlpha=0xff000000;
    float xMin=Float.MAX_VALUE,zMin=Float.MAX_VALUE,xMax=-Float.MAX_VALUE,zMax=-Float.MAX_VALUE;
    boolean visible(float[] m){
        for(int i=-1;i<=1;i+=2){
            float a=m[3]+i*m[0],b=m[7]+i*m[4],c=m[11]+i*m[8];
            if((a>0?xMax:xMin)*a+(b>0?55:-4)*b+(c>0?zMax:zMin)*c+m[15]+i*m[12]<0)return false;
        }
        return true;
    }
    double x0,y0,z0,cs=1,sn,cp=1,sp,cr=1,sr;
    final double[] X=new double[8],Y=new double[8],Z=new double[8];
    private final int[] packed;
    private final java.nio.IntBuffer upload;
    private final short[] triangles,edges;
    Batch(int maxVertices){this(maxVertices,false);}
    Batch(int maxVertices,boolean streaming){
        packed=streaming?new int[maxVertices*4]:null;
        triangles=streaming?new short[maxVertices*2]:null;
        edges=streaming?new short[maxVertices*4]:null;
        vertices=buffer(maxVertices*16);
        upload=streaming?vertices.asIntBuffer():null;
        faces=buffer(maxVertices*4).asShortBuffer();
        lines=buffer(maxVertices*8).asShortBuffer();
    }
    static java.nio.ByteBuffer buffer(int n){
        return java.nio.ByteBuffer.allocateDirect(n).order(java.nio.ByteOrder.nativeOrder());
    }
    void publish(boolean wire){
        if(upload==null)return;
        upload.position(0);upload.put(packed,0,nv*4);
        if(wire){lines.position(0);lines.put(edges,0,nl);}
        else{faces.position(0);faces.put(triangles,0,nf);}
    }
    void clear(){nv=nf=nl=objects=0;vertices.clear();faces.clear();lines.clear();}
    void frame(double x,double y,double z,double yaw,double pitch,double roll){
        x0=x;y0=y;z0=z;cs=cos(yaw);sn=sin(yaw);cp=cos(pitch);sp=sin(pitch);cr=cos(roll);sr=sin(roll);
    }
    void corner(int i,double r,double y,double f){
        double u=r*cr+y*sr, v=y*cr-r*sr, w=f*cp-v*sp;
        X[i]=x0+u*cs+w*sn;Y[i]=y0+v*cp+f*sp;Z[i]=z0+u*sn-w*cs;
    }
    void vertex(double x,double y,double z,int color){
        if(packed!=null){
            int offset=nv++*4;
            packed[offset]=Float.floatToRawIntBits((float)x);
            packed[offset+1]=Float.floatToRawIntBits((float)y);
            packed[offset+2]=Float.floatToRawIntBits((float)z);
            packed[offset+3]=0xff000000|((color&255)<<16)|(color&65280)|((color>>16)&255);
            return;
        }
        xMin=min(xMin,(float)x);zMin=min(zMin,(float)z);
        xMax=max(xMax,(float)x);zMax=max(zMax,(float)z);
        vertices.putFloat((float)x).putFloat((float)y).putFloat((float)z);
        vertices.putInt(surfaceAlpha|((color&255)<<16)|(color&65280)|((color>>16)&255));
        nv++;
    }
    void put(int i,int color){vertex(X[i],Y[i],Z[i],color);}
    void tri(int a,int b,int c){
        if(triangles!=null){triangles[nf++]=(short)a;triangles[nf++]=(short)b;triangles[nf++]=(short)c;return;}
        faces.put((short)a).put((short)b).put((short)c);nf+=3;
    }
    void edge(int a,int b){
        if(edges!=null){edges[nl++]=(short)a;edges[nl++]=(short)b;return;}
        lines.put((short)a).put((short)b);nl+=2;}
    void line(double x,double y,double z,double a,double b,double c,int rgb){
        vertex(x,y,z,rgb);vertex(a,b,c,rgb);edge(nv-2,nv-1);
    }
    void endQuad(){
        int n=nv-4;
        tri(n,n+1,n+2);tri(n,n+2,n+3);
        edge(n,n+1);edge(n+1,n+2);edge(n+2,n+3);edge(n+3,n);
    }
    void quad(int a,int b,int c,int d,int rgb){put(a,rgb);put(b,rgb);put(c,rgb);put(d,rgb);endQuad();}
    static int shade(int c,int k){
        return (((c&0xff00ff)*k>>>8)&0xff00ff)|(((c&0xff00)*k>>8)&0xff00);
    }
    void box(double x,double y,double f,double w,double h,double l,int c){
        for(int i=0;i<8;i++)corner(i,x+((i&1)-.5)*w,y+(((i>>1)&1)-.5)*h,f+((i>>2)-.5)*l);
        block(c);
    }
    void taper(double lower,double upper,double w,double l,double f,double w2,double l2,double f2,int color){
        for(int i=0;i<8;i++){
            boolean top=(i&2)!=0;
            corner(i,((i&1)-.5)*(top?w2:w),top?upper:lower,(top?f2:f)+((i>>2)-.5)*(top?l2:l));
        }
        block(color);
    }
    void panel(double x,double y,double f,double w,double h,int color){
        corner(0,x-w*.5,y-h*.5,f);corner(1,x+w*.5,y-h*.5,f);
        corner(2,x+w*.5,y+h*.5,f);corner(3,x-w*.5,y+h*.5,f);
        quad(0,1,2,3,color);
    }
    void block(int c){block(c,0);}
    void building(World.Solid s,int paint){
        frame(s.x,s.bottom,s.z,s.yaw,0,0);
        for(int i=0;i<8;i++)corner(i,((i&1)-.5)*s.width,((i>>1)&1)*(s.top-s.bottom),(i/4-.5)*s.length);
        // The wall pattern repeats every four storeys. Store the top phase in
        // quarter metres, leaving 0 for asphalt and 255 for plain surfaces.
        block(paint,1+(int)round(4*s.top)%48);
    }
    private void block(int c,int wall){
        quad(2,3,7,6,c);
        if(wall!=0)surfaceAlpha=wall<<24;
        quad(0,1,3,2,shade(c,202));quad(4,5,7,6,shade(c,182));
        if(wall!=0)surfaceAlpha=(128+wall)<<24;
        quad(1,5,7,3,shade(c,158));quad(0,4,6,2,shade(c,226));
        surfaceAlpha=0xff000000;
        quad(0,1,5,4,shade(c,106));objects++;
    }
    void wheel(double r,double spin,int steps){
        for(int i=0;i<steps;i++){
            for(int j=0;j<2;j++){
                double a=(i+j)*2*PI/steps+spin;
                for(int k=0;k<2;k++){
                    corner(2*j+k,(k-.5)*.22,sin(a)*r,cos(a)*r);
                    corner(4+2*j+k,(k-.5)*.22,0,0);
                }
            }
            quad(0,1,3,2,0x172330);
            quad(4,0,2,6,i==0?0xc1d0cc:0x293746);
            quad(5,1,3,7,i==0?0xc1d0cc:0x293746);
        }
    }
    void stripe(double x,double y,double z,double u,double v,double w,double width,int color){
        double scale=.5*width/max(.001,hypot(u-x,w-z)),rx=(w-z)*scale,rz=(x-u)*scale;
        vertex(x+rx,y,z+rz,color);vertex(x-rx,y,z-rz,color);vertex(u-rx,v,w-rz,color);vertex(u+rx,v,w+rz,color);
        endQuad();
    }
    void road(World.Road r){
        int n=nv;
        surfaceAlpha=0;
        int c=r.material==World.LOOSE?0xb09b7f:r.material==World.DAMP?0x536f82:r.material==World.CURB?0xe2c6a3:0x62707c;
        for(int i=0;i<r.x.length;i++){
            vertex(r.x[i],r.y[i],r.z[i],c);
            if(i>1)tri(n,n+i-1,n+i);
            if(i>0)edge(n+i-1,n+i);
        }
        edge(nv-1,n);objects++;surfaceAlpha=0xff000000;
    }
    void solid(World.Solid s){
        frame(s.x,s.bottom,s.z,s.yaw,0,0);
        int c=s.kind==World.PILLAR?0xe88958:s.kind==World.RAIL?0xf3cc84:s.kind==World.DECK?0xaf5548:s.kind==World.BUILDING?0x94a2a9:0x8896a3;
        box(0,.5*(s.top-s.bottom),0,s.width,s.top-s.bottom,s.length,c);
    }
}
