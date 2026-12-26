import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;

/** Build-time vector artwork for the RF2 optics. Coordinates are in
 * 1920 x 1080 lens space, with the optical axis at (0,0). No AWT on the client. */
final class PrecisionArt {
    static Path out;
    static BufferedImage img;
    static Graphics2D g;
    static final int BRASS=0xfff5ad46, LIGHT=0xffffdfa0, INK=0xad150f0c;
    static Color c(int argb) { return new Color(argb,true); }
    static void start(int w,int h,int x,int y) {
        img=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        g=img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.translate(x,y);
    }
    static void save(String key) throws Exception {
        g.dispose();
        Path file=out.resolve(key+".png");
        Files.createDirectories(file.getParent());
        ImageIO.write(img,"png",file.toFile());
        Files.writeString(Path.of(file+".mcmeta"),"{\"texture\":{\"blur\":true,\"clamp\":true}}\n");
    }
    static void stroke(Shape s,double w,int ink) {
        g.setColor(c(ink));
        g.setStroke(new BasicStroke((float)w,BasicStroke.CAP_BUTT,BasicStroke.JOIN_ROUND));
        g.draw(s);
    }
    static void line(double x,double y,double a,double b,double w,int ink) {
        stroke(new Line2D.Double(x,y,a,b),w,ink);
    }
    static void arc(double rx,double ry,double from,double to,double width,int ink) {
        stroke(new Arc2D.Double(-rx,-ry,rx*2,ry*2,from,to-from,Arc2D.OPEN),width,ink);
    }
    static void poly(int ink,double... pts) {
        Path2D p=new Path2D.Double();
        p.moveTo(pts[0],pts[1]);
        for(int i=2;i<pts.length;i+=2)p.lineTo(pts[i],pts[i+1]);
        p.closePath();
        g.setColor(c(ink));
        g.fill(p);
    }
    static void tick(double rx,double ry,double deg,double size,double w,int ink) {
        double x=Math.cos(Math.toRadians(deg)), y=-Math.sin(Math.toRadians(deg));
        line(rx*x,ry*y,(rx+size)*x,(ry+size)*y,w,ink);
    }

