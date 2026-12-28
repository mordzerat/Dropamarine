package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;
import static dropamarine.Canvas.*;
import dropamarine.Theater.Road;

/** Static terrain assembled once from the colony seed and the final collision map. */
final class Landscape {
    // Low ground, exposed ridges and dust on the road shoulders, by biome.
    private record Palette(int low,int high,int verge){}
    private static final Palette[] COLORS={
        new Palette(0x193833,0xadb064,0x817c60),new Palette(0x52262a,0xf3b362,0xbd8963),
        new Palette(0x251f34,0xcfc7c2,0x978d86),new Palette(0x261f2d,0xed5c27,0x8d6552),
        new Palette(0x4987a0,0xf6ffff,0xdce7ed),new Palette(0x354131,0xdede68,0xaba168),
        new Palette(0x12323a,0x85b850,0x667d60),new Palette(0x172f4e,0x74ddcb,0x869d9c)
    };
    private record Wash(float x,float y,float w,float h,float angle,int tint){}
    private record Peak(float x,float y,float radius,float angle,int tint){}
    private final List<Wash> washes=new ArrayList<>();
    private final List<Peak> peaks=new ArrayList<>();
    private final int u,v,w,h,rockU,rockV,texels;
    private final Palette colors;
    private final boolean forest;

    Landscape(Battle b){
        // Use the grey palette and minimap tint for station decking.
        int biome=b.world.station()?2:b.world.biome();
        Random r=new Random(5323L*b.world.seed()+39);
        colors=COLORS[biome];
        forest=biome==0||biome==6;
        rockU=forest?0:biome<4?512+biome*128:1536+(biome-4)*128;
        rockV=forest?3072:biome<4?464:752;
        texels=forest?512:128;
        // Keep each channel continuous across the field. Two colonies of the
        // same type can sit in different parts of the river bed.
        w=380+r.nextInt(133);h=348+r.nextInt(165);
        u=512*(biome%4)+r.nextInt(513-w);v=1024+512*(biome/4)+r.nextInt(513-h);
        if(b.world.station())return;
        float wind=r.nextFloat()*1.4f-.7f;
        for(int i=0;i<b.w*b.h/245;i++){
            float x=r.nextFloat()*b.w,y=r.nextFloat()*b.h,span=9+r.nextFloat()*27;
            float a=wind+r.nextFloat()*.55f-.275f;
            int color=r.nextBoolean()?colors.low:colors.high;
            wash(b,x,y,span,span*(.3f+r.nextFloat()*.5f),a,color|0x72000000);
            // Flags of wind-blown sediment follow the same local slope.
            for(int s=0;s<3;s++){
                float dist=r.nextFloat()*span*.5f;
                wash(b,x+dist,y+dist*a+(r.nextFloat()-.5f)*6,span*.62f,1+r.nextFloat()*2,a,color|0x65000000);
            }
        }
        for(Feature f:b.features)if(f.rocks()){
            wash(b,f.x(),f.y(),f.rx()*5,f.ry()*5,0,colors.low|0xd8000000);
            ridge(b,f,r);
        }
    }

    private void wash(Battle b,float x,float y,float width,float height,float angle,int tint){
        float edge=Math.min(Math.min(x,b.w-x),Math.min(y,b.h-y));
        float scale=Math.min(1,2*edge/(float)Math.hypot(width,height));
        if(scale>.2f)washes.add(new Wash(x,y,width*scale,height*scale,angle,tint));
    }

