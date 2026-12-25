import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

/** Ground-level infrastructure, generated offline. Each plate covers a walkable apron and solid core. */
public class Port {
    static final BufferedImage sheet=new BufferedImage(2048,2048,BufferedImage.TYPE_INT_ARGB);
    static final Graphics2D g=sheet.createGraphics();
    static final Random r=new Random(7641);
    static final int[] paint={0x985140,0x9b7651,0xc2b89d,0x698c93,0x497365,0xb8b4a6,0x4b626f};
    static int pick(){return paint[r.nextInt(paint.length)];}
    static int clamp(int f){return Math.max(0,Math.min(255,f));}
    static int tone(int c,int add){
        return clamp((c>>16&255)+add)<<16|clamp((c>>8&255)+add)<<8|clamp((c&255)+add);
    }
    static void color(int c){g.setColor(new Color(c));}
    static void rect(int x,int y,int w,int h,int c){color(c);g.fillRect(x,y,w,h);}
    static void disc(int x,int y,int rad,int c){color(c);g.fillOval(x-rad,y-rad,rad*2,rad*2);}
    static void ring(int x,int y,int rad,int thickness,int c){
        disc(x,y,rad,c);disc(x,y,rad-thickness,0x414345);
    }
    static void pad(int x,int y,int radius){
        disc(x+4,y+6,radius+5,0x292e30);ring(x,y,radius+5,4,0x8a857a);
        ring(x,y,radius,4,0x242a31);
        for(int j=0;j<56;j++){
            g.rotate(Math.PI/28,x,y);
            rect(x-radius/24,y-radius+1,radius/14,5,0xbcb182);
            rect(x-radius/34,y-radius+13,radius/19,2,0xd9bd73);
            if(j%7==0)rect(x-2,y-radius-2,5,5,0xffeeab);
        }
        rect(x-1,y-radius+26,3,(radius-26)*2,0x9b947a);
        rect(x-radius+25,y-1,(radius-25)*2,3,0x9b947a);
        disc(x,y,radius/4,0x252e33);disc(x,y,radius/4-2,0x545655);
    }
    static void apron(int k){
        for(int i=0;i<65;i++){
            int a=r.nextInt(360)+76,b=r.nextInt(350)+80;
            g.setColor(new Color(62,58,50,58));g.fillOval(a-69,b-70,138,140);
        }
        for(int i=0;i<9;i++)for(int j=0;j<9;j++){
            if((i==0||i==8)&&(j==0||j==8))continue;
            int x=40+i*48,y=40+j*48;
            rect(x,y,48,48,0x555454);rect(x+1,y+1,47,47,tone(0x73716b,r.nextInt(9)-4));
        }
        for(int i:new int[]{122,378}){
            rect(38,i-15,435,29,0x3c4044);
            for(int x=42;x<465;x+=15)rect(x,i,8,1,0xc4bcb0);
        }
        for(int x:new int[]{110,400}){
            rect(x-11,41,22,430,0x404446);rect(x-9,41,1,430,0xb1aa93);
        }
        // Bay markings and drains. Everything that stands on the apron is a separate object.
        for(int j=0;j<8;j++)for(int x:new int[]{46,424})rect(x,147+j*27,38,1,0xa9a596);
        for(int x:new int[]{176,256,336})for(int y:new int[]{66,430}){
            rect(x-24,y-10,48,1,0xb8944e);rect(x-24,y+10,48,1,0xb8944e);rect(x-24,y-10,1,21,0xb8944e);rect(x+24,y-10,1,21,0xb8944e);
            rect(x-9,y-2,18,4,0x3e3f40);
        }
    }
    static void finish(int u,int v,int k){
        for(int n=0;n<1200;n++){
            int x=r.nextInt(512),y=r.nextInt(512),s=2+r.nextInt(32);
            g.setComposite(AlphaComposite.SrcAtop);
            g.setColor(new Color(20,18,20,7+r.nextInt(14)));
            g.fillOval(x-s/2,y-s/2,s,s/2);
        }
        g.setComposite(AlphaComposite.SrcOver);
        for(int y=0;y<512;y++)for(int x=0;x<512;x++){
            int p=sheet.getRGB(u+x,v+y);
            if(p==0)continue;
            int grain=(int)(r.nextGaussian()*(k==10?22:9));
            sheet.setRGB(u+x,v+y,(p&0xff000000)|tone(p,grain));
        }
    }
    static void woods(){
        for(int i=0;i<1200;i++){
            int x=37+r.nextInt(438),y=37+r.nextInt(438);
            if(Math.hypot(x-256,y-256)>180+40*Math.sin(x*.021)+r.nextInt(37))continue;
            int rad=8+r.nextInt(20);
            disc(x+6,y+10,rad,0x172523);
            disc(x,y,rad,0x31412b);
            int c=tone(r.nextBoolean()?0x425d34:0x626c38,r.nextInt(26)-14);
            for(int j=0;j<50;j++){
                int dx=r.nextInt(2*rad)-rad,dy=r.nextInt(2*rad)-rad;
                if(dx*dx+dy*dy>rad*rad)continue;
                disc(x+dx,y+dy,3+r.nextInt(5),tone(c,-dx-dy+r.nextInt(34)-15));
            }
        }
    }
    static void neighborhood(int k){
        // A feathered shoulder around a shared apron lets adjacent lots merge.
        for(int y=0;y<512;y++)for(int x=0;x<512;x++){
            double dx=Math.abs(x-256)/245.,dy=Math.abs(y-256)/245.;
            double d=Math.pow(Math.pow(dx,3.3)+Math.pow(dy,3.3),1/3.3);
            double edge=.96+.034*Math.sin(y*.065)+.029*Math.cos(x*.085);
            int alpha=clamp((int)(1130*(edge-d+r.nextDouble()*.062)));
            int c=k==0?0x81796c:k==1?0x706959:k==2?0x6d6560:0x706f66;
            sheet.setRGB(512*k+x,1536+y,(alpha<<24)|tone(c,(int)(r.nextGaussian()*7)));
        }
        g.setComposite(AlphaComposite.SrcAtop);
        for(int j=0;j<270;j++){
            g.setColor(new Color(41,42,41,20));g.fillOval(r.nextInt(475),r.nextInt(490),r.nextInt(59),r.nextInt(28));
        }
        g.setComposite(AlphaComposite.SrcOver);
        // A perimeter lane, entry markings, and planted verges.
        for(int i=0;i<4;i++){
            g.rotate(Math.PI/2,256,256);
            rect(92,89,328,42,0x989589);
            rect(96,94,320,32,0x404347);
            for(int j=0;j<10;j++)rect(104+32*j,109,15,2,0xb8ac8d);
            if(i==1||i==3){
                for(int j=0;j<6;j++){
                    rect(183+j*11,94,6,10,0xbfbdb5);rect(183+j*11,117,6,9,0xbfbdb5);
                }
            }
            for(int j=0;j<9;j++){
                int x=128+j*28;
                if(i==2||k==2){
                    rect(x,68,1,20,0xbab3a0);
                }
            }
            rect(95,90,6,5,0xffdc8f);
        }
    }
    public static void main(String[] args)throws Exception{
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        for(int k=0;k<16;k++){
            int x=k%4*512,y=k/4*512;
            g.translate(x,y);g.setClip(0,0,512,512);
            if(k>=12)neighborhood(k-12);
            else if(k<8)apron(k);
            else if(k==8)woods();
            else if(k==9){
                for(int i=0;i<90;i++){
                    g.setColor(new Color(74,69,62,61));
                    int u=r.nextInt(288)+112,v=r.nextInt(288)+112;
                    if(Math.hypot(u-256,v-256)<139)g.fillOval(u-93,v-93,186,186);
                }
                pad(256,256,161);

            }else if(k==10){
                g.setColor(new Color(98,89,75,61));g.fillRect(0,0,512,512);
            }else{
                rect(56,106,408,300,0x625f58);
            }
            finish(x,y,k);g.setClip(null);g.translate(-x,-y);
        }
        ImageIO.write(sheet,"png",new File("graphics/dropamarine/port.png"));
    }
}
