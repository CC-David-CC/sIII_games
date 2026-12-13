import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

/** Original, deterministic layered illustration. All coordinates are in portrait pixels. */
public class Harbor {
    static Random r = new Random(41043);
    static Graphics2D g;
    static double rand() { return r.nextDouble(); }
    static double between(double a, double b) { return a + rand()*(b-a); }
    static Color c(int rgb) { return new Color(rgb); }
    static Color a(int rgb, int alpha) { return new Color((rgb&0xffffff)|(alpha<<24),true); }
    static Color mix(int one, int two, double t) {
        int rgb = 0;
        for (int shift=0; shift<=16; shift+=8)
            rgb |= (int)(((one>>shift)&255)*(1-t)+((two>>shift)&255)*t)<<shift;
        return c(rgb);
    }
    static Paint grad(double top,double bottom,int... colors) {
        float[] stops=new float[colors.length];
        Color[] inks=new Color[colors.length];
        for(int i=0;i<colors.length;i++) {
            stops[i]=i/(float)(colors.length-1);
            inks[i]=c(colors[i]);
        }
        return new LinearGradientPaint(0,(float)top,0,(float)bottom,stops,inks);
    }
    static void rect(Paint ink,double x,double y,double w,double h) {
        g.setPaint(ink);g.fill(new Rectangle2D.Double(x,y,w,h));
    }
    static void oval(Paint ink,double x,double y,double rx,double ry) {
        g.setPaint(ink);g.fill(new Ellipse2D.Double(x-rx,y-ry,rx*2,ry*2));
    }
    static void glow(int color,int opacity,double x,double y,double rx,double ry) {
        AffineTransform saved=g.getTransform();
        g.translate(x,y);g.scale(rx,ry);
        oval(new RadialGradientPaint(0,0,1,new float[]{0,.18f,.5f,1},
            new Color[]{a(color,opacity),a(color,opacity*7/10),a(color,opacity/4),a(color,0)}),0,0,1,1);
        g.setTransform(saved);
    }
    static Path2D path(double... xy) {
        Path2D p=new Path2D.Double();p.moveTo(xy[0],xy[1]);
        for(int i=2;i<xy.length;i+=2)p.lineTo(xy[i],xy[i+1]);
        return p;
    }
    static void poly(Paint ink,double... xy) {g.setPaint(ink);g.fill(path(xy));}
    static void line(Paint ink,double width,double... xy) {
        g.setPaint(ink);g.setStroke(new BasicStroke((float)width,1,1));g.draw(path(xy));
    }
    static BufferedImage canvas(int w,int h) {
        BufferedImage b=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        g=b.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING,RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        return b;
    }
    static void sky() {
        rect(grad(0,430,0x081335,0x142751,0x305086,0x906895,0xed897e),-90,0,900,430);
        rect(grad(430,555,0xed897e,0xffab74,0xffd898),-90,430,900,125);
        glow(0xff9957,135,178,508,380,230);
        glow(0xfcc4d6,34,690,345,250,135);
        for(int i=0;i<205;i++) {
            double x=between(-90,810),y=between(0,355),s=between(.25,1.4);
            int opacity=(int)(between(90,245)*(1-y/390));
            oval(a(0xfff5d6,opacity),x,y,s,s);
            if(i%11==0)glow(0xfff7c7,opacity/2,x,y,4,4);
        }
        glow(0xffed98,225,160,515,150,95);
        glow(0xffffc4,140,160,515,67,67);
        oval(grad(471,547,0xfffee3,0xffec96),160,515,41,41);
        for(int i=0;i<32;i++) {
            double x=between(-50,790),y=between(456,534);
            oval(a(0xffebae,35+r.nextInt(70)),x,y,between(12,95),between(.35,1.6));
        }
        // The water darkens below the horizon to keep the folder captions clear.
        rect(grad(555,668,0xfaac83,0xab7892,0x62578b,0x344774),-90,555,900,113);
        rect(grad(668,1280,0x344774,0x193464,0x133660,0x0e2549,0x081632,0x070e23),-90,668,900,612);
        glow(0xffbe61,125,160,553,168,158);
        glow(0x2b9c9b,55,670,760,395,215);
        for(int i=0;i<2300;i++){
            double f=Math.pow(rand(),1.8),y=557+f*681,x=between(-90,810);
            double w=(1+f*2)*between(2,21);
            double h=(.3+f)*between(.5,1.6);
            Color shade=rand()<.5?a(0x88efed,(int)((1-.8*f)*between(4,27))):a(0x070b31,10+r.nextInt(35));
            oval(shade,x,y,w,h);
        }
        for(int i=0;i<380;i++) {
            double u=Math.pow(rand(),2), x=160+r.nextGaussian()*(22+85*u);
            int l=(int)(between(45,205)*Math.pow(1-u,1.7));
            oval(a(rand()<.4?0xffaf67:0xffecb0,l),x,555+260*u,between(2,28),between(.32,1.6));
        }
        for(int i=0;i<250;i++){
            double u=rand(),x=540+r.nextGaussian()*(8+30*u);
            oval(a(0xffbd72,(int)(100*(1-u))),x,603+u*178,between(1,19),between(.25,1.1));
        }
    }
    static void ridge(int rgb,double... xy) {
        Path2D p=new Path2D.Double();
        p.moveTo(xy[0],555);
        for(int i=0;i<xy.length-2;i+=2) {
            double x0=xy[i],x1=xy[i+2];
            for(double x=x0;x<x1;x+=between(1.3,4)) {
                double y=xy[i+1]+(xy[i+3]-xy[i+1])*(x-x0)/(x1-x0);
                p.lineTo(x,y+between(-1.6,1.6));
            }
        }
        p.lineTo(xy[xy.length-2],555);
        g.setColor(c(rgb));g.fill(p);
    }
    static void pine(double x,double y,double h,int color) {
        Paint ink=c(color);
        rect(ink,x-h*.016,y-h,h*.032,h);
        for(int i=0;i<7;i++){
            double w=h*(.06+.017*i),t=y-h+h*i*.11;
            poly(ink,x,t-1,x-w*between(.75,1.3),t+.26*h,x,t+.22*h,x+w,t+.25*h);
        }
    }
    static void house(double x,double y,double size) {
        AffineTransform s=g.getTransform();
        g.translate(x,y);g.scale(size,size);
        rect(c(0x2a2945),-22,-18,44,18);
        poly(c(0xffba7b),-22,0,-22,-18,-12,-29,-2,-18,-2,0);
        rect(c(0x3d2e4b),-15,-11,7,11);
        rect(c(0xfeab4e),-14,-10,5,5);
        rect(c(0x25203e),11,-33,5,16);
        poly(c(0x9d3947),-12,-29,13,-29,25,-16,-1,-16);
        line(c(0xef764d),2,-24,-16,-12,-29,13,-29);
        line(c(0x331e3b),2,-12,-29,-1,-16,25,-16);
        for(int i=0;i<3;i++) rect(c(0xffb151),2+7*i,-12,4,6);
        g.setTransform(s);
    }
    static void lighthouse() {
        // The lantern sits at (540,454) between the player widget and the app grid.
        Color ink=c(0x151936);
        poly(grad(470,587,0xffe3ad,0xffb877),518,476,562,476,578,584,502,584);
        poly(c(0xfff6d5),520,475,539,475,535,578,506,578);
        poly(c(0xd87e6d),546,476,562,476,577,579,550,579);
        poly(c(0x69446a),553,476,562,476,578,583,566,583);
        poly(c(0xcf4444),514,503,566,503,570,530,510,530);
        poly(c(0xff6445),516,503,538,503,537,530,513,530);
        poly(c(0x8f2c49),547,503,566,503,570,530,548,530);
        poly(c(0x522446),557,503,566,503,570,530,561,530);
        poly(a(0x461636,120),518,475,562,475,564,491,517,482);
        for(int y=492;y<=548;y+=24) {
            rect(ink,530,y-4,6,10);oval(ink,533,y-4,3,2.5);
            rect(c(0xffb435),531,y-3,3,7);
            rect(c(0x613653),553+(y-492)*.10,y,3,7);
        }
        rect(ink,526,563,13,20);oval(ink,532.5,563,6.5,5);
        rect(c(0xe07846),528,565,8,16);
        rect(ink,506,578,69,7);
        poly(ink,501,467,579,467,571,475,562,477,516,477,509,475);
        line(c(0xd36a43),2,508,472,569,472);
        rect(ink,519,438,42,30);
        rect(c(0xff7133),522,441,36,24);
        rect(c(0xffda53),525,442,30,21);
        oval(c(0xfffee2),540,453,10,12);
        for(int x:new int[]{522,530,550,558})rect(c(0x773042),x,439,2,27);
        for(int i=0;i<11;i++)line(ink,1.4,503+i*7.4,457,503+i*7.4,467);
        line(ink,1.5,502,457,578,457);
        rect(ink,500,466,80,4);
        poly(ink,511,439,517,435,534,421,546,421,565,435,569,439);
        poly(c(0xff7951),514,435,535,421,538,421,529,435);
        poly(c(0xb63541),529,435,538,421,543,421,550,435);
        rect(ink,511,438,58,3);
        line(ink,2,540,411,540,422);
        oval(ink,540,421,5,4);
        oval(c(0xffd681),540,410,2.5,2.5);
        glow(0xffac25,135,540,454,29,26);
        glow(0xffe86e,150,540,454,36,8);
    }
    static void shore() {
        ridge(0xd97a70,-90,475,-20,486,31,503,52,521,86,528,116,537,151,548,196,542,
            228,525,241,525,285,505,319,510,386,479,415,488,432,500,465,494,514,502,594,452,755,461,810,445);
        ridge(0x9b5574,-90,475,-24,496,14,501,43,525,83,535,101,546,143,555,192,555,
            227,542,262,539,286,528,324,527,384,504,407,507,428,500,478,524,550,525,692,469,810,484);
        ridge(0x603d68,-90,499,-18,531,21,535,52,544,104,555,215,555,252,550,286,545,
            328,531,350,535,405,521,441,528,484,520,540,525,631,492,708,505,810,486);
        for(int i=0;i<86;i++) {
            double x=between(246,460),w=between(3,9),h=between(4,12);
            rect(c(0x44345b),x,555-h,w,h);
            if(i%3==0)rect(c(0xffaa66),x+1,558-h,1.6,2);
        }
        poly(c(0x39315a),332,552,332,535,337,521,341,535,341,552);
        rect(c(0xffbe77),335,538,2,4);
        for(int i=0;i<60;i++){
            double x=between(256,429);
            oval(a(0xffcf65,r.nextInt(110)),x,between(557,578),between(1,7),between(.4,1));
        }
        for(int i=0;i<64;i++) {
            double x=between(-90,42);
            pine(x,561,between(9,42)*(54-x)/124,0x282444);
        }
        poly(c(0x201f41),-90,510,27,554,61,558,80,564,-90,570);
        for(int i=0;i<93;i++){
            double x=between(590,810);
            pine(x,579,between(26,107)*Math.min(1,(x-566)/118),0x302646);
        }
        for(int i=0;i<53;i++){
            double x=between(632,810);
            pine(x,580,between(43,122),0x181d39);
        }
        for(int i=0;i<65;i++){
            double x=between(458,810),y=between(599,617);
            oval(a(0x151d43,90),x,y,between(10,72),between(.7,2.3));
        }
        house(624,581,1.08);
        house(586,580,.8);
        lighthouse();
        house(484,582,.71);
        for(int i=0;i<23;i++) {
            double x=between(641,810);
            pine(x,595,between(36,98),0x101630);
        }
        for(int x=413;x<=494;x+=14)line(c(0x30233c),1.5,x,581,x,592);
        line(c(0x30233c),2,409,584,493,584);
        poly(c(0x10152e),372,604,393,591,415,589,426,584,457,581,485,580,505,575,
            531,580,555,577,571,579,587,576,602,581,622,578,657,565,810,563,810,605);
        for(int i=0;i<33;i++){
            double x=between(375,810),w=between(6,51),y=(x<429?594:585)+between(0,13);
            poly(c(0x10152e),x-w,y+12,x,y,x+w,y+2,x+w+4,y+13);
            poly(a(0x765077,110),x-w,y+12,x,y,x+w,y+2,x+6,y+3,x-w*.48,y+9);
        }
        line(c(0xffb765),2,357,607,399,607);
        line(a(0x976a8c,215),2,406,610,490,611);
    }
    static void cloud(int index) {
        int top=index%2==0?0x524887:0x905282;
        int bottom=index%2==0?0xc7798f:0xff9469;
        if(index==2){top=0x243e72;bottom=0x86618b;}
        if(index==3){top=0xc0586c;bottom=0xffaf75;}
        int lift=22+10*index;
        Paint body=grad(lift,99,top,bottom);
        for(int layer=0;layer<2;layer++){
            Paint color=layer==1?body:mix(bottom,0xffde90,.56);
            int dy=layer==0?3:0;
            for(int i=0;i<10;i++){
                double x=85+i*34,dist=(x-(index%2==0?178:290))/100;
                double m=Math.exp(-dist*dist);
                double h=(75-lift)*m+6+10*Math.sin(index*3+i*5);
                h=Math.max(8,h);
                oval(color,x,87-h*.41+dy,35+h*.4,h*.64);
            }
            oval(color,234,88+dy,216,5);
            oval(color,314,94+dy,181,2);
        }
        for(int i=0;i<8;i++){
            double x=between(85,423);
            oval(a(bottom,160),x,between(98,109),between(12,62),between(.6,1.3));
        }
    }
    static void sail() {
        Color ink=c(0x10172f);
        line(ink,2.7,67,14,67,152);
        line(c(0xf79650),1,68,14,68,134);
        poly(c(0xf85635),67,14,40,20,67,24);
        poly(grad(24,129,0xffe6a9,0xf19d6c),64,24,24,78,7,133,64,127);
        poly(c(0xffc886),64,24,31,79,7,133,23,124);
        poly(grad(38,127,0xff7c4c,0xbc3545),72,36,132,134,73,127,80,90);
        line(ink,1.1,69,21,137,144);
        poly(c(0xfdd899),76,83,98,81,104,91,78,94);
        line(c(0x252144),2,9,135,67,129);
        rect(ink,28,137,32,13);
        rect(c(0xf7ab55),34,140,7,5);rect(c(0xf7ab55),44,140,7,5);
        poly(ink,5,147,89,148,142,141,123,165,30,165);
        line(c(0xf56c40),3,10,149,89,150,139,143);
        glow(0xffac49,175,39,141,12,11);
    }
    static void boat() {
        Color ink=c(0x111d38);
        poly(ink,5,63,149,58,144,79,20,79);
        rect(ink,30,35,92,32);
        rect(c(0x5f3451),36,36,78,9);
        rect(ink,66,19,15,20);rect(c(0xf86639),66,23,15,6);
        for(int i=0;i<7;i++) {
            rect(c(0xffb95a),37+11*i,47,7,8);
            glow(0xffab4c,88,41+11*i,50,11,12);
        }
        line(c(0xd64832),4,10,65,146,61);
        line(ink,2,49,41,49,13);
        oval(c(0xffcc81),49,13,2.5,2.5);
    }
    static void atlas() {
        g.translate(90,-350);g.setClip(-90,350,900,270);
        shore();
        g.setTransform(new AffineTransform());g.setClip(null);
        for(int i=0;i<4;i++) {
            g.translate(512*(i%2),272+128*(i/2));cloud(i);
            g.setTransform(new AffineTransform());
        }
        g.translate(0,540);sail();g.translate(180,0);boat();g.translate(-180,-540);
        glow(0xff982a,215,458,630,89,89);
        glow(0xffe86c,220,458,630,35,35);
        glow(0xffffc9,255,458,630,20,20);
        glow(0xfffffe,225,458,630,64,3);
        // A lens with soft edges and haze, rotated and shortened in the scene.
        for(int x=0;x<740;x++) {
            double u=x/739.;
            double w=4+u*94;
            for(int y=0;y<200;y++) {
                double d=Math.abs(y-99.5)/w;
                if(d>=1)continue;
                double edge=Math.min(1,(1-d)*4);
                double value=(.27+.63*Math.exp(-d*d*6))*edge*Math.pow(1-u,.82);
                rect(a(0xffef9d,(int)(210*value)),x,732+y,1,1);
            }
        }
        oval(c(0xffffff),642,572,30,3);
        glow(0xffeac4,180,642,638,27,27);
        poly(c(0xffecb7),642,613,644,635,657,638,644,640,642,663,640,640,627,638,640,635);
        line(c(0x302448),2.5,709,578,718,578,725,582,734,572,743,570);
        line(c(0x302448),2.5,709,596,718,596,725,592,734,598,743,599);
    }
    public static void main(String[] args) throws Exception {
        File dir=new File(args[0],"drawable-nodpi");dir.mkdirs();
        BufferedImage sky=canvas(900,1280);
        g.translate(90,0);sky();g.dispose();
        ImageIO.write(sky,"png",new File(dir,"backdrop.png"));
        BufferedImage shapes=canvas(1024,1024);
        atlas();g.dispose();
        ImageIO.write(shapes,"png",new File(dir,"sprites.png"));
        BufferedImage cover=canvas(256,256);
        g.scale(256./416,256./416);g.translate(-345,-263);
        g.drawImage(sky,-90,0,null);
        g.drawImage(shapes,400,324,767,410,512,272,1012,392,null);
        g.drawImage(shapes,-90,350,810,620,0,0,900,270,null);
        g.drawImage(shapes,540,397,148,511,0,732,740,932,null);
        g.drawImage(shapes,480,394,600,514,368,540,548,720,null);
        g.drawImage(shapes,354,539,448,656,0,540,144,720,null);
        g.dispose();ImageIO.write(cover,"png",new File(dir,"thumbnail.png"));
    }
}
