package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;
import static dropamarine.Canvas.*;

/** Destructible civilian blocks. Only actual market sites are capturable or disruptible. */
final class District {
    record Block(int x,int y,int radius,int tile,float angle,float toX,float toY){}
    final List<Block> blocks=new ArrayList<>();
    record Route(int index,int segments){}
    final List<Route> traffic=new ArrayList<>();
    record Crossing(float x,float y,float dx,float dy,float width,boolean arrows){}
    final List<Crossing> crossings=new ArrayList<>();
    final List<Theater.Road> roads;
    float time;
    final int[] paint={0xffc89c69,0xff769b9b,0xffa95845,0xffd1c8b7,0xff778da2};
    static final int[] ROOFS={WHITE,0xffd8e3e9,0xfff3d8bb,0xffc4d5cd,0xfff2efdc,0xffddc3b8};
    District(Battle b,List<Theater.Road> roads){
        this.roads=roads;
        Random rnd=new Random(b.world.seed()*1103L+73);
        int target=Math.min(b.w*b.h/170,b.world.size()*16);
        // Grow outward from the roads in terraces of up to four joined buildings.
        List<Block> row=new ArrayList<>();
        for(int attempt=0;attempt<target*160&&blocks.size()<target;attempt++){
            Theater.Road origin=roads.get(rnd.nextInt(roads.size()));
            int r=attempt<target*20?5:attempt<target*70?4:3;
            int x,y;
            if(attempt%3==0||blocks.isEmpty()){
                x=Math.round(origin.x())+rnd.nextInt(61)-30;
                y=Math.round(origin.y())+rnd.nextInt(61)-30;
            }else{
                Block near=blocks.get(rnd.nextInt(blocks.size()));
                int reach=near.radius+r+4+rnd.nextInt(4);
                int sign=rnd.nextBoolean()?1:-1;
                boolean vertical=rnd.nextBoolean();
                // Line up with the neighbour so that streets run straight.
                x=near.x+(vertical?0:reach*sign);
                y=near.y+(vertical?reach*sign:0);
            }
            row.clear();
            if(!fits(b,x,y,r,row))continue;
            float closest=Float.MAX_VALUE,ax=0,ay=0;
            for(Theater.Road road:roads){
                float d=dist(x,y,road.x(),road.y());
                if(d<closest){closest=d;ax=road.x();ay=road.y();}
            }
            for(Block other:blocks){
                float d=dist(x,y,other.x,other.y);
                if(d<closest){closest=d;ax=other.x;ay=other.y;}
            }
            if(closest>sq(30))continue;
            boolean clear=true;
            for(int j=1;j<12;j++){
                int q=b.cell(x+(ax-x)*j/13f,y+(ay-y)*j/13f);
                if(b.blocks[q]!=0&&dist(q%b.w,q/b.w,ax,ay)>64){clear=false;break;}
            }
            if(!clear)continue;
            int style=12+rnd.nextInt(4);
            if(x>b.w*.58f&&style==14)style=12;
            row.add(new Block(x,y,r,style,0,ax,ay));
            // The terrace runs across the access road, which then ends at its front.
            boolean upright=Math.abs(ax-x)>Math.abs(ay-y);
            int length=1+rnd.nextInt(3);
            for(int k=1;k<=length;k++){
                int step=(k+1)/2*(k%2==0?-1:1)*2*r,u=upright?x:x+step,v=upright?y+step:y;
                if(!fits(b,u,v,r,row))continue;
                boolean joined=false;
                for(Block a:row)if(Math.abs(a.x-u)+Math.abs(a.y-v)==2*r)joined=true;
                if(joined)row.add(new Block(u,v,r,rnd.nextInt(3)==0?12+rnd.nextInt(2):style,0,u,v));
            }
            for(Block a:row){blocks.add(a);b.stamp(a.x,a.y,r,r,-1);}
        }
        for(Block a:blocks)new FloorPlan(b,a.x,a.y,a.radius,a.radius);
        b.clearances();
        int start=0;
        for(int i=1;i<=roads.size();i++){
            if(i==roads.size()||roads.get(i).index()==1){
                traffic.add(new Route(start,i-start));
                start=i;
            }
        }
        // A stop line belongs at a junction, not at every bend in the highway.
        for(int k=0;k<roads.size();k++){
            Theater.Road road=roads.get(k);
            float x=road.x(),y=road.y(),dx=road.ex()-x,dy=road.ey()-y;
            if(x<ZONE||x>b.w-7||y<6||y>b.h-6)continue;
            float length=(float)Math.sqrt(dx*dx+dy*dy);
            if(length<.1f)continue;
            boolean junction=false,inside=false;
            for(Base a:b.bases){
                float gap=Math.max(Math.abs(a.x-x)-a.wide,Math.abs(a.y-y)-a.deep);
                if(gap<3){inside=true;break;}
                if(gap<5.5f)junction=true;
            }
            if(inside)continue;
            for(Block a:blocks)if(dist(x,y,a.toX,a.toY)<.1f){junction=true;break;}
            if(!junction)continue;
            for(Crossing other:crossings)if(dist(x,y,other.x,other.y)<sq(10)){junction=false;break;}
            if(!junction)continue;
            // The lane arrows need four cells of straight road on both approaches.
            dx/=length;dy/=length;
            boolean straight=road.index()>2&&k+1<roads.size();
            for(int j=k-2;straight&&j<=k+1;j++){
                Theater.Road part=roads.get(j);
                float vx=part.ex()-part.x(),vy=part.ey()-part.y();
                straight=part.index()==road.index()+j-k&&vx*dx+vy*dy>.975f*Math.sqrt(vx*vx+vy*vy);
            }
            crossings.add(new Crossing(x,y,dx,dy,road.width(),straight));
        }
    }
    /** Room for a building, ignoring those of the terrace it joins. */
    boolean fits(Battle b,int x,int y,int r,List<Block> row){
        if(x-r<ZONE+1||x+r>b.w-14||y-r<4||y+r>b.h-4)return false;
        for(int j=y-r-3;j<y+r+3;j++)for(int i=x-r-3;i<x+r+3;i++)
            if(i>=0&&j>=0&&i<b.w&&j<b.h&&b.blocks[b.slot(i,j)]!=0)return false;
        for(Theater.Road road:roads){
            float dx=Math.max(0,Math.abs(x-road.x())-r),dy=Math.max(0,Math.abs(y-road.y())-r);
            if(dx*dx+dy*dy<sq(road.width()*.5f+1.3f))return false;
        }
        for(Base base:b.bases)if(Math.abs(x-base.x)<r+base.wide+3&&Math.abs(y-base.y)<r+base.deep+3)return false;
        for(Block a:row)if(Math.abs(a.x-x)<2*r&&Math.abs(a.y-y)<2*r)return false;
        return true;
    }
    void pavement(Canvas g,TacticalPanel p){
        float z=p.zoom;
        for(Block a:blocks){
            float x=p.sx(a.x),y=p.sy(a.y),r=a.radius*2.05f*z;
            if(x+r<0||x-r>1200||y+r<65||y-r>568)continue;
            g.quad(x-r,y-r,2*r,2*r,a.angle,(a.tile-12)*512,3584,512,512,WHITE);
        }
    }
    void streets(Canvas g,TacticalPanel p){
        float z=p.zoom;
        for(Block a:blocks){
            float x=p.sx(a.x),y=p.sy(a.y),tx=p.sx(a.toX),ty=p.sy(a.toY);
            if(Math.max(x,tx)<0||Math.min(x,tx)>1200||Math.min(y,ty)>568||Math.max(y,ty)<65)continue;
            g.line(x,y,tx,ty,3.2f*z,0xff8b8577);
            g.line(x,y,tx,ty,2.3f*z,0xff3e4246);
            if(z>8)g.line(x,y,tx,ty,.07f*z,0xbbaa9f83);
        }
    }
    /** Worn road paint, below wrecks, tyre tracks and parked vehicles. */
    void markings(Canvas g,TacticalPanel p){
        float z=p.zoom;
        for(Crossing a:crossings){
            float x=p.sx(a.x),y=p.sy(a.y);
            if(!Scenery.visible(x,y,5*z))continue;
            float dx=a.dx*z,dy=a.dy*z,half=a.width*.5f;
            g.line(x+dy*half,y-dx*half,x-dy*half,y+dx*half,1.9f*z,0x92333437);
            int n=Math.round(a.width/.55f);
            for(int i=0;i<n;i++){
                float v=a.width*((i+.5f)/n-.5f);
                float u=x-v*dy,w=y+v*dx;
                g.line(u-.75f*dx,w-.75f*dy,u+.75f*dx,w+.75f*dy,z*.27f,0xa0ebe3cd);
            }
            if(z<6)continue;
            for(int s=-1;s<=1;s+=2){
                float u=x-s*1.3f*dx,v=y-s*1.3f*dy;
                g.line(u-s*dy*.14f,v+s*dx*.14f,u-s*dy*(half-.14f),v+s*dx*(half-.14f),z*.15f,0xcbded7c0);
                if(!a.arrows)continue;
                u=x-s*(dx*2.6f+dy*half*.5f);v=y-s*(dy*2.6f-dx*half*.5f);
                g.line(u,v,u-s*dx*1.2f,v-s*dy*1.2f,.15f*z,0xb9e3dabc);
                for(int t=-1;t<=1;t+=2)
                    g.line(u,v,u-s*dx*.45f+t*dy*.36f,v-s*dy*.45f-t*dx*.36f,.15f*z,0xb9e3dabc);
            }
        }
        // Service gates break up the walls. Only mark an entry wide enough for armor.
        for(int i=0;i<p.b.bases.size();i++){
            Base a=p.b.bases.get(i);
            float x=p.sx(a.x),y=p.sy(a.y);
            if(!Scenery.visible(x,y,(a.wide+a.deep)*z))continue;
            int kind=Theater.kind(a,i);
            int paint=switch(kind){
                case 0,1,8,10 -> 0xcdac4936;
                case 2,4,6,7,11 -> 0xd0df9339;
                case 5,9 -> 0xc6368165;
                default -> 0xd034808e;
            };
            for(int s=-1;s<=1;s+=2){
                // Painted edge of the cargo strip along the inside of the perimeter.
                float rail=y+s*(a.deep-.4f)*z;
                g.fill(x-(a.w+1)*z,rail-.21f*z,2*(a.w+1)*z,.42f*z,fade(paint,.78f));
                if(z>6)for(int j=-a.w;j<=a.w;j+=2)g.fill(x+j*z,rail-.21f*z,.3f*z,.42f*z,0xaae6dcc5);
                for(int side=-1;side<=1;side+=2){
                    int row=a.y+s*(a.h+LANE),column=a.x+s*(a.w+LANE);
                    int gx=a.x+side*a.wide,gy=a.y+side*a.deep;
                    if(p.b.wide[p.b.cell(gx,row)])gate(g,p.sx(gx),p.sy(row),z*side,0,paint);
                    if(p.b.wide[p.b.cell(column,gy)])gate(g,p.sx(column),p.sy(gy),0,z*side,paint);
                }
                if(kind==3&&a.wide>=27&&z>=7){
                    // Painted mooring references line up with the two dropship pads.
                    float pad=x+s*Theater.FIELD*z;
                    g.stencil(s<0?"A1":"A2",pad,y+3.2f*z,1.8f*z,0xaf4d5658);
                    for(int k=-1;k<=1;k+=2){
                        g.fill(pad+k*6*z-.3f*z,y-1.75f*z,.6f*z,z*3.5f,paint);
                        for(int j=-1;j<=1;j++)g.fill(pad+k*6*z-.3f*z,y+(j-.1f)*z,.6f*z,.2f*z,0xc5efddac);
                    }
                }
            }
        }
    }
    static void gate(Canvas g,float x,float y,float dx,float dy,int paint){
        float z=Math.abs(dx+dy);
        if(!Scenery.visible(x,y,z*3))return;
        g.line(x-.5f*dx,y-.5f*dy,x+.42f*dx,y+.42f*dy,z*2.8f,0xbb333a3c);
        for(int s=-1;s<=1;s+=2){
            float u=x+1.32f*s*dy,v=y-1.32f*s*dx;
            g.line(u-.95f*dx,v-.95f*dy,u+.45f*dx,v+.45f*dy,Math.max(1,z*.4f),paint);
            if(z>=5)for(int i=0;i<3;i++){
                float d=(i+.5f)*.38f*s;
                g.line(x-.48f*dx+d*dy,y-.48f*dy-d*dx,x+.36f*dx+(d+.32f*s)*dy,y+.36f*dy-(d+.32f*s)*dx,.14f*z,0xbfe2d19e);
            }
        }
    }
    void footTraffic(Canvas g,TacticalPanel p){
        Battle b=p.b;
        float z=p.zoom;
        if(z<10||b.tick>=90)return;
        // Residential entrances have two cells of guaranteed clear pavement.
        // Keep the short walk local so nobody walks through a neighbouring wall.
        for(Block a:blocks){
            if(!Scenery.visible(p.sx(a.x),p.sy(a.y),(a.radius+2)*z))continue;
            FloorPlan f=b.building(b.slot(a.x,a.y));
            if(f==null)continue;
            for(int q:f.doors){
                int i=q%b.w,j=q/b.w;
                int dx=i==f.x?-1:i==f.x+f.w-1?1:0;
                int dy=j==f.y?-1:j==f.y+f.h-1?1:0;
                for(int k=0;k<(a.tile==14?1:2);k++){
                    int seed=q+73*k;
                    float t=(float)Math.sin(seed*5.5+time*(.78+.13*(seed%5)));
                    float walk=1.5f+t*.78f;
                    if(b.started)walk-=p.now/(9+seed%14);
                    if(walk<=.5f)continue;
                    float side=k==0?-.19f:.19f;
                    person(g,p.sx(i+.5f+walk*dx-side*dy),p.sy(j+.5f+walk*dy+side*dx),z,paint[seed%paint.length]);
                }
            }
        }
        // Civilians on the paved walkways enter shelter when the first wave lands.
        for(int j=0;j<b.bases.size();j++){
            Base site=b.bases.get(j);
            if(site.hp<=0)continue;
            float radius=(site.wide+2)*z;
            float cx=p.sx(site.x),cy=p.sy(site.y);
            if(cx+radius<0||cx-radius>1200||cy+radius<65||cy-radius>568)continue;
            int population=j==0||Theater.kind(site,j)==9?32:14;
            for(int i=0;i<population;i++){
                int seed=71*j+197*i;
                float phase=(seed%89/89f+time*(.032f+.006f*(i%6)))%1;
                float t=(i%2==0?phase:1-phase)-.5f;
                float offset=(site.w+1+.6f*(i%5))*z*(i%4<2?1:-1);
                float x=cx+offset,y=cy+t*1.8f*site.deep*z;
                if(b.started){
                    float escape=Math.min(1,p.now/(35f+seed%55));
                    if(escape==1)continue;
                    x+=(cx-x)*escape*.57f;
                    y+=(cy-y)*escape*.56f;
                }
                person(g,x,y,z,paint[seed%paint.length]);
            }
        }
    }
    static void person(Canvas g,float x,float y,float z,int color){
        float size=Math.max(1.25f,z*.135f);
        g.fill(x+size*.28f,y+size*.34f,size*1.13f,size*1.23f,0xb8111719);
        g.fill(x,y,size,size,color);
        g.fill(x+size*.24f,y-size*.27f,size*.53f,size*.52f,0xffe7ccaa);
    }

