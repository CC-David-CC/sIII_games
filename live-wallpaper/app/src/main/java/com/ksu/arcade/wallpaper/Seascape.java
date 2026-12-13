package com.ksu.arcade.wallpaper;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.GLUtils;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

import static android.opengl.GLES20.*;

/** One opaque background and a batch of premultiplied, layered sprites. */
final class Seascape {
    private static final int STRIDE = 8;
    private final FloatBuffer batch = ByteBuffer.allocateDirect(512 * 6 * STRIDE * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer();
    private final int program, projection, background, sprites, screenWidth;
    private float uSize, vSize;

    private static int shader(int type, String source) {
        int index = glCreateShader(type);
        glShaderSource(index, source);
        glCompileShader(index);
        int[] ok = new int[1];
        glGetShaderiv(index, GL_COMPILE_STATUS, ok, 0);
        if (ok[0] != GL_TRUE) throw new IllegalStateException(glGetShaderInfoLog(index));
        return index;
    }

    private static int load(Resources res, int id) {
        int[] names = new int[1];
        glGenTextures(1, names, 0);
        glBindTexture(GL_TEXTURE_2D, names[0]);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        Bitmap b = BitmapFactory.decodeResource(res, id);
        GLUtils.texImage2D(GL_TEXTURE_2D, 0, b, 0);
        b.recycle();
        return names[0];
    }

    Seascape(Resources res) {
        screenWidth = res.getDisplayMetrics().widthPixels;
        program = glCreateProgram();
        int v = shader(GL_VERTEX_SHADER,
            "attribute vec4 xyuv; attribute vec4 tint; uniform vec4 map;" +
            "varying mediump vec2 uv; varying lowp vec4 color;" +
            "void main(){ gl_Position=vec4(xyuv.xy*map.xy+map.zw,0.,1.);" +
            "uv=xyuv.zw; color=tint; }");
        int f = shader(GL_FRAGMENT_SHADER,
            "precision mediump float; uniform sampler2D image;" +
            "varying mediump vec2 uv; varying lowp vec4 color;" +
            "void main(){ gl_FragColor=texture2D(image,uv)*color; }");
        glAttachShader(program,v);
        glAttachShader(program,f);
        glBindAttribLocation(program,0,"xyuv");
        glBindAttribLocation(program,1,"tint");
        glLinkProgram(program);
        glDeleteShader(v);
        glDeleteShader(f);
        int[] linked = new int[1];
        glGetProgramiv(program, GL_LINK_STATUS, linked, 0);
        if (linked[0] != GL_TRUE) throw new IllegalStateException(glGetProgramInfoLog(program));
        glUseProgram(program);
        projection = glGetUniformLocation(program,"map");
        glUniform1i(glGetUniformLocation(program,"image"),0);
        background = load(res, R.drawable.backdrop);
        sprites = load(res, R.drawable.sprites);
        glEnableVertexAttribArray(0);
        glEnableVertexAttribArray(1);
        glBlendFunc(GL_ONE,GL_ONE_MINUS_SRC_ALPHA);
        if (glGetError() != GL_NO_ERROR) throw new IllegalStateException("Could not load harbor art");
    }

    private void flush(int texture) {
        int n = batch.position() / STRIDE;
        batch.position(0);
        glVertexAttribPointer(0,4,GL_FLOAT,false,STRIDE*4,batch);
        batch.position(4);
        glVertexAttribPointer(1,4,GL_FLOAT,false,STRIDE*4,batch);
        glBindTexture(GL_TEXTURE_2D,texture);
        glDrawArrays(GL_TRIANGLES,0,n);
        batch.clear();
    }

    private void vertex(float x,float y,float u,float v,float r,float g,float b,float alpha) {
        batch.put(x).put(y).put(u).put(v).put(r).put(g).put(b).put(alpha);
    }

    // Affine quad, with independent vectors for the top and left edges.
    private void quad(int sx,int sy,int sw,int sh, float x,float y,float dx,float dy,
                      float lx,float ly, int rgb,float alpha) {
        float u=sx*uSize,v=sy*vSize,u1=(sx+sw)*uSize,v1=(sy+sh)*vSize;
        float r=(rgb>>16&255)*alpha/255, g=(rgb>>8&255)*alpha/255, b=(rgb&255)*alpha/255;
        vertex(x,y,u,v,r,g,b,alpha);
        vertex(x+dx,y+dy,u1,v,r,g,b,alpha);
        vertex(x+lx,y+ly,u,v1,r,g,b,alpha);
        vertex(x+lx,y+ly,u,v1,r,g,b,alpha);
        vertex(x+dx,y+dy,u1,v,r,g,b,alpha);
        vertex(x+dx+lx,y+dy+ly,u1,v1,r,g,b,alpha);
    }

    private void image(int sx,int sy,int sw,int sh,float x,float y,float w,float h,float alpha) {
        quad(sx,sy,sw,sh,x,y,w,0,0,h,0xffffff,alpha);
    }

    private void ripple(float x,float y,float w,float h,int rgb,float alpha) {
        quad(610,567,64,10,x-w*.5f,y-h*.5f,w,0,0,h,rgb,alpha);
    }

    private static float sin(double x) { return (float)Math.sin(x); }
    private static float loop(double x,double length) { return (float)(x-length*Math.floor(x/length)); }

    private void clouds(double t, float slide) {
        for(int i=0;i<10;i++) {
            int kind=i%4;
            float w=210+((i*171)%255);
            float x=loop(t*(1.6+i%4*.94)+i*583+446,1540)-590-slide*(.1f+.08f*kind);
            float y=kind==2?135:kind==0?273:kind==1?349:402;
            image((kind%2)*512,272+(kind/2)*128,500,120,
                x,y+(i*41%49)-21,w,w*(kind%2==0?.225f:.137f),kind==2?.56f:.78f);
        }
    }

    private void flock(double t, float slide) {
        for (int i=0;i<5;i++) {
            float x=loop(t*16+426,1240)-200+Math.abs(i-2)*-34-slide*.4f;
            float y=447+sin(t*.69+i*.36)*10+i*10-20;
            float flap=sin(t*5.1+i*2.4);
            float w=18+(i*17%9);
            image(705,flap>0?567:588,42,17,x,y,w,4+Math.abs(flap)*7,.9f);
        }
    }

    private void beacon(double t, float slide) {
        float x=540-slide;
        double phase=(t-2.6)*Math.PI/7;
        float side=-(float)Math.cos(phase), depth=sin(phase);
        float size=96+68*depth;
        float brightness=.79f+.18f*depth;
        quad(0,732,740,200,x,454-size,730*side,114*depth-44,0,2*size,0xfffbe0,brightness);
        float flash=(float)Math.pow(Math.max(0,depth),12);
        float radius=56+flash*60;
        image(368,540,180,180,x-radius,454-radius,2*radius,2*radius,.92f);
    }

    private void water(double t,float slide) {
        for(int i=0;i<195;i++){
            float f=(i*113%197)/197f;
            float x=loop(i*272.17+3*sin(t*.72+i),915)-95-slide;
            float y=570+610*f*f+(2+f*3)*sin(t*.8+i*6.7);
            float w=7+((i*71)%45)*(f+.42f);
            float brightness=.077f+.065f*sin(i*69+t*.83);
            ripple(x,y,w,1.6f+2*f,0x96dfef,brightness);
        }
        for(int i=0;i<105;i++) {
            boolean sun=i%3!=0;
            float u=(i*23%107)/107f;
            float x=(sun?160:540)-slide + sin(i*27.6)*(sun?40+53*u:14+u*38)+sin(i*13.7+t)*6;
            float y=(sun?558:614)+u*u*(sun?175:120)+sin(t*1.6+i)*2;
            float light=.5f+.5f*sin(t*(1.48+(i%7)*.22)+i*661);
            ripple(x,y,6+(sun?34:18)*light,1.4f+2*light,0xffdd8a,(1-u)*light*.9f);
        }
    }

    private void boat(double t,boolean sail,float slide) {
        float w=sail?89:73;
        float h=sail?w*180/144:w*90/156;
        float x=(sail?loop(573+11*t,1070)-152:900-loop(632+16*t,1080))-slide;
        float y=(sail?877:701)+sin(t*1.49+(sail?0:3))*(sail?3:1.6f);
        float slope=sin(t*1.38+(sail?0:2))*(sail?.05f:.027f);
        for(int i=0;i<16;i++) {
            float u=i/16f;
            float px=x+(sail?-1:1)*(w*.32f+u*95);
            ripple(px,y+sin(i*43+t*2)*3,23+16*u,2.7f,0xe7eeee,(.24f+.1f*sin(i+t*3))*(1-u));
        }
        ripple(x,y,w+6,8,0x0b0c23,.76f);
        for(int i=0;i<20;i++){
            float f=i/20f;
            float px=x+sin(i*58+t)*(w*.2f+f*9);
            ripple(px,y+5+f*h*.72f+sin(t*2+i),8+21*(1-f),2.8f,
                i%3==0?0x090e2a:0xff9750,.28f*(1-f));
        }
        float top=h*(sail?165f/180:79f/90);
        quad(sail?0:180,540,sail?144:156,sail?180:90,
            x-w/2+top*slope,y-top-w*slope/2,w,w*slope,-h*slope,h,0xffffff,1);
    }

    void draw(int w,int h,float offset,double t) {
        if(w<=0 || h<=0)return;
        int window=Math.min(screenWidth,w);
        float scale=Math.max(window/720f,h/1280f);
        float left=(w-window)*offset+(window-720*scale)*.5f;
        float top=(h-1280*scale)*.5f;
        float slide=(Math.min(1,offset*3)-.5f)*44;
        glViewport(0,0,w,h);
        glUniform4f(projection,2*scale/w,-2*scale/h,2*left/w-1,1-2*top/h);
        glDisable(GL_BLEND);
        if(window<w) {
            glClearColor(.04f,.09f,.18f,1);
            glClear(GL_COLOR_BUFFER_BIT);
        }
        uSize=1f/900; vSize=1f/1280;
        image(0,0,900,1280,-90-slide,0,900,1280,1);
        flush(background);
        uSize=vSize=1f/1024;
        glEnable(GL_BLEND);
        for(int i=0;i<13;i++){
            float x=i*131%793-20-slide,y=35+(i*197)%267;
            float k=.5f+.5f*sin(i+t*1.2);
            image(613,609,58,58,x-8,y-8,16,16,.18f+.68f*k);
        }
        clouds(t,slide);
        water(t,slide);
        image(0,0,900,270,-90-slide,350,900,270,1);
        beacon(t,slide);
        flock(t,slide);
        boat(t,false,slide);
        boat(t,true,slide);
        flush(sprites);
    }
}
