package dropamarine;

import static dropamarine.Battle.*;
import static dropamarine.Canvas.*;
import static dropamarine.Theater.effect;
import static dropamarine.Weapon.*;

/** Small, short-lived effects, driven by simulation time even in a tactical pause. */
final class FireEffects {
    // Most hits need no extra draw. Pulse bolts used to vanish on contact,
    // while a machine gun hitting plate looked identical to one hitting dirt.
    private static final class Hit {
        float x,y,angle;
        int born,color;
        boolean plate;
    }
    private final Hit[] hits=new Hit[192];
    private int next;
    void contact(Battle b,Round r,Unit target){
        boolean plate=target!=null&&target.type>=2;
        if(r.w.kind!=PULSE&&!(r.w.kind==BULLET&&plate))return;
        Hit h=hits[next];
        if(h==null)hits[next]=h=new Hit();
        next=(next+1)%hits.length;
        h.born=b.tick;h.plate=plate;
        h.x=r.ex;h.y=r.ey;
        h.color=TacticalPanel.glow(r.w,r.team);
        if(plate){
            // Glance off the near edge of the hull, on the incoming axis.
            h.angle=(float)Math.atan2(r.y-r.ey,r.x-r.ex);
            float rim=RADIUS[target.type]*.61f;
            h.x=target.x+rim*(float)Math.cos(h.angle);
            h.y=target.y+rim*(float)Math.sin(h.angle);
        }
    }
    void draw(Canvas g,TacticalPanel p){
        float z=p.zoom;
        if(z<11)return;
        for(Hit h:hits){
            if(h==null)break;
            float age=p.now-h.born;
            if(age<0||age>=6)continue;
            float x=p.sx(h.x),y=p.sy(h.y);
            if(!Scenery.visible(x,y,z))continue;
            float t=age/6,light=1-t;
            if(age<3){
                float radius=z*(h.plate?.34f:.19f);
                effect(g,0,x,y,radius,fade(h.color,light));
                effect(g,2,x,y,radius*.62f,fade(WHITE,light));
            }
            if(!h.plate||z<17)continue;
            for(int i=0;i<3;i++){
                float angle=h.angle+(i-1)*.95f+.34f*(float)Math.sin(h.born*7+i);
                float d=z*(.42f+.15f*i),dx=d*(float)Math.cos(angle),dy=d*(float)Math.sin(angle);
                float tail=Math.max(0,t-.22f),fall=z*t*(t-.6f)*.34f;
                g.line(x+dx*tail,y+dy*tail+fall,x+dx*t,y+dy*t+fall,Math.max(1,z*.034f),fade(0xffffda8d,light));
            }
        }
    }

    /** Short muzzle pulse. Coaxial fire and cannon fire have different
     * positions and lifetimes even when both fire during the same step. */
    static void flash(Canvas g,Weapon w,Unit u,float angle,float age,float x,float y,float z){
        boolean cannon=w.kind==SHELL,coax=w.id==8,foot=u.type<2;
        float size=z*(foot?.22f:coax?.18f:cannon?.85f:.51f);
        float c=(float)Math.cos(angle),s=(float)Math.sin(angle);
        if(z>=15&&age<10&&!foot&&!coax&&(cannon||w.kind==BULLET)){
            float t=age*.1f;
            effect(g,1,x+size*t*(c*.7f+.3f),y+size*t*(s*.7f-.5f),
                size*(.34f+.65f*t),fade(0x8bdfcebf,1-t));
        }
        float power=1-age/(cannon?3.5f:foot||coax?1.65f:2.35f);
        if(power<=0)return;
        int color=TacticalPanel.glow(w,u.team);
        float length=size*(.5f+.5f*power);
        effect(g,0,x,y,length*1.22f,fade(color,power));
        if(w.kind==BULLET||cannon){
            g.line(x,y,x+c*length,y+s*length,Math.max(1,length*.18f),fade(0xffffebba,power));
            if(cannon&&z>=12)for(int side=-1;side<=1;side+=2)
                g.line(x,y,x+(c*.15f-s*side*.45f)*length,y+(s*.15f+c*side*.45f)*length,
                    length*.12f,fade(0xffffbc67,power*.84f));
        }
        if(z>=12)effect(g,2,x,y,length*.55f,fade(WHITE,power));
    }

    /** Keep the wake short and close to the actual line of fire. The
     * infantry rocket flies straight. A guided round only bends slightly. */
    static void missile(Canvas g,Round r,float x,float y,float dx,float dy,float t,float z){
        float d=(float)Math.sqrt(dx*dx+dy*dy);
        if(d<.01f)return;
        float ux=dx/d,uy=dy/d;
        float bend=r.type<2?0:r.lean*Math.min(z*1.35f,d*.15f);
        float side=4*bend*t*(1-t),slope=4*bend*(1-2*t)/d;
        float px=x+dx*t-uy*side,py=y+dy*t+ux*side;
        float norm=(float)Math.sqrt(1+slope*slope),vx=(ux-uy*slope)/norm,vy=(uy+ux*slope)/norm;
        float age=t*r.eta;
        float size=z*(r.type<2?.095f:r.type==3?.14f:.19f);
        if(z>=12){
            if(age<7)effect(g,1,x,y,z*(.18f+.055f*age),fade(0xaac9c2b0,1-age/7));
            for(int i=1;i<=7;i++){
                float q=t-i*.32f*z/d;
                if(q<0)break;
                float offset=4*bend*q*(1-q);
                effect(g,1,x+dx*q-uy*offset,y+dy*q+ux*offset-i*.016f*z,
                    z*(.08f+.032f*i),fade(0xffdbd8ce,.52f-i*.065f));
            }
        }
        float width=Math.max(1.25f,size*.5f);
        float rearX=px-vx*size,rearY=py-vy*size;
        float flame=size*(1.85f+.28f*(float)Math.sin(age*2.3f))*(1-.6f*t);
        g.line(rearX-vx*flame,rearY-vy*flame,rearX,rearY,width*.82f,0xffffad45);
        effect(g,0,rearX,rearY,Math.max(2,size*1.4f),0xffffba65);
        g.line(rearX,rearY,px+vx*size,py+vy*size,width,0xffece7d7);
        g.line(px+vx*size*.4f,py+vy*size*.4f,px+vx*size,py+vy*size,width,r.team==0?0xff42c2d3:0xffea6337);
    }
    static void damage(Canvas g,Unit u,float x,float y,float hull,float r,float now){
        float severity=1-3f*u.hp/HP[u.type];
        if(severity<=0)return;
        float cos=(float)Math.cos(hull),sin=(float)Math.sin(hull);
        float rear=u.type==2?.84f:.48f,side=(u.id%2==0?.45f:-.45f);
        x-=r*(rear*cos+side*sin);y-=r*(rear*sin-side*cos);
        // A small exhaust leak, deliberately distinct from a burning wreck.
        for(int i=0;i<3;i++){
            float t=((now+7*u.id+i*10)%30)/30;
            float drift=t*u.speed*.6f;
            effect(g,1,x+r*(.48f*t-drift*cos),y-r*(t+drift*sin),
                r*(.21f+t*.5f),fade(0xd02b2d32,(1-t)*Math.min(1,t*10)*(.4f+.6f*severity)));
        }
    }
}
