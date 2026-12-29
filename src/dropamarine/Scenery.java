package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;
import static dropamarine.Canvas.*;

/** Local battle damage. No references to campaign objects or use of the battle RNG. */
final class Scenery {
    final Battle b;
    final FireEffects fireEffects=new FireEffects();
    final District district;
    // Objects on the prop sheet. Sizes in cells when lying along x.
    static final int BOX=0,STACK=1,WALL=2,BARRIER=3,BAGS=4,CRATES=5,FUEL=6,GENERATOR=7,POST=8,LAMP=9,PIPES=10,PLANTER=11,
        SHED=12,NEST=13,TENT=14,HEDGEHOG=15,BARRELS=16,WATER=17,FENCE=18,BUNKER=19,CRASH=20,LIFTER=21,CAR=-1,TREE=-2;
    static final int[] WIDE={3,3,3,3,3,1,2,2,2,1,3,3, 3,3,3,1,1,2,3,3,12,6},DEEP={1,1,1,1,1,1,2,1,2,1,1,1, 2,3,2,1,1,2,1,3,6,3},
        TOUGH={2,3,1,1,1,1,1,1,2,1,2,1, 2,2,1,1,1,2,1,5,12,4};
    /** Solid objects stop everybody. The rest only stops infantry. */
    static final boolean[] SOLID={true,true,true,false,false,false,true,true,true,false,true,false,
        true,false,false,true,false,true,false,true,true,true};
    static final float[] TALL={.34f,.62f,.32f,.15f,.15f,.28f,.46f,.27f,.52f,.4f,.22f,.2f, .34f,.16f,.3f,.18f,.2f,.66f,.2f,.34f,.5f,.5f};
    static final class Prop {
        float x,y,angle,size,progress,speed;
        // Previous step, heading of the road, and current speed along it.
        float px,py,pangle,road,pace;
        // Side of the road, from -1 to 1, and how long the way ahead has been blocked.
        float lane,wait;
        int color,down=-1,turned=-99,kind=CAR,turn,hp=1,look,fuse=-1;
        // Half length beyond the first cell, and the cells it occupies.
        float reach;
        int[] cells={};
        District.Route route;
    }
    record Scar(float x,float y,float radius,float angle,int tile,int born){}
    final List<Prop> props=new ArrayList<>(),cars=new ArrayList<>();
    final List<Scar> ruins=new ArrayList<>();
    final Scar[] wrecks=new Scar[192];
    int wreck;
    final Scar[] pits=new Scar[768],tracks=new Scar[2560],bursts=new Scar[128];
    final int[] damage;
    int pit,track,burst;
    boolean dirty;
    Scenery(Battle b,District d){
        this.b=b;district=d;damage=new int[b.blocks.length];
        Random r=new Random(b.world.seed()*193L+17);
        for(District.Route route:d.traffic){
            for(int i=0;i<route.segments();i+=5){
                Prop p=new Prop();p.route=route;p.speed=1+r.nextFloat()*.45f;
                p.color=d.paint[r.nextInt(5)];p.look=r.nextInt(3);
                if(r.nextBoolean())p.speed=-p.speed;
                p.lane=Math.signum(p.speed);
                if(!place(p,i+.5f))continue;
                p.angle=heading(p);settle(p);p.pace=p.speed;
                boolean free=true;
                for(Prop q:cars)if(dist(p.x,p.y,q.x,q.y)<9)free=false;
                if(free){props.add(p);cars.add(p);}
            }
        }
        Works works=new Works(b,this,d,r);
        int biome=b.world.biome();
        if(biome==0||biome==4||biome==6){
            int firstTree=props.size();
            for(int i=0;i<b.w*b.h/330;i++){
                float x=ZONE+1+r.nextFloat()*(b.w-ZONE-16),y=r.nextFloat()*b.h,angle=r.nextFloat()*6;
                for(int j=0;j<12;j++){
                    x+=1.46f*Math.cos(angle);y+=1.46f*Math.sin(angle);
                    float a=x+r.nextFloat(),c=y+r.nextFloat();
                    if(a<ZONE||a>b.w-12||c<2||c>b.h-2||!b.wide[b.cell(a,c)])continue;
                    boolean road=false;
                    for(Theater.Road s:d.roads)if(dist(a,c,s.x(),s.y())<sq(s.width()+1)){road=true;break;}
                    if(!road)add(a,c,r.nextFloat()*6,.49f+r.nextFloat()*.88f,r);
                }
            }
            // Keep the entire paved compound clear, especially the landing pads.
            // Trim after growth so each grove stays deterministic across districts.
            props.subList(firstTree,props.size()).removeIf(p->works.inside(p.x,p.y));
        }
    }
    void add(float x,float y,float angle,float size,Random r){
        if(x<1||y<1||x>=b.w-1||y>=b.h-1||b.blocks[b.cell(x,y)]!=0||b.soft[b.cell(x,y)]!=0)return;
        Prop p=new Prop();p.x=p.px=x;p.y=p.py=y;p.angle=p.pangle=angle;p.size=size;
        p.kind=size>0?TREE:CAR;p.look=r.nextInt(3);p.color=district.paint[r.nextInt(5)];
        if(size==0){
            // A parked vehicle is an obstacle like any other.
            float c=(float)Math.cos(angle)*.42f,n=(float)Math.sin(angle)*.42f;
            int front=b.cell(x+c,y+n),back=b.cell(x-c,y-n);
            if(b.blocks[front]!=0||b.blocks[back]!=0||b.soft[front]!=0||b.soft[back]!=0)return;
            p.cells=front==back?new int[]{front}:new int[]{front,back};p.reach=.35f;
            for(int q:p.cells)b.soft[q]=1;
        }
        props.add(p);
    }
    void lamp(float x,float y,float angle){
        if(x<1||y<1||x>=b.w-1||y>=b.h-1||b.blocks[b.cell(x,y)]!=0||b.soft[b.cell(x,y)]!=0)return;
        Prop p=new Prop();p.kind=LAMP;p.x=p.px=x;p.y=p.py=y;p.color=0xffd8d3c8;
        // The arm hangs over the road. Only two headings are baked, so turn the sprite.
        p.angle=p.pangle=angle;props.add(p);
    }
    void sweep(float x,float y,float radius){
        for(Prop p:props)if(p.kind!=TREE&&p.route==null&&dist(x,y,p.x,p.y)<radius*radius)free(p);
        props.removeIf(p->p.route==null&&dist(x,y,p.x,p.y)<radius*radius);
        b.clearances();
    }
    void free(Prop p){
        for(int q:p.cells){if(p.kind>=0&&SOLID[p.kind])b.blocks[q]=0;else b.soft[q]=0;}
        if(p.cells.length>0)dirty=true;
        p.cells=new int[0];
    }
    /** Squared distance from a point to the spine of an object. */
    static float gap(Prop p,float x,float y){
        float c=(float)Math.cos(p.angle),n=(float)Math.sin(p.angle),dx=x-p.x,dy=y-p.y;
        float t=Math.max(-p.reach,Math.min(p.reach,dx*c+dy*n));
        return sq(dx-c*t)+sq(dy-n*t);
    }
    boolean place(Prop p,float progress){
        if(progress<0||progress>=p.route.segments())return false;
        int i=(int)progress;
        Theater.Road a=district.roads.get(p.route.index()+i);
        float dx=a.ex()-a.x(),dy=a.ey()-a.y(),t=progress-i,side=p.lane*.24f*a.width()/(float)Math.sqrt(dx*dx+dy*dy+.01f);
        float x=a.x()+dx*t-side*dy,y=a.y()+dy*t+side*dx;
        if(x<1||y<1||x>b.w-1||y>b.h-1||b.blocks[b.cell(x,y)]!=0)return false;
        p.x=x;p.y=y;p.progress=progress;
        p.road=(float)Math.atan2(dy,dx);
        return true;
    }
    static void settle(Prop p){p.px=p.x;p.py=p.y;p.pangle=p.angle;}
    static float heading(Prop p){return p.road+(p.speed<0?(float)Math.PI:0);}
    /** Cars brake, swing round and pull away again. They never flip or start at full speed. */
    void drive(Prop p,float dt,boolean brake){
        float x=p.x,y=p.y,angle=p.angle,progress=p.progress,lane=p.lane,before=room(p);
        brake|=queue(p);
        float error=wrap(heading(p)-p.angle);
        p.angle=wrap(p.angle+Math.max(-3*dt,Math.min(3*dt,error)));
        float face=Math.max(0,(float)Math.cos(error));
        p.pace+=((brake?0:p.speed*face)-p.pace)*Math.min(1,dt*5);
        // Keep to the right, also when coming back from the end of the road.
        float side=Math.signum(p.speed)-p.lane;
        if(!brake||p.wait>0)p.lane+=Math.max(-.9f*dt,Math.min(.9f*dt,side));
        // No room to change lanes here, so do it further along.
        if(side!=0&&!place(p,p.progress))p.lane=lane;
        if(Math.abs(p.pace)>.02f&&!place(p,p.progress+dt*p.pace)){
            if(p.pace*p.speed>0)p.speed=-p.speed;
            p.pace=0;
        }
        float after=room(p);
        boolean stuck=after<BUMPER&&after<before;
        if(stuck){
            // Never into another car. Stay exactly where it was.
            p.x=x;p.y=y;p.angle=angle;p.progress=progress;p.lane=lane;p.pace=0;
        }
        p.wait=stuck||brake?p.wait+dt:0;
        // Turn back when the road stays blocked.
        if(p.wait>3+p.look*.7f){p.wait=0;p.speed=-p.speed;}
    }
    /** Two circles stand for each car. Below this distance between their centres, bodies would touch. */
    static final float BUMPER=.74f;
    static float room(Prop p,Prop q){
        float best=99;
        for(int i=-1;i<=1;i+=2)for(int j=-1;j<=1;j+=2)
            best=Math.min(best,dist(p.x+i*.33f*(float)Math.cos(p.angle),p.y+i*.33f*(float)Math.sin(p.angle),
                q.x+j*.33f*(float)Math.cos(q.angle),q.y+j*.33f*(float)Math.sin(q.angle)));
        return (float)Math.sqrt(best);
    }
    float room(Prop p){
        float best=99;
        for(Prop q:cars)if(q!=p&&dist(p.x,p.y,q.x,q.y)<6)best=Math.min(best,room(p,q));
        return best;
    }
    /** Something on wheels, or its wreck, is close ahead. */
    boolean queue(Prop p){
        float c=(float)Math.cos(p.angle),n=(float)Math.sin(p.angle);
        for(Prop q:cars){
            float dx=q.x-p.x,dy=q.y-p.y,ahead=dx*c+dy*n;
            if(q!=p&&ahead>0&&ahead<2.3f&&Math.abs(dy*c-dx*n)<.8f)return true;
        }
        return false;
    }
    void idle(float dt){
        dt=Math.min(dt,.05f);
        for(Prop p:cars)if(p.down<0){drive(p,dt,false);settle(p);}
    }
    void tick(){
        boolean armor=false;
        for(Unit u:b.units)if(u!=null&&u.hp>0&&u.type>=2){
            armor=true;
            if(u.type==2&&(int)u.ride!=(int)u.pride)
                tracks[track++%tracks.length]=new Scar(u.x,u.y,0,u.hull,0,b.tick);
        }
        for(Prop p:props){
            if(p.down>=0||p.route==null&&(!armor||p.kind>=0&&SOLID[p.kind]))continue;
            settle(p);
            boolean brake=false;
            float closest=9;
            int x=(int)p.x,y=(int)p.y;
            outer:for(int j=Math.max(0,y-3);j<=Math.min(b.h-1,y+3);j++)
                for(int i=Math.max(0,x-3);i<=Math.min(b.w-1,x+3);i++)
                    for(int k=b.head[b.slot(i,j)];k>=0;k=b.next[k]){
                        Unit u=b.units[k];
                        if(u.hp<=0)continue;
                        float dx=p.x-u.x,dy=p.y-u.y;
                        if(p.route!=null&&dx*dx+dy*dy<closest){
                            closest=dx*dx+dy*dy;
                            brake=closest<3;
                            float way=heading(p);
                            if(b.tick-p.turned>40&&dx*Math.cos(way)+dy*Math.sin(way)<0){
                                p.speed=-p.speed;p.turned=b.tick;
                            }
                        }
                        if(u.type<2){
                            // A moving car shoulders people aside.
                            if(p.route!=null&&Math.abs(p.pace)>.1f){
                                float c=(float)Math.cos(p.angle),n=(float)Math.sin(p.angle),side=n*dx-c*dy;
                                if(Math.abs(dx*c+dy*n)<.95f&&Math.abs(side)<.55f){
                                    float push=(side<0?-1:1)*.09f,nx=u.x-n*push,ny=u.y+c*push;
                                    if(b.open(b.cell(nx,ny),false)){u.x=nx;u.y=ny;}
                                }
                            }
                            continue;
                        }
                        if(p.kind>=0&&SOLID[p.kind])continue;
                        float c=(float)Math.cos(u.hull),s=(float)Math.sin(u.hull);
                        float ax=(float)Math.cos(p.angle)*p.reach,ay=(float)Math.sin(p.angle)*p.reach;
                        boolean hit=false;
                        for(int e=-1;e<=1&&!hit;e++){
                            float ex=dx+ax*e,ey=dy+ay*e;
                            hit=u.type==2?Math.abs(ex*c+ey*s)<1.35f&&Math.abs(ey*c-ex*s)<.95f:ex*ex+ey*ey<sq(RADIUS[u.type]*.8f+.2f);
                        }
                        if(hit){
                            // Riding over an obstacle costs momentum.
                            if(p.kind!=TREE&&p.kind!=LAMP)u.speed*=.55f;
                            breakProp(p,u.hull);break outer;
                        }
                    }
            if(p.down<0&&p.route!=null)drive(p,1f/HZ,brake);
        }
        for(int i=0;i<fuses.size();i++){
            Prop p=fuses.get(i);
            if(b.tick<p.fuse)continue;
            fuses.remove(i--);
            detonate(p);
        }
        if(dirty){b.clearances();dirty=false;}
    }
    final List<Prop> fuses=new ArrayList<>();
    void breakProp(Prop p,float angle){
        if(p.down>=0||p.fuse>=0)return;
        if(p.kind==FUEL){p.fuse=b.tick+3+(int)(p.x+p.y)%4;fuses.add(p);return;}
        p.down=b.tick;settle(p);free(p);
        if(p.kind==TREE||p.kind==LAMP)p.angle=p.pangle=angle;
        else if(p.kind==CAR)boom(p.x,p.y,2.4f);
        else if(p.kind==GENERATOR||p.kind==BARRELS)boom(p.x,p.y,2.7f);
        else if(p.kind==CRASH){boom(p.x-3,p.y,5);boom(p.x+3,p.y+.6f,4.4f);}
        else if(p.kind==LIFTER){boom(p.x,p.y,4.6f);smash(p.x,p.y,4);}
    }
    /** Fuel goes up with everything around it. Neighbouring tanks follow a moment later. */
    void detonate(Prop p){
        p.down=b.tick;free(p);
        b.noise(Weapon.FUEL,p.x,p.y);
        // The fuel recording includes the initial blast. Both flashes share it.
        flare(p.x,p.y,5.6f);flare(p.x+.7f,p.y-.5f,3.4f);
        pits[pit%pits.length]=new Scar(p.x,p.y,2.5f,pit*2.4f,pit%3,b.tick);pit++;
        smash(p.x,p.y,3.6f);
        for(Unit u:b.units)if(u!=null&&u.hp>0){
            float d=(float)Math.sqrt(dist(p.x,p.y,u.x,u.y));
            if(d<4)b.hit(u,(int)(260*(1-d/5)));
        }
    }
    void destroyArmor(Unit u){
        // The type and side select the hull that is left to burn.
        wrecks[wreck++%wrecks.length]=new Scar(u.x,u.y,(u.type==2?1.55f:1.28f)*RADIUS[u.type],u.hull,u.team+2*u.type,b.tick);
        boom(u.x,u.y,2.7f);smash(u.x,u.y,2);
    }
    void boom(float x,float y,float r){
        b.noise(r<2.2f?Weapon.BURST:Weapon.BLAST,x,y);
        flare(x,y,r);
    }
    /** A small warhead: a flash and some damage to what stands there, but no crater. */
    void pop(float x,float y,float r){
        flare(x,y,r);
        if(r>.5f){b.noise(Weapon.BURST,x,y);smash(x,y,.9f);}
    }
    void flare(float x,float y,float r){
        bursts[burst%bursts.length]=new Scar(x,y,r,burst*2.4f,0,b.tick);
        burst++;b.blasts++;
    }
    void collapse(int x,int y,int w,int h){
        b.noise(Weapon.COLLAPSE,x,y);
        ruins.add(new Scar(x,y,(w+h)*.84f,x+y,3,b.tick));
        boom(x,y,Math.min(9,w+h));
        smash(x,y,Math.max(w,h)+1);
    }
    void smash(float x,float y,float radius){
        for(int i=0;i<props.size();i++){
            Prop p=props.get(i);
            if(p.down<0&&p.fuse<0&&gap(p,x,y)<radius*radius&&--p.hp<=0)breakProp(p,(float)Math.atan2(p.y-y,p.x-x));
        }
    }
    void impact(float x,float y){
        boom(x,y,1.15f);
        pits[pit%pits.length]=new Scar(x,y,1+pit%4*.12f,pit*2.4f,pit%3,b.tick);pit++;
        smash(x,y,1.6f);
        for(int i=district.blocks.size()-1;i>=0;i--){
            District.Block a=district.blocks.get(i);
            if(damage(x,y,a.x(),a.y(),a.radius(),a.radius()))district.blocks.remove(i);
        }
        for(int i=b.features.size()-1;i>=0;i--){
            Feature a=b.features.get(i);
            if(a.rocks()?breakRidge(a,x,y):damage(x,y,a.x(),a.y(),a.rx(),a.ry()))b.features.remove(i);
        }
    }
    /** A shell in the notch beside a ridge must not clear unrelated cover in the same rectangle. */
    boolean breakRidge(Feature f,float x,float y){
        if(Math.abs(x-f.x())>f.rx()+1||Math.abs(y-f.y())>f.ry()+1)return false;
        boolean hit=false;
        for(int j=(int)y-1;j<=(int)y+1&&!hit;j++)for(int i=(int)x-1;i<=(int)x+1;i++){
            if(Terrain.contains(f,i,j)&&dist(x,y,i+.5f,j+.5f)<sq(1.5f)){hit=true;break;}
        }
        if(!hit||++damage[b.slot(f.x(),f.y())]<2*Math.min(f.rx(),f.ry()))return false;
        for(int j=f.y()-f.ry();j<f.y()+f.ry();j++)for(int i=f.x()-f.rx();i<f.x()+f.rx();i++){
            int q=b.slot(i,j);
            if(b.rock[q]&&Terrain.contains(f,i,j)){b.rock[q]=false;b.blocks[q]=0;}
        }
        dirty=true;
        collapse(f.x(),f.y(),f.rx(),f.ry());
        return true;
    }
    boolean damage(float x,float y,int cx,int cy,int w,int h){
        if(Math.abs(x-cx)>w+1||Math.abs(y-cy)>h+1)return false;
        if(++damage[b.slot(cx,cy)]<2*Math.min(w,h))return false;
        b.collapse(b.building(b.slot(cx,cy)));
        b.stamp(cx,cy,w,h,0);dirty=true;collapse(cx,cy,w,h);return true;
    }

