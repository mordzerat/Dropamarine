import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Random;
import javax.imageio.ImageIO;
import java.io.File;

/** Original sprite sheet. Run java tools/Atlas.java from the project root to regenerate. */
public class Atlas {
    static BufferedImage image=new BufferedImage(2048,2048,BufferedImage.TYPE_INT_ARGB);
    static Graphics2D g=image.createGraphics();
    static void box(int x,int y,int w,int h,int c){g.setColor(new Color(c));g.fillRect(x,y,w,h);}
    static void oval(int x,int y,int w,int h,int c){g.setColor(new Color(c));g.fillOval(x,y,w,h);}
    static final int dark=0x121c25, edge=0x50606b, metal=0x8896a1,light=0xc1cbd0;
    static void panel(int x,int y,int w,int h,int c){
        box(x,y,w,h,dark);box(x+1,y+1,w-2,h-3,c);
        box(x+1,y+1,w-2,1,light);box(x+1,y+2,1,h-4,0xadb8bd);
        box(x+2,y+h-4,w-3,2,edge);
    }
    static int clamp(double n){return Math.max(0,Math.min(255,(int)n));}
    static int shade(int c,double f){
        return 0xff000000|clamp((c>>16&255)*f)<<16|clamp((c>>8&255)*f)<<8|clamp((c&255)*f);
    }
    static double mix(double a,double b,double t){return a+(b-a)*t;}
    static double[] noise(int seed){
        Random r=new Random(seed);
        double[] h=new double[512*512];
        for(int n=4;n<=512;n*=2){
            double[] octave=new double[n*n];
            for(int i=0;i<octave.length;i++)octave[i]=r.nextDouble()-.5;
            for(int y=0;y<512;y++)for(int x=0;x<512;x++){
                double u=x*n/512.,v=y*n/512.;
                int i=(int)u,j=(int)v,k=(i+1)%n,l=(j+1)%n;
                u-=i;v-=j;u*=u*(3-2*u);v*=v*(3-2*v);
                h[x+512*y]+=mix(mix(octave[i+j*n],octave[k+j*n],u),mix(octave[i+l*n],octave[k+l*n],u),v)/Math.pow(n*.25,.76);
            }
        }
        return h;
    }
    static int[] earth={0x485b46,0x99583a,0x696068,0x763831,0x92afbe,0x696b3e,0x265748,0x265169};
    // Each biome is one continuous landscape. Warp the main drainage line
    // with fractal displacement and illuminate the resulting terraced relief.
    static void surface(int k){
        double[] a=noise(171+k*19),b=noise(63+k*29),h=new double[a.length],bed=new double[h.length];
        int ox=k%4*512,oy=1024+k/4*512;
        int[] silt={0x827758,0xc18756,0x948e8e,0xe36528,0x6c9db5,0xb2a54f,0x607953,0x568f91};
        int[] ridge={0x455941,0x93472e,0x534e52,0x433c42,0xa7bbc5,0x575635,0x163d38,0x304450};
        Random r=new Random(29+k);
        for(int y=0;y<512;y++)for(int x=0;x<512;x++){
            int p=x+512*y;
            double u=x/512.,v=y/512.;
            double channel=v-.49-.25*Math.sin(6.3*u+1.1*k)-.11*Math.cos(13*u+.7*k)+.118*b[p];
            double d=Math.abs(channel);
            bed[p]=d;
            double mesa=.36*a[p]+.10*b[p]+Math.min(.4,d*.97);
            double cliff=.094*Math.tanh((mesa-.23)*96)+.057*Math.tanh((mesa-.39)*112);
            h[p]=mesa*.34+cliff+.036*Math.tanh(72*(d-.055))+.023*Math.sin(mesa*53);
            if(d<.055)h[p]=-.16+a[p]*.026+Math.sin(190*channel)*.002;
        }
        for(int y=0;y<512;y++)for(int x=0;x<512;x++){
            int p=x+y*512;
            double z=h[p],d=bed[p],shade=1;
            double dx=h[Math.min(x+1,511)+y*512]-h[Math.max(0,x-1)+y*512];
            double dy=h[Math.min(y+1,511)*512+x]-h[Math.max(0,y-1)*512+x];
            double slope=dx*.68+dy;
            for(int j=1;j<Math.min(22,Math.min(x*2,y));j+=2)
                if(h[p-j*512-j/2]>z+.012*j){shade=.61;break;}
            double f=.84+.34*Math.tanh(slope*28)+.24*a[p]+.12*r.nextDouble();
            int c=d<.053?silt[k]:z>.15?ridge[k]:earth[k];
            if(k==3&&d<.025){f=1.2+.24*Math.sin(d*200);c=d<.012?0xffb343:0xff4914;shade=1;}
            if(k==4){
                double bank=Math.max(0,Math.min(1,(d-.026)*18));
                c=0xe2e6ec;
                f=.77+.18*bank+.05*Math.tanh(slope*18)+.12*a[p]+.056*r.nextDouble();
                shade=.84+.16*shade;
            }
            if(k==1&&d<.012)c=0xdbab72;
            image.setRGB(ox+x,oy+y,shade(c,f*shade));
        }
        g.translate(ox,oy);
        for(int j=0;j<(k==4?32:180);j++){
            int x=16+r.nextInt(480),y=16+r.nextInt(480);
            if(bed[x+y*512]<.087)continue;
            for(int i=0;i<18;i++){
                int u=x+r.nextInt(22)-11,v=y+r.nextInt(20)-10;
                int w=1+r.nextInt(k==6||k==0?7:4);
                int c=ridge[k];
                oval(u+1,v+2,w+1,w,shade(c,.38));oval(u,v,w,w,shade(c,.88+r.nextDouble()*.3));
                box(u,v,w,1,shade(c,1.6));
            }
        }
        g.translate(-ox,-oy);
    }
    static void outcrop(int biome){
        Random rand=new Random(122+biome);
        int c=new int[]{0x64714d,0xad6644,0x7a7576,0x60565b,0xa1b1bf,0x777446,0x356448,0x496268}[biome];
        double[] n=noise(220+biome),height=new double[128*128];
        for(int i=0;i<72;i++){
            int x=22+rand.nextInt(82),y=22+rand.nextInt(78),w=4+rand.nextInt(16);
            for(int u=x-w;u<=x+w;u++)for(int v=y-w;v<=y+w;v++){
                double d=Math.hypot(u-x,v-y);
                int p=u+v*128;
                double z=(w-d)*.95+4*n[u*3+v*1536]+rand.nextDouble()*.86;
                if(d<w&&z>height[p])height[p]=z;
            }
        }
        for(int y=1;y<127;y++)for(int x=1;x<127;x++){
            int p=x+y*128;
            double h=height[p];
            boolean shadow=false;
            for(int i=1;i<=Math.min(16,Math.min(x,y));i++)
                if(height[p-129*i]>h+i*.76){shadow=true;break;}
            if(h>0){
                double slope=height[p+129]-height[p-129];
                double f=(.78+.29*Math.tanh(slope*.73)+.18*rand.nextDouble())*(shadow?.57:1);
                box(x,y,1,1,shade(biome==4&&slope>-.6?0xe7e8eb:c,f));
            }else if(shadow){g.setColor(new Color(0x630e1521,true));g.fillRect(x,y,1,1);}
        }
    }
    static void plume(int kind){
        Random r=new Random(4);
        double[] n=noise(39);
        for(int y=0;y<128;y++)for(int x=0;x<128;x++){
            double d=Math.hypot(x-64,y-64)/63;
            double t=Math.max(0,1-d);
            double f=n[x*3+512*y*3];
            int rgb=0xffffff;double a=t*t;
            if(kind==1){a=Math.max(0,t+f*.45)*t*2;rgb=shade(0x554f48,1+f+(.5-y/128.));}
            if(kind==2){double heat=t+f*.5;a=t*heat*4;rgb=heat>.85?0xfff8c6:heat>.64?0xffb52e:heat>.42?0xfb5a12:0x692c1b;}
            if(kind==3){a=Math.max(0,1-25*Math.abs(d-.88));}
            if(kind==4){a=t*2.5+r.nextDouble()*.2*t;rgb=shade(0x261e1b,.8+f);}
            image.setRGB(1024+128*kind+x,464+y,clamp(a*255)<<24|(rgb&0xffffff));
        }
    }
    static void orbit(int k){
        double[] n=noise(66+k);
        Random r=new Random(15);
        for(int y=0;y<192;y++)for(int x=0;x<384;x++){
            double dx=(x-156)/172.,dy=(y-203)/172.,d=dx*dx+dy*dy;
            double cloud=n[x+512*y],f=Math.exp(-Math.abs(d-1)*15);
            int c=shade(0x304669,.28+cloud*.4+f);
            if(r.nextDouble()<.005)c=0x99b9ca;
            if(d<1){
                double light=Math.max(.08,-.72*dx-.65*dy-.48*Math.sqrt(1-d));
                c=shade(cloud>.36?0xe1daca:earth[k],light*(1.5+cloud*1.4)+f);
                if(d>.97)c=shade(0xecffff,.42+light);
            }
            image.setRGB(k%4*384+x,608+k/4*192+y,c);
        }
    }
    static void hangar(){
        // Separate turret barrel so weapons can track their targets.
        g.translate(1408,160);
        for(int y:new int[]{43,68}){panel(2,y,74,16,metal);box(2,y+3,10,9,dark);}
        oval(41,32,58,64,dark);panel(45,38,46,49,0x8d8271);
        panel(51,43,34,38,0x53606a);box(55,51,5,19,0xf5b453);
        g.translate(-1408,-160);
    }
    static void decorate(){
        hangar();
        for(int k=0;k<8;k++){surface(k);orbit(k);
            int x=512+128*(k%4),y=464+128*(k/4);
            if(k>=4){x=1536+128*(k%4);y=752;}
            g.translate(x,y);outcrop(k);g.translate(-x,-y);}

        for(int i=0;i<5;i++)plume(i);
    }
    public static void main(String[] args)throws Exception{
        box(1010,2,12,12,0xffffff);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font("Consolas",Font.BOLD,24));g.setColor(Color.WHITE);
        for(int n=0;n<96;n++)g.drawString(String.valueOf((char)(32+n)),(n%32)*24+3,(n/32)*32+24);