    static void glass(boolean rail,double zoom) throws Exception {
        start(1920,1080,960,540);
        // Both optics share the etched geometry. Leave the centre transparent for the scanner.
        AffineTransform center=g.getTransform();
        g.scale(1,398./644);
        Color[] light=rail ? new Color[]{
                c(0x00000000),c(0x00000000),c(0x0c022554),c(0x33092352),
                c(0x5c062644),c(0x7328769e),c(0x76257da8),c(0x72154170),
                c(0x85102642),c(0x9f061729),c(0xbc040e1d),c(0xdb020910)}
            : new Color[]{c(0x00000000),c(0x02201610),c(0x101b120b),c(0x2e372717),
                c(0x473a230d),c(0x7073410b),c(0x6f98580e),c(0x75613a0f),
                c(0x7a3b291a),c(0x881d1712),c(0xa317120e),c(0xb8100e0c)};
        g.setPaint(new RadialGradientPaint(0,0,870,
            new float[]{0,.49f,.66f,.723f,.74f,.743f,.787f,.831f,.86f,.897f,.94f,1},light));
        g.fillRect(-960,-880,1920,1760);
        g.setTransform(center);
        arc(644,398,0,360,3.8,(rail?0x88031124:0x72161009));
        arc(644,398,0,360,1.7,(rail?0xe6abf2ff:0xc1ffe1a6));
        arc(657,406,0,360,1.4,(rail?0x914fd9ff:0x78ffcb72));
        arc(734,453,0,360,2,(rail?0x9c72dbfe:0x89f7c376));
        arc(770,477,0,360,2,(rail?0x8349a2ce:0x70986b38));
        // Open sectors and paired witness marks leave the optical centre clear.
        for(int sign:new int[]{-1,1}) {
            for(int y:new int[]{-1,1}) {
                g.setTransform(center);
                g.scale(sign,y);
                arc(761,470,6,26,4.4,(rail?0xe24cd9ff:0xcae79e3f));
                arc(761,470,29,61,2.3,(rail?0xa673b8d9:0x8ec29d67));
                arc(761,470,64,82,4.4,(rail?0xe24cd9ff:0xcae79e3f));
                arc(681,422,30,58,2.4,(rail?0x94adefff:0x94f4d39a));
                for(int a=0;a<90;a+=2){
                    boolean major=a%10==0;
                    tick(716,442,a,major?-25:-10,major?2.8:1.7,major?(rail?0xe3c2f6ff:0xd8ffeac8):(rail?0x96adf5ff:0x8fffdeb1));
                }
                tick(680,421,28,86,3,(rail?0xef71eaff:0xd3ffca72));
                tick(669,413,62,99,2,(rail?0x95bff4ff:0x92ffe6b2));
                line(436,266,530,323,1.55,(rail?0x69baefff:0x74ffe5b3));
                line(433,266,463,284,3.25,(rail?0xc164e8ff:0xc1ffcd78));
                line(430,0,579,0,1.8,(rail?0x75a9f5ff:0x91ffdb9a));
                line(577,0,644,0,3,(rail?0xe34bd5ff:0xe3ebaf58));
                line(0,275,0,334,1.55,(rail?0x87a4eaff:0x8fffdfa4));
                poly((rail?0xe457dcff:0xc6ffba58),0,372,8,390,0,387);
                // Horizontal and vertical etched scales, each with a fine shadow.
                line(10,242,371,242,4.2,(rail?0x70062139:0x72120805));
                line(10,242,371,242,1.7,(rail?0xacd8faff:0xc7fff2d2));
                line(400,10,400,205,4.2,(rail?0x70062139:0x72120805));
                line(400,10,400,205,1.7,(rail?0xacd8faff:0xc7fff2d2));
                for(int j=1;j<=22;j++) {
                    int len=j%5==0?16:j%2==0?9:5;
                    int ink=j%5==0?(rail?0xd965e4ff:0xeaffd17c):(rail?0xace0faff:0xcdfff3d5);
                    double w=j%5==0?2.5:1.6;
                    line(j*16,242,j*16,242-len,w+2,(rail?0x66062139:0x70160e08));
                    line(j*16,242,j*16,242-len,w,ink);
                    if(j<=12) {
                        line(400,j*16,400-len,j*16,w+2,(rail?0x66062139:0x70160e08));
                        line(400,j*16,400-len,j*16,w,ink);
                    }
                }
                line(400,205,400,218,4.2,(rail?0xff5bd8ff:BRASS));
                line(400,218,376,242,4.2,(rail?0xff5bd8ff:BRASS));
                line(376,242,362,242,4.2,(rail?0xff5bd8ff:BRASS));
            }
        }
        g.setTransform(center);
        if(rail) {
            scanner(zoom);
            save("rail/scanner");
            return;
        }
        // Compact broken halo and split hairs. Every bright line has a dark keyline.
        for(int k=0;k<4;k++){
            g.rotate(Math.PI/2);
            line(0,13,0,110,4.7,0xaa150f0a);
            line(0,13,0,110,1.9,0xfffbe8bb);
            arc(47,47,19,71,5,0x9e15100a);
            arc(47,47,19,71,2.35,0xf9ffbf56);
            line(-5,73,5,73,4,INK);
            line(-5,73,5,73,1.8,0xeffff3d2);
            poly(0xc8ffc563,-3,115,3,115,0,124);
        }
        g.setTransform(center);
        g.setColor(c(0xef2c1309));g.fill(new Ellipse2D.Double(-4.3,-4.3,8.6,8.6));
        g.setColor(c(0xffffc04a));g.fill(new Ellipse2D.Double(-2.25,-2.25,4.5,4.5));
        save("quill/quill_glass");
    }

    // The scanner keeps the original X sight, leaving a clear opening for distant echoes.
    static void scanner(double zoom) {
        var center=g.getTransform();
        for(int i=0;i<4;i++) {
            g.setTransform(center);
            g.rotate(Math.PI*(.25+i*.5));
            line(0,16,0,81,5.6,0xc0031826);
            line(0,16,0,81,2.1,0xf6e2fcff);
            line(0,83,0,99,3.6,0xed48d8ff);
            arc(44,44,18,72,5,0xa701182a);
            arc(44,44,18,72,2.2,0xff6fe2ff);
            line(-4,62,4,62,3.4,0xa5071722);
            line(-4,62,4,62,1.6,0xffd8ffff);
        }
        g.setTransform(center);
        arc(8.5,8.5,0,360,5.4,0xb0021224);
        arc(8.5,8.5,0,360,2.1,0xffecffff);
        g.setColor(c(0xffadf9ff));
        g.fill(new Ellipse2D.Double(-1.6,-1.6,3.2,3.2));

        // Left: fixed optical power. Right: TaCZ shot recovery.
        for(int side:new int[]{-1,1}) {
            g.setTransform(center);
            g.scale(side,1);
            arc(693,428,-30,30,52,0xe1061628);
            arc(718,444,-30,30,2,0xd33a849f);
            arc(668,412,-30,30,2,0xd855ddff);
            for(int i=-4;i<=4;i++) {
                int a=6*i;
                if(side==1)arc(693,428,a-2.1,a+2.1,13,0xd62b536c);
                else {
                    tick(679,419,a,i%2==0?24:13,2.5,0xce75dcff);
                    arc(709,436,a-2.65,a+2.65,2.5,0x9e47cfee);
                }
            }
            int end=side==1?798:849;
            poly(0xf0071523,end,-24,end-13,-37,720,-37,720,37,end-13,37,end,24);
            line(end-13,-36,720,-36,2.1,0xe350d7ff);
            line(end-13,36,720,36,2.1,0xe350d7ff);
            line(end-1,-21,end-1,21,4,0xff59d9ff);
        }
        g.setTransform(center);
        poly(0xff92ecff,756,-20,769,-20,760,-4,771,-4,749,23,754,4,744,4);
        g.setFont(new Font("Dialog",Font.BOLD,40));
        g.setColor(c(0xffc3f5ff));
        g.drawString(String.format(java.util.Locale.ROOT,"%.1f",zoom),-823,14);
        line(-758,-6,-741,11,3.6,0xff6be6ff);
        line(-758,11,-741,-6,3.6,0xff6be6ff);
    }