    /** Draw from the same edge and furniture grids used for the flow field. */
    static void building(Canvas g,TacticalPanel p,int cx,int cy,int tile,int tint){
        Battle b=p.b;
        FloorPlan f=b.building(b.slot(cx,cy));
        if(f==null)return;
        float z=p.zoom,x=p.sx(f.x),y=p.sy(f.y),w=f.w*z,h=f.h*z;
        if(x+w<0||x>1200||y+h<65||y>568)return;
        if(!f.open){
            int u=512*(tile%4),v=6144+512*(tile/4);
            float a=w*.175f,c=h*.225f;
            g.quad(x-a+.08f*w,y-c+.10f*h,w+2*a,h+2*c,0,u,v,512,512,0x92090e13);
            g.quad(x-a,y-c,w+2*a,h+2*c,0,u,v,512,512,tint);
            if((tile==14||tile==15)&&(cx*13+cy*7)%5<3){
                // Photovoltaics on the long roofs. A silver lip catches the light.
                float left=x+w*(tile==14?.12f:.085f),top=y+h*.19f;
                float wide=w*(tile==14?.28f:.17f);
                g.fill(left+.02f*w,top+.025f*h,wide,.59f*h,0x9f121d22);
                g.fill(left,top,wide,.59f*h,0xff879896);
                int count=z>=6?5:3;
                for(int i=0;i<count;i++){
                    float yy=top+h*.59f*i/count;
                    g.fill(left,yy,wide,h*.52f/count,i%2==0?0xff294451:0xff334e62);
                    if(z>9)g.fill(left,yy,wide,h*.009f,0xff98bdc9);
                }
                if(z>8)g.fill(left+.49f*wide,top,.01f*w,.59f*h,0xff768584);
            }
        }else{
            g.fill(x+z*.18f,y+z*.23f,w,h,0x9910191c);
            g.fill(x,y,w,h,0xff30393e);
            for(int j=0;j<f.h;j++)for(int i=0;i<f.w;i++){
                float a=x+i*z,c=y+j*z;
                int q=b.slot(f.x+i,f.y+j);
                boolean hall=i==f.w/2-1||i==f.w/2;
                int color=hall?0xff48535a:tile%3==0?0xff76695b:tile%3==1?0xff626864:0xff656871;
                g.fill(a+.4f,c+.4f,z-.8f,z-.8f,color);
                if((q*13%23)<7)g.fill(a,c,z,z,0x0d151009);
                if(hall)g.fill(a+(i==f.w/2?.87f:.10f)*z,c+.12f*z,.04f*z,z*.76f,0x9adab575);
                if(b.furniture[q]!=0)desk(g,a,c,z,b.furniture[q]);
            }
        }
        for(int j=0;j<f.h;j++)for(int i=0;i<f.w;i++){
            int q=b.slot(f.x+i,f.y+j);
            float a=x+i*z,c=y+j*z;
            if(i==0)trim(g,a,c,z,true,b.east[q-1],f.open);
            if(j==0)trim(g,a,c,z,false,b.south[q-b.w],f.open);
            if(f.open||i==f.w-1)trim(g,a+z,c,z,true,b.east[q],f.open);
            if(f.open||j==f.h-1)trim(g,a,c+z,z,false,b.south[q],f.open);
        }
    }
    static void trim(Canvas g,float x,float y,float z,boolean vertical,byte kind,boolean open){
        if(kind==0||!open&&kind!=FloorPlan.DOOR)return;
        float w=vertical?0:z,h=vertical?z:0,t=Math.max(2,z*.14f);
        if(kind==FloorPlan.DOOR){
            g.line(x,y,x+w,y+h,t*1.3f,0xff363e40);
            g.line(x+.11f*w,y+.11f*h,x+.89f*w,y+.89f*h,t*.72f,GOLD);
            for(float a=0;a<1;a+=.9f)
                g.fill(x+a*w-t*.5f,y+a*h-t*.5f,t+.1f*w,t+.1f*h,0xffcba364);
            return;
        }
        g.line(x+.35f*t,y+.53f*t,x+w+.35f*t,y+h+.53f*t,t*1.6f,0x96071117);
        g.line(x,y,x+w,y+h,t*1.4f,0xff19262e);
        g.line(x,y,x+w,y+h,t*.74f,kind==FloorPlan.WINDOW?0xff397386:0xffb3afa2);
        if(kind==FloorPlan.WINDOW)g.line(x+.09f*w,y+.09f*h,x+.91f*w,y+.91f*h,t*.35f,0xff8ffbff);
    }
    static void desk(Canvas g,float x,float y,float z,int type){
        g.fill(x+.04f*z,y+.08f*z,z,z,0x9909141b);
        g.fill(x,y,z,z,0xff252e31);
        if(type==1){
            // Opposed workstations, monitors and papers.
            for(int i=0;i<2;i++){
                float a=x+(.04f+i*.48f)*z;
                g.fill(a,y+.04f*z,.44f*z,.92f*z,0xffad8862);
                g.fill(a+.08f*z,y+.23f*z,.26f*z,.38f*z,INK);
                g.fill(a+.12f*z,y+.29f*z,.18f*z,.07f*z,0xff5fa1a1);
                g.fill(a+.05f*z,y+.7f*z,.16f*z,.18f*z,0xffded2b1);
            }
        }else if(type==2){
            for(int i=0;i<3;i++){
                float a=y+(.05f+i*.31f)*z;
                g.fill(x+.05f*z,a,.9f*z,.26f*z,0xff637276);
                g.fill(x+.08f*z,a,.84f*z,.035f*z,0xffacb3a7);
                g.fill(x+.36f*z,a+.15f*z,.27f*z,.05f*z,INK);
            }
        }else{
            for(int i=0;i<4;i++){
                float a=x+(.04f+.48f*(i%2))*z,c=y+(.04f+.48f*(i/2))*z;
                g.fill(a,c,.43f*z,.43f*z,0xff876047);
                g.fill(a+.05f*z,c+.05f*z,.33f*z,.33f*z,0xffbf9860);
                g.fill(a+.18f*z,c,.05f*z,.43f*z,0xff605040);
            }
        }
    }
    void structures(Canvas g,TacticalPanel p){
        for(Block a:blocks)building(g,p,a.x,a.y,a.tile,ROOFS[(a.x*17+a.y*7)%ROOFS.length]);
        for(Feature f:p.b.features)if(!f.rocks())building(g,p,f.x(),f.y(),14,ROOFS[(f.x()*17+f.y()*7)%ROOFS.length]);
        for(int i=0;i<p.b.bases.size();i++){
            Base site=p.b.bases.get(i);
            if(site.hp>0)building(g,p,site.x,site.y,Theater.kind(site,i),site.hp*2<site.max?0xffb9917b:WHITE);
        }
    }
}