    /** Pack the widest parts first. Small outliers then fill the lobes and
     * follow every bend in the blocked cells, including long, thin ridges. */
    private void ridge(Battle b,Feature f,Random r){
        int x0=f.x()-f.rx(),x1=f.x()+f.rx(),y0=f.y()-f.ry(),y1=f.y()+f.ry();
        List<Peak> possible=new ArrayList<>();
        for(int y=y0;y<y1;y++)for(int x=x0;x<x1;x++){
            if(!b.rock[b.slot(x,y)])continue;
            int nearest=25;
            for(int j=-4;j<=4;j++)for(int i=-4;i<=4;i++){
                int d=i*i+j*j;
                if(d<nearest&&(x+i<x0||x+i>=x1||y+j<y0||y+j>=y1||!b.rock[b.slot(x+i,y+j)]))nearest=d;
            }
            float size=(float)Math.sqrt(nearest)-.22f;
            int tint=switch(r.nextInt(5)){
                case 0 -> 0xffd0d8e2;
                case 1 -> 0xffffe7cd;
                case 2 -> 0xffdfd7bf;
                default -> WHITE;
            };
            possible.add(new Peak(x+.5f,y+.5f,size,r.nextFloat()*1.5f-.75f,tint));
        }
        possible.sort(Comparator.comparingDouble(Peak::radius).reversed());
        int start=peaks.size();
        outer:for(Peak p:possible){
            for(int i=start;i<peaks.size();i++){
                Peak other=peaks.get(i);
                if(dist(p.x,p.y,other.x,other.y)<sq(.93f*other.radius+.26f*p.radius))continue outer;
            }
            peaks.add(p);
        }
    }
    void mini(Canvas g,Battle b){
        g.quad(12,582,200,124,0,u,v,w,h,0x76597187);
        float dx=200f/b.w,dy=124f/b.h;
        for(Peak a:peaks){
            if(!b.rock[b.cell(a.x,a.y)])continue;
            float size=Math.max(1,a.radius*2);
            g.fill(12+(a.x-size*.5f)*dx,582+(a.y-size*.5f)*dy,size*dx,size*dy,forest?0xff334f46:0xff675951);
        }
        g.fill(12+PAD*dx-1,582+b.padY(0)*dy,2,(b.padY(PADS-1)-b.padY(0))*dy,0xff436275);
        for(int i=0;i<PADS;i++)g.fill(12+PAD*dx-3,582+b.padY(i)*dy-3,6,6,0xff507585);
    }

    void surface(Canvas g,TacticalPanel p){
        float z=p.zoom;
        if(p.b.world.station()){
            // The same worn surface pass used by the roads also covers the deck.
            g.fill(p.sx(0),p.sy(0),p.b.w*z,p.b.h*z,0xff222831);
            for(int j=0;j<p.b.h;j+=8)for(int i=0;i<p.b.w;i+=12){
                float x=p.sx(i),y=p.sy(j),width=Math.min(12,p.b.w-i)*z,height=Math.min(8,p.b.h-j)*z;
                if(x+width<0||x>1200||y+height<65||y>568)continue;
                float seam=Math.max(.5f,.09f*z);
                g.fill(x,y,width-seam,height-seam,(i*13+j*7)%17<6?0xff4c5258:0xff444b52);
                g.fill(x,y,width-seam,seam,0xff626970);
                if(z>=5&&width>4*z)g.fill(x+z,y,2*z,seam,0xff89b3bf);
            }
            return;
        }
        g.quad(p.sx(0),p.sy(0),p.b.w*z,p.b.h*z,0,u,v,w,h,WHITE);
        for(Wash d:washes){
            float x=p.sx(d.x),y=p.sy(d.y),w=d.w*z,h=d.h*z;
            if(x+w<0||x-w>1200||y+w<65||y-w>568)continue;
            g.quad(x-w*.5f,y-h*.5f,w,h,d.angle,1024,464,128,128,d.tint);
        }
    }