    static void charge() throws Exception {
        // The HUD reveals the lit segments bottom-up from one small overlay.
        start(256,432,-592,216);
        for(int i=-4;i<=4;i++) {
            int a=i*6;
            arc(693,428,a-2.18,a+2.18,23,0x3935b9ff);
            arc(693,428,a-2.1,a+2.1,13,0xff39cfff);
            arc(690,426,a-2.1,a+2.1,4.8,0xff9efbff);
        }
        save("rail/charge");
    }

    static void dial(int level) throws Exception {
        start(288,480,864,240);
        // The readout stays upright while the lit wedge climbs the original left arc.
        arc(693,428,150,210,52,0xe51b1713);
        arc(718,444,150,210,2,0xc5624a28);
        arc(668,412,150,210,2,0xd8e6a449);
        for(int i=0;i<9;i++) {
            double a=204-6*i;
            arc(693,428,a-2.1,a+2.1,7,i<=level?0xf9ffb231:0x85796548);
            tick(675,418,a,11,2.8,i==level?0xffffebae:0xbcceae7b);
            if(i==level) {
                arc(693,428,a-2.35,a+2.35,18,0xffffb936);
                tick(707,435,a,8,4,LIGHT);
                double cos=Math.cos(Math.toRadians(a)),sin=-Math.sin(Math.toRadians(a));
                poly(0xffffd27a,659*cos-9*sin,406*sin+9*cos,641*cos,394*sin,659*cos+9*sin,406*sin-9*cos);
            }
        }
        poly(0xe0171513,-849,-24,-836,-37,-720,-37,-719,37,-836,37,-849,24);
        line(-836,-36,-720,-36,2.1,0xdeffb647);
        line(-836,36,-720,36,2.1,0xdeffb647);
        line(-848,-21,-848,21,4,BRASS);
        String value=(2+level/2)+(level%2==0?".0":".5");
        Font f=new Font("Dialog",Font.BOLD,40);
        g.setFont(f);g.setColor(c(LIGHT));
        g.drawString(value,-823,14);
        line(-758,-6,-741,11,3.6,BRASS);
        line(-758,11,-741,-6,3.6,BRASS);
        save("quill/quill_zoom"+level);
    }

    static void pointer() throws Exception {
        start(384,96,192,48);
        // Open red spear and a thin counterweight: only one end points at a target.
        arc(149,149,165,195,11,0xaf2e0a09);
        arc(149,149,165,195,6,0xdced4535);
        arc(149,149,177,183,7,0xfbff9170);
        poly(0xe04e0c09,109,-7,141,-7,133,-19,186,0,133,19,141,7,109,7);
        poly(0xfffa3825,113,-4,146,-4,140,-13,178,0,140,13,146,4,113,4);
        poly(0xffffad7f,149,-5,175,0,149,0);
        line(116,0,154,0,2.4,0xfaffd59f);
        save("quill/quill_needle");
        start(32,48,16,24);
        poly(0xf2560e0a,-11,0,-4,0,-4,-19,4,-19,4,0,11,0,0,16);
        poly(0xffff4430,-7,2,-2,2,-2,-17,2,-17,2,2,7,2,0,12);
        line(-5,-17,5,-17,2.5,0xfffed09a);
        save("quill/quill_marker");
    }

