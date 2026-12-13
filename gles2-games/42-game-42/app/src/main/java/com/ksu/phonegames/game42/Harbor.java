package com.ksu.phonegames.game42;

import static java.lang.Math.*;

/** The city is split into fixed grid batches. Each has a conservative world-space bound. */
final class Harbor {
    static final int STEEL=0xe25436, IVORY=0xffefc9;
    static void gate(Batch b,Race r,boolean volume){
        Race.Gate g=r.next();
        if(g==null){
            if(!r.parking)return;
            b.frame(r.bx,.055,r.bz,0,0,0);
            for(int i=-1;i<=1;i+=2){
                b.box(i*r.hw,0,0,.145,.018,2*r.hl,0x56ffca);
                b.box(0,0,i*r.hl,2*r.hw,.018,.145,0x56ffca);
            }
            return;
        }
        b.frame(g.x,g.y,g.z,atan2(g.dx,-g.dz),0,0);
        if(volume){b.box(0,0,0,2*g.half,3.6,.035,0xe4ff65);return;}
        for(int i=-1;i<=1;i+=2){
            b.box(i*g.half,1.61,0,.118,3.34,.117,0x6bffbe);
            b.panel(i*(g.half-.5),2.97,0,.96,.48,0xffbe32);
            b.panel(i*(g.half-.5),2.97,-.02,.35,.48,0x064f51);
            for(int j=0;j<4;j++)b.box(i*(j+.5)*.48,.079,-j*.41,.49,.026,.4,0x67ffbd);
        }
    }
    static boolean hasWindows(World.Solid s){
        return s.kind==World.BUILDING&&!s.name.equals("Tower")&&!s.name.equals("Gantry");
    }
    static void shell(Batch b,World.Solid s){
        if(hasWindows(s))b.building(s,paint(s));
        else {
            b.frame(s.x,s.bottom,s.z,s.yaw,0,0);
            b.box(0,.5*(s.top-s.bottom),0,s.width,s.top-s.bottom,s.length,paint(s));
        }
    }

