package dropamarine;

import static dropamarine.Battle.*;
import static dropamarine.Canvas.*;
import static dropamarine.TacticalPanel.*;

/** One reusable pose per panel. Parts, hardpoints and flashes share the sixteen
 * orthographic headings and camera tilt used by the model baker. */
final class UnitPose {
    private static final float CYCLE=(float)(Math.PI*2);
    private static final int SHADE=0x72030b16;
    private float ride,hull,angle,recoil,bx,by;

    // Project a point on the baked model, then apply the sprite's residual turn.
    private float x,y,fx,fy,sx,sy,ux,uy;
    private void mount(float x,float y,float r,float yaw){
        float face=Math.round(yaw/NOTCH)*NOTCH,rest=yaw-face;
        float c=(float)Math.cos(face),s=(float)Math.sin(face);
        float a=(float)Math.cos(rest)*r,b=(float)Math.sin(rest)*r;
        this.x=x;this.y=y;
        fx=a*c-b*s*.887f;fy=b*c+a*s*.887f;
        sx=-a*s-b*c*.887f;sy=-b*s+a*c*.887f;
        ux=b;uy=-a;
    }
    float px(float ahead,float side,float lift){return x+fx*ahead+sx*side+ux*lift;}
    float py(float ahead,float side,float lift){return y+fy*ahead+sy*side+uy*lift;}
    private void strip(Canvas g,float ahead,float side,float lift,float length,float width,int color){
        float start=ahead-length*.5f,end=ahead+length*.5f;
        g.line(px(start,side,lift),py(start,side,lift),px(end,side,lift),py(end,side,lift),width,color);
    }
    /** Reuse the steel collar and sleeve from the horizontal walker barrel. */
    private void tube(Canvas g,float ahead,float side,float lift,float length,float width,int color){
        float span=length*(float)Math.sqrt(fx*fx+fy*fy);
        g.quad(px(ahead,side,lift)-span/2,py(ahead,side,lift)-width/2,span,width,
            (float)Math.atan2(fy,fx),191,18432+62,36,16,color);
    }
    // The cannon has a long recuperator. Automatic weapons return before the next
    // round and energy beams never push their mount back like a heavy shell.
    static float recoil(Weapon w,float age){
        if(w==null||age<0||age>=12)return 0;
        float duration=w.kind==Weapon.SHELL?12:Math.min(6,w.burst>1?w.gap:5);
        if(age>=duration)return 0;
        float kick=switch(w.kind){
            case Weapon.SHELL -> .18f;
            case Weapon.BULLET -> .055f;
            case Weapon.PULSE,Weapon.PLASMA -> .025f;
            default -> 0;
        };
        float peak=Math.min(1.2f,duration*.25f);
        return kick*(age<peak?age/peak:sq((duration-age)/(duration-peak)));
    }
    private void pose(Unit u,float angle,float r,float blend,int tick){
        this.angle=angle;
        hull=swing(u.phull,u.hull,blend);
        ride=mix(u.pride,u.ride,blend);
        recoil=recoil(u.arm,tick-u.fired+blend);
        float back=recoil*r*(u.type==2?.14f:1);
        bx=-back*(float)Math.cos(angle);by=-back*(float)Math.sin(angle);
        if(u.type>2){
            // The baked left leg bears the weight for the first half cycle.
            float roll=-r*.048f*(float)Math.sin(ride*CYCLE);
            bx-=roll*(float)Math.sin(hull);
            by+=roll*(float)Math.cos(hull)+r*.021f*(float)Math.cos(2*ride*CYCLE);
        }
    }
    void muzzle(Unit u,float angle,float r,float blend,int tick){
        pose(u,angle,r,blend,tick);
        mount(bx,by,r,angle);
    }
    float barrel(int type,boolean main){
        return Weapon.ahead(type,main)-(type==2&&main?recoil:0);
    }
    static int paint(Unit u){
        if(u.type<2)return u.militia?0xffc9c2b7:WHITE;
        int scuff=Math.max(0,Math.min(40,32-40*u.hp/HP[u.type]));
        return WHITE-(scuff<<16)-(scuff*3/2<<8)-2*scuff;
    }
    void draw(Canvas g,TacticalPanel p,Unit u,float x,float y,float r,float blend){
        pose(u,swing(u.pangle,u.angle,blend),r,blend,p.b.tick);
        float z=p.zoom,size=r*(u.type<2?1.61f:u.type==2?1.55f:1.28f);
        int tint=paint(u),phase=Math.round(ride*8)&7;
        boolean shade=z>=18;
        if(u.type<2){
            int row=u.pace>.52f||Math.abs(u.ride-u.pride)>.008f?1+phase:0;
            if(shade){
                float offset=u.shielded||p.b.building(p.b.cell(u.x,u.y))!=null?.2f:.54f;
                trooper(g,x+r*offset,y+r*offset*1.24f,size,angle,u.type,row,u.team,SHADE);
            }
            trooper(g,x+bx,y+by,size,angle,u.type,row,u.team,tint);
            if(z>=42&&u.extra!=null&&u.extra.capacity>0&&u.ordnance>0){
                // Shoulder tube opposite the rifle, discarded after the last round.
                mount(x+bx,y+by,r,angle);
                tube(g,.12f,-.52f,.2f,1.36f,.4f*r,0xffffdfac);
            }
        }else if(u.type==2){
            if(shade){
                armor(g,x+r*.19f,y+r*.27f,size,hull,0,u.team,SHADE);
                mount(x,y,r,hull);
                treads(g,r,ride,mix(u.pturn,u.turn,blend));
            }
            armor(g,x+bx,y+by,size,hull,0,u.team,tint);
            turret(g,u,x+bx,y+by,size*12.3f/9.2f,r,tint);
        }else{
            if(shade){
                legs(g,x+r*.09f,y+r*.14f,size,hull,u.type,phase,u.team,SHADE);
                torso(g,x+bx+r*.23f,y+by+r*.34f,size,angle,u.type,u.team,SHADE);
            }
            legs(g,x,y,size,hull,u.type,phase,u.team,tint);
            torso(g,x+bx,y+by,size,angle,u.type,u.team,tint);
            if(z>=18&&u.extra!=null&&u.extra.capacity>0){
                mount(x+bx,y+by,r,angle);
                pods(g,u,r);
            }
        }
    }
    // Split the turret sprite across the straight run of the tube. Slide only
    // the outer barrel back along its axis, leaving the ring on the chassis.
    private void turret(Canvas g,Unit u,float x,float y,float size,float r,int tint){
        if(recoil*r<.45f){armor(g,x,y,size,angle,1,u.team,tint);return;}
        mount(x,y,r,angle);
        int heading=Math.round(angle/NOTCH),cell=(heading&15)+u.team*32+16;
        int left=cell%8*256,top=10240+cell/8*256;
        boolean horizontal=Math.abs(Math.cos(heading*NOTCH))>=.70;
        int sign=(horizontal?fx:fy)>0?1:-1;
        float rest=angle-heading*NOTCH;
        float dx=horizontal?(float)Math.cos(rest):-(float)Math.sin(rest);
        float dy=horizontal?(float)Math.sin(rest):(float)Math.cos(rest);
        for(int part=0;part<=1;part++){
            int length=part==0?168:88,start=part==0?0:168;
            if(sign<0)start=256-start-length;
            float offset=(start+length*.5f-128)*size/128;
            int w=horizontal?length:256,h=horizontal?256:length;
            float width=w*size/128,height=h*size/128;
            g.quad(x+dx*offset-part*fx*recoil-width/2,y+dy*offset-part*fy*recoil-height/2,
                width,height,rest,left+(horizontal?start:0),top+(horizontal?0:start),w,h,tint);
        }
    }
    // A turn advances the outside track while the inside track slows or reverses.
    static float track(float ride,float turn,int side){
        float phase=ride-side*turn*(8/CYCLE);
        return phase-(float)Math.floor(phase);
    }
    private void treads(Canvas g,float r,float ride,float turn){
        for(int side=-1;side<=1;side+=2){
            float offset=track(ride,turn,side);
            float rail=side*.50f;
            strip(g,-.13f,rail,-.15f,1.96f,.16f*r,0xff211f19);
            for(int i=0;i<5;i++)
                strip(g,-.88f+(i-offset)*.375f,rail,-.15f,.12f,.135f*r,0xff706755);
        }
    }
    private void pods(Canvas g,Unit u,float r){
        boolean heavy=u.type==4;
        float lift=Weapon.lift(u.type,false);
        for(int side=-1;side<=1;side+=2){
            float rail=side*(heavy?.55f:.57f);
            int loaded=(u.ordnance+(side>0?1:0))/2;
            if(heavy){
                // One large round in each armored cassette. Keep the frame
                // of the baked pod visible around the recessed launch rail.
                strip(g,-.085f,rail,.34f,.47f,r*.32f,0xff232a30);
                strip(g,-.085f,rail,.34f,.43f,r*.225f,0xff101720);
                if(loaded>0){
                    tube(g,-.075f,rail,.34f,.43f,r*.215f,0xffffe3bc);
                    strip(g,.104f,rail,.34f,.055f,r*.17f,0xffecaa5b);
                }
            }else for(int i=0;i<2;i++)
                tube(g,0,rail+(i-.5f)*.124f,lift,.44f,r*.125f,i<loaded?0xffffedd2:0xff353e4a);
        }
    }
    // Track wash trails both belts. A walker's dust comes from the foot that
    // just touched down. No windblown dirt on an orbital station deck.
    void dust(Canvas g,TacticalPanel p,Unit u,float x,float y,float r,float blend){
        if(p.b.world.station())return;
        float strength=Math.min(1,u.pace/SPEED[u.type]),sign=u.speed<0?-1:1;
        float distance=mix(u.pride,u.ride,blend);
        mount(x,y,r,swing(u.phull,u.hull,blend));
        for(int side=-1;side<=1;side+=2){
            float t,back,rail;
            if(u.type==2){
                t=(p.now+u.id*7+(side+1)*4)/17;
                t-=(float)Math.floor(t);
                back=sign*(-.88f-t*.93f);rail=side*(.48f+t*.16f);
            }else{
                t=sign*distance+(side>0?.5f:0);
                t=(t-(float)Math.floor(t))*2;
                if(t>=1)continue;
                back=sign*(.29f-t*.65f);rail=side*.32f;
            }
            Theater.effect(g,1,px(back,rail,-.18f),py(back,rail,-.18f),r*(.38f+t*.64f),
                fade(0x93dfd2b8,strength*(1-t)*Math.min(1,t*6)));
        }
    }
}