    /** Shoulder, curb, asphalt, then lane markings. Finish each layer across the
     * entire network so that the curb doesn't cut across the next intersection. */
    void highways(Canvas g,TacticalPanel p,List<Road> roads){
        float z=p.zoom;
        for(int layer=0;layer<4;layer++)for(Road a:roads){
            float x=p.sx(a.x()),y=p.sy(a.y()),ex=p.sx(a.ex()),ey=p.sy(a.ey());
            if(Math.max(x,ex)<-5*z||Math.min(x,ex)>1200+5*z||Math.max(y,ey)<65-5*z||Math.min(y,ey)>568+5*z)continue;
            float dx=ex-x,dy=ey-y,width=a.width()*z;
            if(layer<3){
                float size=width+z*(layer==0?3.5f+.23f*(a.index()%4):layer==1?1.4f:0);
                int color=layer==0?0x93000000|colors.verge:layer==1?0xff999483:0xff3b3d41;
                g.line(x-dx*.13f,y-dy*.13f,ex+dx*.13f,ey+dy*.13f,size,color);
                continue;
            }
            if(a.index()%2==0)g.line(x,y,x+dx*.68f,y+dy*.68f,Math.max(1,z*.11f),0xffe2ae57);
            if(z<6)continue;
            float length=(float)Math.hypot(dx,dy);
            if(length<.01f)continue;
            float nx=-dy/length,ny=dx/length;
            for(int side=-1;side<=1;side+=2){
                float ox=nx*side*width,oy=ny*side*width;
                g.line(x+ox*.46f,y+oy*.46f,ex+ox*.46f,ey+oy*.46f,z*.08f,0xb4dfd3b7);
                g.line(x+ox*.23f,y+oy*.23f,ex+ox*.23f,ey+oy*.23f,z*.45f,0x350f1b26);
            }
            if(a.index()%4==0)g.line(x-nx*width*.5f,y-ny*width*.5f,x+nx*width*.5f,y+ny*width*.5f,.07f*z,0x55131e29);
        }
        // Vary the grain crop across lots so worn patches do not form a grid.
        Battle b=p.b;
        for(int y=0;y<b.h;y+=14)for(int x=0;x<b.w;x+=14){
            int mw=Math.min(14,b.w-x),mh=Math.min(14,b.h-y);
            g.quad(p.sx(x),p.sy(y),mw*z,mh*z,0,1024+(x*5+y*3)%63,3072+(x*2+y*7)%63,mw*32,mh*32,WHITE);
        }
    }

    void outcrops(Canvas g,TacticalPanel p){
        for(int layer=0;layer<2;layer++)for(Peak a:peaks){
            if(!p.b.rock[p.b.cell(a.x,a.y)])continue;
            float x=p.sx(a.x),y=p.sy(a.y),r=a.radius*1.29f*p.zoom;
            if(x+2*r<0||x-2*r>1200||y+2*r<65||y-2*r>568)continue;
            if(layer==0){
                x+=.22f*r;y+=.33f*r;
                g.quad(x-r,y-r,2*r,2*r,a.angle,rockU,rockV,texels,texels,0x79091219);
            }else g.quad(x-r,y-r,2*r,2*r,a.angle,rockU,rockV,texels,texels,a.tint);
        }
    }

    /** Connect the three pads with a taxiway. Safety bands and stand numbers
     * stay visible after the assigned ships have lifted off. */
    static void pads(Canvas g,TacticalPanel p){
        Battle b=p.b;
        float z=p.zoom,x=p.sx(PAD);
        if(x+10*z<0||x-10*z>1200)return;
        float top=p.sy(b.padY(0)),height=p.sy(b.padY(PADS-1))-top;
        g.fill(x-3.1f*z,top,6.2f*z,height,0x94362e2c);
        g.fill(x-2.6f*z,top,5.2f*z,height,0xff9c9488);
        g.fill(x-2.1f*z,top,4.2f*z,height,0xff384049);
        for(float y=top;y<top+height;y+=3*z)
            g.fill(x-.08f*z,y,.16f*z,1.7f*z,0xffdba754);
        for(int i=0;i<PADS;i++){
            float y=p.sy(b.padY(i));
            if(y+10*z<65||y-10*z>568)continue;
            g.fill(x-8.6f*z,y-8.6f*z,17.2f*z,17.2f*z,0xc0343537);
            g.quad(x-8*z,y-8*z,16*z,16*z,0,0,Scenery.HANGAR+1024,1024,1024,0xffc5d2db);
            for(int s=-1;s<=1;s+=2){
                float ty=y+s*7.2f*z;
                g.fill(x-2.6f*z,ty-.52f*z,5.2f*z,1.04f*z,0xd42a3039);
                for(int j=-3;j<=3;j++){
                    float u=x+j*.69f*z;
                    g.line(u-.25f*z,ty+.46f*z,u+.25f*z,ty-.46f*z,.31f*z,0xffdaaa54);
                }
                g.fill(x+s*7.5f*z-.16f*z,y-2.4f*z,.32f*z,4.8f*z,0xd4e9e1cd);
            }
            if(z>=6)g.stencil("0"+(i+1),x,y-1.6f*z,2.4f*z,0xa7e8ebe0);
        }
    }
}