        decorate();
        // Broken earth, collapsed buildings, tree crowns and road vehicles.
        Random rng=new Random(981);
        for(int i=0;i<8;i++){
            int ox=i*160;
            g.translate(ox,144);g.setClip(0,0,160,160);
            if(i<3){
                double[] n=noise(311+i);
                for(int y=0;y<160;y++)for(int x=0;x<160;x++){
                    double f=n[x*3+y*1536],d=Math.hypot(x-80,(y-80)*1.11)/51+f*.44;
                    double lip=Math.exp(-Math.pow((d-.87)*7,2));
                    double a=Math.min(1,Math.max(0,(1.36-d)*2.8));
                    double light=(150-x-y)/110.;
                    int rgb=shade(0x806958,(.32+.48*d+lip*(.37+light*.68)-(d<.8?light*.34:0))*(.92+f+rng.nextDouble()*.21));
                    image.setRGB(ox+x,144+y,clamp(a*255)<<24|(rgb&0xffffff));
                }
            }
            if(i<4){
                for(int j=0;j<(i==3?700:170);j++){
                    double a=rng.nextDouble()*6.283,d=i==3?Math.sqrt(rng.nextDouble())*64:42+rng.nextDouble()*35;
                    int x=80+(int)(d*Math.cos(a)),y=80+(int)(d*Math.sin(a));
                    if(i==3)a=rng.nextDouble()*6.283;
                    int w=1+rng.nextInt(i==3?13:6),h=1+rng.nextInt(i==3?8:5);
                    g.rotate(a,x,y);box(x,y,w,h,0x231e1c);
                    box(x,y,w,Math.max(1,h-2),shade(i==3?0x867971:0x554339,.45+rng.nextDouble()));
                    g.rotate(-a,x,y);
                }
            }else if(i<=5){
                for(int j=0;j<96;j++){
                    double a=rng.nextDouble()*6.283,d=rng.nextDouble()*(63-j*.39);
                    int x=80+(int)(d*Math.cos(a)),y=80+(int)(d*Math.sin(a));
                    for(int k=0;k<55;k++){
                        int u=rng.nextInt(29)-14,v=rng.nextInt(29)-14;
                        oval(x+u-4,y+v-4,4+rng.nextInt(7),5+rng.nextInt(6),
                            shade(i==4?0x66743f:0xabb9c0,(.38+j*.008-(u+v)*.009)*(.65+rng.nextDouble()*.54)));
                    }
                }
            }else{
                panel(7,45,146,70,0xdedcce);box(32,48,85,62,0x232d32);
                panel(45,48,51,62,0xe7e4d9);box(101,51,8,49,0x455963);
                for(int y:new int[]{49,99})box(142,y,11,10,0xfff5c0);
                if(i==7)for(int j=0;j<95;j++)oval(6+rng.nextInt(128),37+rng.nextInt(67),19,17,shade(0x392b21,.3+rng.nextDouble()));
            }
            g.setClip(null);g.translate(-ox,-144);
        }
        ImageIO.write(image,"png",new File("graphics/dropamarine/atlas.png"));
    }
}