    static boolean visible(float x,float y,float pad){
        return x>=-pad&&y>=65-pad&&x<=1200+pad&&y<=568+pad;
    }
    void marks(Canvas g,TacticalPanel p,Scar[] list,boolean tread){
        float z=p.zoom;
        for(Scar a:list){
            if(a==null)break;
            float x=p.sx(a.x),y=p.sy(a.y);
            if(!visible(x,y,2*z))continue;
            if(tread){
                float dx=z*.37f*(float)Math.sin(a.angle),dy=.37f*z*(float)Math.cos(a.angle);
                for(int s=-1;s<=1;s+=2)
                    g.quad(x-.17f*z+s*dx,y-.075f*z-s*dy,.34f*z,.15f*z,a.angle,1013,5,4,4,0x48221610);
            }else{
                float r=a.radius*z;
                g.quad(x-r,y-r,r*2,r*2,a.angle,160*a.tile,144,160,160,WHITE);
            }
        }
    }
    void ground(Canvas g,TacticalPanel p){
        float z=p.zoom;
        district.markings(g,p);
        // Paint stays on the concrete after the tanks have gone up.
        for(Prop a:props)if(a.kind==FUEL){
            float x=p.sx(a.x),y=p.sy(a.y);
            if(!visible(x,y,3*z))continue;
            g.fill(x-1.23f*z,y-1.23f*z,2.46f*z,2.46f*z,0xbe73351f);
            for(int s=-1;s<=1;s+=2){
                g.fill(x-1.23f*z,y+s*1.16f*z-.08f*z,2.46f*z,.16f*z,0xffda9d44);
                if(z>=5)for(int i=-2;i<=2;i++)
                    g.line(x+(1.10f*s-.18f)*z,y+(.47f*i+.18f)*z,
                        x+(1.10f*s+.18f)*z,y+(.47f*i-.18f)*z,.19f*z,0xffe8ae55);
            }
        }
        if(z>=9)marks(g,p,tracks,true);
        marks(g,p,pits,false);
        for(Scar a:ruins){
            float x=p.sx(a.x),y=p.sy(a.y),r=a.radius*z;
            if(!visible(x,y,r))continue;
            Theater.effect(g,4,x,y,r*1.35f,WHITE);
            g.quad(x-r,y-r,2*r,2*r,a.angle,480,144,160,160,WHITE);
            if(b.tick-a.born<420)Theater.smoke(g,x,y,2*z,Math.max(0,p.now-a.born));
        }
        for(Scar a:wrecks){
            if(a==null)break;
            float x=p.sx(a.x),y=p.sy(a.y);
            if(!visible(x,y,3*z))continue;
            // The turret or torso is thrown clear and comes to rest askew.
            float fall=Math.min(1,Math.max(0,p.now-a.born)/9);fall*=2-fall;
            int team=a.tile&1,type=a.tile/2;
            if(type==2){
                TacticalPanel.armor(g,x,y,a.radius*z,a.angle,0,team,0xff51423c);
                TacticalPanel.armor(g,x+.35f*z*fall,y+.25f*z*fall,1.337f*a.radius*z,a.angle+1.23f*fall,1,team,0xff584134);
            }else{
                TacticalPanel.legs(g,x,y,a.radius*z,a.angle,type,2,team,0xff463a35);
                TacticalPanel.torso(g,x+.3f*z*fall,y+.37f*z*fall,a.radius*z*(1-.08f*fall),a.angle+.9f*fall,type,team,0xff584134);
            }
            if(b.tick-a.born<360)Theater.smoke(g,x,y,.65f*z,Math.max(0,p.now-a.born));
        }
        float t=b.started?Math.min(1,p.elapsed*HZ):1;
        // One pass per sheet and a last one for light and smoke, or every object costs a texture switch.
        for(int pass=0;pass<4;pass++)for(Prop a:props)
            if(a.kind!=TREE&&(pass==3||pass==(a.kind>=CRASH?2:a.kind>=SHED?1:0)))object(g,p,a,t,pass==3);
        for(Prop a:props){
            float x=p.sx(a.x),y=p.sy(a.y);
            if(a.kind!=TREE||!visible(x,y,3*z))continue;
            boolean dead=a.down>=0;
            int tile=b.world.biome()==4?800:640;
            float r=z*a.size;
            if(dead){
                float fall=Math.min(1,Math.max(0,p.now-a.down)/12);fall*=fall;
                float dx=r*1.72f*fall*(float)Math.cos(a.angle),dy=r*1.72f*fall*(float)Math.sin(a.angle);
                g.line(x,y,x+dx,y+dy,.2f*r,0xff433324);
                x+=dx;y+=dy;r*=1-.44f*fall;
            }
            g.quad(x-.4f*r,y-.14f*r,2*r,2*r,a.angle,tile,144,160,160,0x840d101a);
            g.quad(x-r,y-r,2*r,2*r,a.angle,tile,144,160,160,dead?0xff706359:WHITE);
        }
    }
    static final int SHEET=20480,HANGAR=24576;
    void object(Canvas g,TacticalPanel p,Prop a,float t,boolean glow){
        float z=p.zoom,x=p.sx(TacticalPanel.mix(a.px,a.x,t)),y=p.sy(TacticalPanel.mix(a.py,a.y,t));
        if(!visible(x,y,(a.kind>=CRASH?9:3)*z))return;
        boolean dead=a.down>=0;
        float age=dead?Math.max(0,p.now-a.down):0;
        // Rubble bursts outward for a moment.
        float r=dead?1+.14f*Math.max(0,1-age/7):1,turn=0;
        int u,v,size=256;
        float tall;
        if(a.kind==CAR){
            float angle=TacticalPanel.swing(a.pangle,a.angle,t);
            int dir=Math.round(angle/TacticalPanel.NOTCH);
            turn=angle-dir*TacticalPanel.NOTCH;
            u=(dir&15)*128;v=SHEET+(dead?3:a.look)*128;size=128;r*=z;tall=.17f;
        }else{
            if(a.kind==LAMP){
                int dir=Math.round(a.angle/1.5707963f);
                turn=a.angle-(dir&1)*1.5707963f;a.turn=dir&1;
            }
            u=(a.kind%2*4+(dead?2:0)+a.turn)*256;v=a.kind>=SHED?22528+(a.kind-SHED)/2*256:SHEET+512+a.kind/2*256;r*=2*z;tall=TALL[a.kind];
        }
        if(a.kind>=CRASH){
            // The dropship that did not make it keeps smouldering until somebody finishes it off.
            boolean crash=a.kind==CRASH;
            size=crash?1024:512;u=crash||!dead?1024:1536;v=HANGAR+(crash?0:1024);r*=crash?4:2;
        }
        if(dead)tall*=.25f;
        // A low sun: tall things throw long shadows.
        if(!glow&&z>=6)for(int i=1;i<=2;i++)
            g.quad(x-r+tall*z*i*.8f,y-r+tall*z*i,2*r,2*r,turn,u,v,size,size,0x660a0d14);
        if(!glow){
            g.quad(x-r,y-r,2*r,2*r,turn,u,v,size,size,dead&&a.kind==CAR?0xffc9beb4:dead&&a.kind==CRASH?0xff5d5450:a.color);
            return;
        }
        if(a.kind==CRASH)for(int i=0;i<2;i++)Theater.smoke(g,x+(i*7-4)*z,y-z,z*(dead?1.7f:1.1f),p.air()+i*33);
        if(!dead){
            if(a.kind==CAR&&a.route!=null&&z>7){
                // Brake lights reveal queues and oncoming traffic before the landing.
                float angle=TacticalPanel.swing(a.pangle,a.angle,t);
                float dx=(float)Math.cos(angle)*z,dy=(float)Math.sin(angle)*z;
                boolean brake=Math.abs(a.pace)<Math.abs(a.speed)*.75f;
                for(int side=-1;side<=1;side+=2){
                    float lx=x-side*.23f*dy,ly=y+side*.23f*dx;
                    Theater.effect(g,0,lx+.65f*dx,ly+.65f*dy,.27f*z,0xc4ffeab8);
                    Theater.effect(g,0,lx-.64f*dx,ly-.64f*dy,(brake?.42f:.23f)*z,brake?0xfaff4624:0x9cc43a1e);
                }
            }
            if(a.kind==FUEL&&a.fuse>=0)Theater.effect(g,0,x,y,1.6f*z,0xeaff6218);
            if(a.kind==LAMP&&z>=5){
                float lx=x+(float)Math.cos(a.angle)*.5f*z,ly=y+(float)Math.sin(a.angle)*.5f*z-.5f*z;
                Theater.effect(g,0,lx,ly,z*1.5f,0x66ffb45a);
            }
            return;
        }
        if(age<30){
            float k=age/30;
            for(int i=-1;i<=1;i++){
                float d=(a.reach*.8f*i)*z,c=(float)Math.cos(a.angle),n=(float)Math.sin(a.angle);
                Theater.effect(g,1,x+d*c+i*k*z*.5f,y+d*n-k*z*.8f,z*(.5f+1.3f*k),fade(0xd0d8c9b2,1-k));
            }
        }
        float burn=a.kind==FUEL||a.kind==LIFTER?900:a.kind==GENERATOR||a.kind==BARRELS?420:a.kind==CAR?260:0;
        if(age<burn)Theater.smoke(g,x,y,z*(a.kind==LIFTER?1.4f:a.kind==FUEL?1.05f:.58f),age);
    }
    void fire(Canvas g,TacticalPanel p){
        fireEffects.draw(g,p);
        float z=p.zoom;
        for(Scar a:bursts){
            if(a==null)break;
            float t=(p.now-a.born)/(a.radius>2?43f:21f);
            if(t<0||t>=1)continue;
            float x=p.sx(a.x),y=p.sy(a.y),r=a.radius*z;
            if(!visible(x,y,r*2))continue;
            int frame=(int)(t*32);
            float size=r*(.65f+t*.7f);
            if(t<.45f){
                int alpha=(int)(210*(1-t/.45f))<<24;
                Theater.effect(g,0,x,y,r*2,alpha|0xffbb52);
                Theater.effect(g,3,x,y,r*(.4f+2*t),alpha|0xffe2ad);
            }
            float lift=r*t*t;
            g.quad(x-size+lift*.42f,y-size-lift,size*2,size*2,0,frame%8*256,12288+frame/8*256,256,256,WHITE);
            if(a.radius>2){
                for(int i=0;i<5;i++){
                    float dx=(float)Math.cos(i*2.4+a.angle),dy=(float)Math.sin(i*2.4+a.angle);
                    float d=r*(float)Math.sqrt(t)*1.2f,w=r*(.25f+t*.65f);
                    g.quad(x+dx*d-w,y+dy*d-w-lift,w*2,w*2,i,frame%8*256,13312+frame/8*256,256,256,0xafffe6c1);
                }
            }
        }
        for(Scar a:bursts){
            if(a==null)break;
            float t=(p.now-a.born)/24f,x=p.sx(a.x),y=p.sy(a.y),r=a.radius*z;
            if(t<0||t>=1||!visible(x,y,2*r)||z<7)continue;
            for(int i=0;i<(a.radius>2?19:6);i++){
                float dx=(float)Math.cos(i*2.4+a.angle),dy=(float)Math.sin(i*2.4+a.angle);
                float d=r*(.6f+.28f*(i%5))*t;
                float u=x+dx*d,v=y+dy*d-r*t*(1-t)*2;
                g.line(u,v,u-dx*r*.079f,v-dy*r*.079f,Math.max(1,z*.067f),t<.48f?0xffffbf54:0xff362820);
            }
        }
    }
}
