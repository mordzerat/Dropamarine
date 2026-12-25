import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Random;
import java.io.File;
import javax.imageio.ImageIO;

/** Turbulent fire and soot, precomputed so large battles only draw textured quads. */
public class Detonate {
    static final BufferedImage sheet=new BufferedImage(2048,2048,BufferedImage.TYPE_INT_ARGB);
    static final double[] f=new double[65536];
    static final Random r=new Random(536);
    static double blend(double a,double b,double t){return a+(b-a)*t;}
    static double sat(double n){return Math.min(1,Math.max(0,n));}
    static int rgb(int a,int b,double t){
        t=sat(t);
        return ((int)blend(a>>16,b>>16,t)<<16)|((int)blend(a>>8&255,b>>8&255,t)<<8)|(int)blend(a&255,b&255,t);
    }
    static double n(double x,double y){
        x+=512;y+=512;
        int i=(int)x,j=(int)y;
        x-=i;y-=j;x=x*x*(3-2*x);y=y*y*(3-2*y);
        int a=(i+j*256)&65535;
        return blend(blend(f[a],f[(a+1)&65535],x),blend(f[(a+256)&65535],f[(a+257)&65535],x),y);
    }
    static double cloud(double x,double y){
        double v=0,t=.6;
        for(int k=0;k<6;k++){
            v+=n(x,y)*t;
            double u=x*1.73-y*1.1;y=x*1.1+y*1.73;x=u;t*=.54;
        }
        return v;
    }
    static void bake(int frame){
        double t=frame/31.,zoom=.18+.75*(1-Math.exp(-6*t));
        for(int j=0;j<256;j++)for(int i=0;i<256;i++){
            double x=(i-128)/127.,y=(j-128)/127.,l=Math.sqrt(x*x+y*y);
            if(l>=1)continue;
            double u=x/zoom,v=y/zoom;
            double turb=cloud(4*u-t*.4,4*v+t*.9);
            double wisps=cloud(8*u+turb,8*v+turb+2*t);
            double d=l/zoom+turb*.35+wisps*.12;
            double density=sat((.84-d)*6)*sat((1-l)*12);
            double heat=1.35-d*.93-1.86*t+wisps*.76;
            int smoke=rgb(0x141217,0xada69c,.29+wisps*.43+turb*.47-.25*v+.28*t);
            int c=heat<0?smoke:heat<.17?rgb(smoke,0xb52f09,heat/.17):
                heat<.45?rgb(0xb52f09,0xff9112,(heat-.17)/.28):
                heat<.78?rgb(0xff9112,0xfff1a1,(heat-.45)/.33):rgb(0xfff1a1,0xffffff,(heat-.78)*4);
            sheet.setRGB((frame%8)*256+i,(frame/8)*256+j,(int)(255*density*sat((1-t)*2.3))<<24|c);
            int shade=rgb(0x211e20,0xefdec4,.48+wisps*.5+turb*.57-.36*v);
            sheet.setRGB((frame%8)*256+i,1024+(frame/8)*256+j,(int)(234*density*(1-t))<<24|shade);
        }
    }
    public static void main(String[] args)throws Exception{
        for(int j=0;j<f.length;j++)f[j]=r.nextDouble()*2-1;
        java.util.stream.IntStream.range(0,32).parallel().forEach(Detonate::bake);
        ImageIO.write(sheet,"png",new File("graphics/dropamarine/blast.png"));
    }
}