    // One filtered lookup per fragment. R is the old asphalt grain. The
    // three remaining channels are independent window, trim and lamp masks.
    static java.nio.ByteBuffer materials(){
        java.nio.ByteBuffer tile=Batch.buffer(128*128*4);
        java.util.Random seed=new java.util.Random(42);
        for(int y=0;y<128;y++)for(int x=0;x<128;x++){
            int joint=x==0||y==0?23:x==1||y==1?-10:0;
            int tracks=x>=12&&x<=19||x>=44&&x<=51||x>=76&&x<=83?9:0;
            tile.put((byte)(111+seed.nextInt(43)-joint-tracks));
            int u=x%32,v=y%32;
            boolean trim=u<2;
            boolean window=!trim&&v>=9&&v<=22;
            boolean lamp=window&&(x/32+3*(y/32))%4==0&&u>=9&&u<=18&&v>=10&&v<=21;
            tile.put((byte)(window&&!lamp?255:0));
            tile.put((byte)(trim?255:0));
            tile.put((byte)(lamp?255:0));
        }
        tile.position(0);
        return tile;
    }
    static void detail(Batch b,World.Solid s){
        b.frame(s.x,s.top,s.z,s.yaw,0,0);
        if(s.kind==World.BUILDING&&s.yaw==0){
            double floor=s.bottom<5?0:12;
            double x=s.x-s.width*.5,z=s.z-s.length*.5,h=s.top-floor;
            double dx=-h*.42,dz=h*.28;
            for(int edge=0;edge<2;edge++){
                double a=x+(edge==0?s.width:0),v=z+s.length;
                double start=z+(edge==0?s.length:0);
                b.vertex(x,floor+.012,start,0x384456);b.vertex(a,floor+.012,v,0x384456);
                b.vertex(a+dx,floor+.012,v+dz,0x4a596d);b.vertex(x+dx,floor+.012,start+dz,0x4a596d);
                b.endQuad();
            }
        }
        if(s.name.equals("Tower")){
            for(int j=0;j<12;j++){
                double a=j*PI/6;
                double x=7.7*cos(a),z=7.7*sin(a);
                b.frame(s.x+x,s.top,s.z+z,-a,0,0);
                b.box(0,5,0,.46,10,.46,STEEL);
                b.box(0,10,0,.67,.6,4.24,STEEL);
                b.box(0,14,0,.67,7.9,4.24,IVORY);
                b.box(0,15.6,0,.74,1.3,4.26,0x2d93ab);
                b.box(0,18,0,.82,.4,4.3,STEEL);
                b.frame(s.x,s.top,s.z,0,0,0);
                b.corner(0,x,18,z);b.corner(1,7.7*cos(a+PI/6),18,7.7*sin(a+PI/6));
                b.corner(2,0,21,0);b.quad(0,1,2,2,j<6?STEEL:0xaa4038);
            }
            b.box(0,22,0,.28,5,.28,IVORY);
        }else if(s.name.equals("Gantry")){
            b.box(0,5,0,1.7,10,1.7,STEEL);
            b.box(0,10,0,3.1,2.1,3.3,IVORY);
            b.box(0,10.35,0,3.23,.76,3.42,0x24485d);
            b.box(0,12,-4,1.24,1,20,STEEL);
            b.box(0,8,-12,.1,7,.1,0x173a53);
            b.box(0,4.5,-12,.78,.63,.7,0xfdb33d);
        }else if(s.kind==World.BUILDING){
            double w=s.width,l=s.length,h=s.top-s.bottom;
            b.box(0,.19,0,w,.38,l,IVORY);
            b.box(w*.18,.79,0,min(9,w*.43),1.1,min(6,l*.48),0x759495);
            for(int i=-1;i<=1;i+=2){
                // Painted ground-floor lintels and a different canopy per district.
                if(h>4){
                    int stripe=s.z<-236?0x2a777d:s.z<-46?STEEL:0x187580;
                    b.box(0,-h+2.75,i*(l*.5+.16),w*.96,.44,.46,stripe);
                    b.box(0,-h+3.03,i*(l*.5+.19),w*.96,.12,.56,IVORY);
                }
            }
        }else if(s.name.equals("Sail rail")){
            double rise=3+10*sin(PI*(-s.z-60)/176);
            b.box(0,rise*.5,0,.34,rise,.38,STEEL);
            b.box(0,rise,0,.44,.56,4.03,STEEL);
            if((((int)-s.z)/4)%3==0){
                b.box(0,.52,0,.42,.31,.43,IVORY);
                b.panel(0,.52,.23,.29,.18,0xffac36);
                b.panel(0,.52,-.23,.29,.18,0xffac36);
            }
            if(s.z==-126||s.z==-174||s.z==-150){
                if(s.x>0)b.box(-s.x,rise,0,s.x*2,.6,.6,STEEL);
                b.box(0,rise+.65,0,.53,.8,.53,IVORY);
            }
        }else if(s.name.equals("Sail pier")){
            b.box(0,-1.42,0,s.width+.03,.58,s.length+.03,IVORY);
        }
    }
    // Five rows of three bits for each letter, cast as small enamel tiles.
    static final String[] FONT={"25755","65656","34443","65556","74647","74644","34553","55755",
        "72227","11152","55655","44447","57755","57555","25552","65644","25573","65655",
        "34216","72222","55557","55552","55775","55255","55222","71247"};
    private static boolean letter(String text,int x,int row){
        if(x<1 || (x-1)%4==3 || (x-1)/4>=text.length())return false;
        String font=FONT[text.charAt((x-1)/4)-65];
        return ((font.charAt(row)-48)&(4>>((x-1)%4)))!=0;
    }
    static void sign(Batch b,World.Sign sign){
        int columns=sign.text.length()*4+1;
        int paint=sign.area==World.QUAY?0x145b77:sign.area==World.YARD?0x9b3f28:0x1a625a;
        double step=.155,width=columns*step,h=.5*5*step,gap=.555-h;
        b.frame(sign.x,sign.y+3.34,sign.z,sign.yaw,0,0);
        // Lay adjacent enamel runs into the sign face itself, never in
        // front of another rectangle. Text reads correctly from both roads.
        for(int side=-1;side<=1;side+=2){
            double face=side*.06;
            b.signFace(true);
            for(int k=-1;k<=1;k+=2){
                b.panel(0,k*.5925,face,width+.18,.075,paint);
                b.panel(k*(width*.5+.045),0,face,.09,1.11,paint);
            }
            b.signFace(false);
            for(int k=-1;k<=1;k+=2)b.panel(0,k*(h+gap*.5),face,width,gap,paint);
            for(int y=0;y<5;y++){
                for(int x=0;x<columns;){
                    boolean ink=letter(sign.text,x,y);
                    int end=x+1;
                    while(end<columns && letter(sign.text,end,y)==ink)end++;
                    b.signFace(ink);
                    double u=(x+end)*.5*step-width*.5;
                    b.panel(-side*u,(2-y)*step,face,(end-x)*step,step,paint);
                    x=end;
                }
            }
        }
        b.signFace(false);
        b.objects++;
    }
    /** Beyond the promenade railing. Kept in a static map chunk with the water. */
    static void harbor(Batch b){
        for(int i=-1;i<=1;i++){
            b.frame(i*81+12,-1.26,148+7*i,.6+i,0,0);
            b.taper(-.65,1.25,4,13,0,7.8,26,0,0x183247);
            b.box(0,1.33,0,7.9,.24,26.1,STEEL);
            b.box(0,2.56,0,6.4,2.3,19,IVORY);
            b.box(0,2.85,0,6.53,1.01,19.18,0x224e65);
            b.box(0,4.46,-4,5.8,1.63,7,IVORY);
            b.box(0,4.7,-4,5.95,.68,7.1,0x224e65);
            b.box(0,5.35,-4,6.22,.2,7.42,STEEL);
            b.box(0,5.1,3,2.38,3,2.55,0x246b78);
            b.box(0,6.45,3,2.47,.4,2.68,IVORY);
            b.box(0,7,-4,.21,3.38,.21,IVORY);
            b.box(0,8.6,-4,.35,.36,.35,0xffcf45);
        }
        // Broken streaks of skylight on the water.
        for(int k=0;k<120;k++){
            double x=k*71%418-209,z=126+k*37%78;
            b.stripe(x,-1.40,z,x+2+k%8,-1.40,z,.24,k%3==0?0x84caca:0x46a2ac);
        }
    }
    static void sky(Batch b,Chase cam,boolean dusk){
        // Curved horizon around the eye. The sea and all solid geometry render in front.
        for(int j=0;j<12;j++){
            double a=j*PI/6,beta=(j+1)*PI/6;
            double ax=cam.x+cos(a)*432,az=cam.z+sin(a)*432;
            double bx=cam.x+cos(beta)*432,bz=cam.z+sin(beta)*432;
            int bright=dusk?0xf69c7e:0xffd8a1;
            for(int k=0;k<2;k++){
                double y0=cam.y+(k==0?-60:0),y1=cam.y+(k==0?0:282);
                int lower=k==0?0xd1bca8:bright, upper=k==0?bright:dusk?0x20244b:0x2682b6;
                b.vertex(ax,y0,az,lower);b.vertex(bx,y0,bz,lower);
                b.vertex(bx,y1,bz,upper);b.vertex(ax,y1,az,upper);b.endQuad();
            }
        }
        // Warm disc and wispy banks drawn in a single depth-tested sky batch.
        double u=cam.x-74,y=cam.y+49,z=cam.z-355;
        int sun=dusk?0xffab66:0xfff9cd;
        for(int i=0;i<22;i++){
            double a=i*PI/11,c=(i+1)*PI/11;
            b.vertex(u,y,z,sun);b.vertex(u+21*cos(a),y+21*sin(a),z,sun);
            b.vertex(u+21*cos(c),y+21*sin(c),z,sun);b.vertex(u,y,z,sun);b.endQuad();
        }
        for(int i=0;i<19;i++){
            double a=2*PI*i/19,c=cos(a),s=sin(a),h=cam.y+23+i*37%67;
            double x=cam.x+310*s,v=cam.z-310*c,len=11+7*(i%5);
            int bottom=dusk?0xba707b:0xffdfbd,top=dusk?0xf2a381:0xffeed6;
            b.vertex(x-c*len,h,v-s*len,bottom);b.vertex(x+c*len,h,v+s*len,bottom);
            b.vertex(x+c*len*.42,h+3,v+s*len*.42,top);b.vertex(x-c*len*.55,h+6,v-s*len*.55,top);b.endQuad();
        }
    }
    static int paint(World.Solid s){
        if(s.kind==World.BUILDING){
            if(s.name.equals("Tower"))return IVORY;
            if(s.z<-236)return s.id%2==0?0xfad99c:0x95c7be;
            if(s.z<-46)return s.id%2==0?0xc16d51:0x668492;
            return s.id%2==0?0xf3ab6b:0x87b7c0;
        }
        if(s.name.startsWith("Sail"))return STEEL;
        return s.kind==World.RAIL?IVORY:0xb3af9c;
    }
}