    /** RF2 red glass. Arc breaks and labels sit outside the clean centre. */
    static void sniper() throws Exception {
        start(1920,1080,960,540);
        final int peach=0xffffbc9e,red=0xfff3614a,rail=0xe325171b,ink=0xdc120e14;
        var base=g.getTransform();
        g.scale(1,422./614);
        g.setPaint(new RadialGradientPaint(0,0,640,
            new float[]{0,.34f,.74f,.92f,.952f,.963f,1},
            new Color[]{c(0x22ca4c41),c(0x30c34131),c(0x49aa372e),c(0x73952f29),
                        c(0x8f581e23),c(0xd4200f16),c(0xdf0b080d)}));
        g.fillRect(-960,-830,1920,1660);
        g.setTransform(base);
        arc(624,431,0,360,25,0xeb151016);
        arc(637,443,0,360,2,0xad9c5144);
        arc(605,416,0,360,2,0xdef3997a);
        arc(594,407,0,360,1.65,0x9c220d12);
        for(int i=0;i<360;i+=45){
            arc(620,427,i+6,i+39,7,0xb7973b32);
            arc(620,427,i+9,i+21,5,red);
            arc(620,427,i+8,i+10,5,peach);
            for(int j=-3;j<=3;j++)tick(579,391,i+j*2,j==0?23:10,j==0?3:1.65,j==0?peach:0xedcf684f);
        }
        for(int sign:new int[]{-1,1}) {
            line(0,sign*372,0,sign*64,4,ink);
            line(0,sign*354,0,sign*141,1.25,0xffdc7865);
            line(0,sign*51,0,sign*24,2.6,peach);
            line(sign*576,0,sign*122,0,4,ink);
            line(sign*552,0,sign*152,0,1.5,0xc6fe8767);
            line(sign*107,0,sign*58,0,2.5,peach);
            line(sign*125,47,sign*514,47,3,rail);
            for(int j=8;j<=30;j++) {
                int x=sign*(j*16+3),size=j%5==0?27:j%2==0?15:9;
                line(x,47-size,x,47,3.5,ink);
                if(j%5==0) {
                    line(x,22,x,44,1.8,peach);
                    if(j<=20) {
                        poly(peach,x-7,7,x+7,7,x,15);
                        String label=""+j;
                        g.setFont(new Font("Consolas",Font.BOLD,25));
                        int pos=x-g.getFontMetrics().stringWidth(label)/2;
                        g.setColor(c(0xcf190e14));g.fillRoundRect(pos-5,56,40,27,5,5);
                        g.setColor(c(peach));g.drawString(label,pos,77);
                    }
                }
            }
            for(int j=0;j<5;j++) {
                int y=sign*(144+39*j);
                line(-12,y,12,y,3.6,ink);line(-7,y,7,y,1.4,0xbaf9977a);
            }
        }
        // Pull the stationary point through both bright sky and deep shadows.
        g.setColor(c(0xea2a0e17));g.fill(new Ellipse2D.Double(-5,-5,10,10));
        g.setColor(c(0xffffd2af));g.fill(new Ellipse2D.Double(-2.85,-2.85,5.7,5.7));
        g.setFont(new Font("Consolas",Font.BOLD,22));
        for(int s:new int[]{-1,1}){
            int x=s*425;
            poly(0xe12b171c,x-56,-134,x+62,-134,x+52,-104,x-66,-104);
            line(x-57,-134,x+61,-134,2.2,red);
            String title=s<0?"":"5.0×";
            g.setColor(c(peach));g.drawString(title,x-g.getFontMetrics().stringWidth(title)/2,-112);
        }
        save("sniper/ruby");
        // Seven tiny pre-rasterized states keep changing numbers just as sharp as the scale.
        start(128,224,0,0);
        g.setFont(new Font("Consolas",Font.BOLD,22));
        for(int i=0;i<=6;i++) {
            String count="SR / 0"+i;
            g.setColor(c(i==0?0xffff735c:peach));
            g.drawString(count,64-g.getFontMetrics().stringWidth(count)/2,i*32+22);
            for(int j=0;j<6;j++)line(20+j*15,i*32+27,30+j*15,i*32+27,2.3,j<i?peach:0x70604e4d);
        }
        save("sniper/rounds");
        start(104,64,52,32);
        for(int s:new int[]{-1,1}){
            for(int j:new int[]{-1,1}){
                line(0,s*22,j*34,s*4,5.5,0xd4210c13);
                line(0,s*22,j*34,s*4,2.5,0xffff9978);
            }
            line(16*s,0,39*s,0,2.8,0xffffe9c1);
        }
        save("sniper/diamond");
    }

    public static void main(String[] args) throws Exception {
        out=Files.createDirectories(Path.of(args[0]));
        glass(false,0);
        pointer();
        for(int step=0;step<9;step++)dial(step);
        glass(true,Double.parseDouble(args[1]));
        charge();
        sniper();
    }
}
