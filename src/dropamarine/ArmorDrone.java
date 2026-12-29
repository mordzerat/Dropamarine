package dropamarine;

import static dropamarine.Battle.*;
import static dropamarine.Canvas.*;
import static dropamarine.TacticalPanel.mix;

/** A tethered pulse drone is kit carried by one infantryman. It never occupies
 * a unit slot, captures a site, or continues fighting without its operator. */
final class ArmorDrone {
    static final int CHARGES=3, AIM_TICKS=24, RECHARGE=6*HZ, RETURN=23;
    static final int ESCORT_RANGE=3, DECOY_RELOAD=12*HZ;
    // Outreach handheld rockets, but leave every armored main gun a range advantage.
    static final float RANGE=10f;
    static int issue(int type){return type==0?8:5;}
    int charges=CHARGES,jammedUntil;
    private int ready,launch,shot=-1000;
    private Unit target;
    private boolean diverted;
    private float x,y,px,py,hx,hy;

    private static boolean eligible(Battle b,Unit u){
        return u.hp>0&&!u.militia&&u.order!=MOVE&&!u.routed&&u.jammedUntil<=b.tick
            &&u.evadeUntil<=b.tick&&u.breach==null&&u.garrison==null
            &&!(u.team==0&&b.withdrawal.active)&&b.inside[b.cell(u.x,u.y)]==null
            &&!b.command.holdingFire(u)&&!b.command.suppressed(u);
    }
    private static boolean visible(Battle b,Unit u,Unit v){
        return v!=null&&v.hp>0&&v.team!=u.team&&v.type>=2&&dist(u.x,u.y,v.x,v.y)<=sq(RANGE)
            &&b.sight(u.x,u.y,v.x,v.y);
    }
    // One dispenser protects one hull. Neither stacking escorts on one tank
    // nor bunching vehicles around one soldier chains the protection.
    static Unit escort(Battle b,Unit hull){
        if(hull.type<2||hull.decoyReady>b.tick||hull.hp<=0)return null;
        Unit nearest=null;
        float best=sq(ESCORT_RANGE);
        for(Unit guard:b.units){
            if(guard==null||guard.team!=hull.team||guard.type!=1||guard.decoyReady>b.tick)continue;
            float d=dist(guard.x,guard.y,hull.x,hull.y);
            if(d>best||!eligible(b,guard)||!b.sight(guard.x,guard.y,hull.x,hull.y))continue;
            nearest=guard;best=d;
        }
        return nearest;
    }
    boolean jammable(int tick){
        return charges>0&&jammedUntil<=tick&&ready<tick+FleetSupport.JAM_TIME;
    }
    void jam(int tick,int until){
        jammedUntil=until;
        if(target!=null){target.droneReady=tick;target=null;}
    }
    private static Unit acquire(Battle b,Unit u){
        if(u.manual>=0){
            Unit v=u.manual<CAP?b.units[u.manual]:null;
            return v!=null&&v.id==u.focusId&&v.droneReady<=b.tick&&visible(b,u,v)?v:null;
        }
        if(u.order==FOCUS)return null;
        Unit best=null;
        float range=sq(RANGE);
        for(int j=Math.max(0,(int)(u.y-RANGE));j<=Math.min(b.h-1,(int)(u.y+RANGE));j++)
            for(int i=Math.max(0,(int)(u.x-RANGE));i<=Math.min(b.w-1,(int)(u.x+RANGE));i++)
                for(int k=b.head[b.slot(i,j)];k>=0;k=b.next[k]){
                    Unit v=b.units[k];
                    if(v.team==u.team||v.type<2||v.hp<=0||v.droneReady>b.tick)continue;
                    float d=dist(u.x,u.y,v.x,v.y);
                    if(d<=range&&b.sight(u.x,u.y,v.x,v.y)){best=v;range=d;}
                }
        return best;
    }
    void step(Battle b,Unit u){
        if(jammedUntil>b.tick)return;
        if(target==null){
            if(charges==0||b.tick<ready||(b.tick+u.id)%12!=0||!eligible(b,u))return;
            target=acquire(b,u);
            if(target==null)return;
            launch=b.tick;
            px=x=u.x;py=y=u.y;
            // The target is a live unit, not a reusable battlefield slot.
            target.droneReady=launch+AIM_TICKS+1;
        }
        boolean lostFocus=u.manual>=0
            ?u.manual>=CAP||b.units[u.manual]!=target||u.focusId!=target.id
            :u.order==FOCUS;
        if(lostFocus||!eligible(b,u)||!visible(b,u,target)){
            target.droneReady=b.tick;
            target=null;ready=b.tick+HZ;
            return;
        }
        px=x;py=y;
        float dx=target.x-u.x,dy=target.y-u.y;
        float extension=Math.min(1,(b.tick-launch)/12f)*Math.min(.5f,1.1f/(float)Math.sqrt(dx*dx+dy*dy+.001f));
        x=u.x+dx*extension;y=u.y+dy*extension;
        if(b.tick-launch<AIM_TICKS)return;
        hx=target.x;hy=target.y;
        Unit guard=escort(b,target);
        diverted=guard!=null;
        if(diverted){
            guard.decoyReady=target.decoyReady=b.tick+DECOY_RELOAD;
            // The decoy catches a real discharge, so it spends one charge.
            float d=(float)Math.sqrt(sq(hx-x)+sq(hy-y));
            float offset=Math.min(.8f,(RADIUS[target.type]+.45f)/Math.max(.01f,d));
            hx+=(x-hx)*offset;hy+=(y-hy)*offset;
        }else b.hit(target,u.type==0?38:46);
        b.shots++;
        b.noise(Weapon.ALL[1].id,x,y);
        target.droneReady=b.tick+HZ;
        target=null;charges--;shot=b.tick;ready=shot+RECHARGE;
    }

    /** Two outboard thrusters, a central capacitor and a short, team-colored
     * discharge. The drone retracts to its operator between attacks. */
    void draw(Canvas g,TacticalPanel p,Unit u,float blend){
        float age=p.now-shot;
        if(p.zoom<13||target==null&&age>=RETURN||u.team==0&&p.b.withdrawal.active)return;
        float z=p.zoom;
        float rise=target==null?1-Math.min(1,Math.max(0,(age-5)/(RETURN-5))):Math.max(0,Math.min(1,(p.now-launch)/10f));
        rise=rise*rise*(3-2*rise);
        float ax=target==null?mix(u.px,u.x,blend):mix(px,x,blend);
        float ay=target==null?mix(u.py,u.y,blend):mix(py,y,blend);
        float sx=p.sx(target==null?mix(ax,x,rise):ax),sy=p.sy(target==null?mix(ay,y,rise):ay);
        float tx=p.sx(target==null?hx:mix(target.px,target.x,blend));
        float ty=p.sy(target==null?hy:mix(target.py,target.y,blend));
        float s=Math.max(1.15f,z*.072f)*(.65f+.35f*rise);
        float height=z*rise*(.51f+.045f*(float)Math.sin((p.now+u.id)*.42f));
        float cy=sy-height,a=(float)Math.atan2(ty-cy,tx-sx);
        float dx=(float)Math.cos(a)*s,dy=(float)Math.sin(a)*s;
        int light=u.team==0?0xff62e7ff:0xffff8652,paint=u.team==0?0xff6193a9:0xffaf6952;
        if(z>=20)g.line(sx-dx+height*.34f,sy-dy,sx+dx+height*.34f,sy+dy,s*2.5f,0x68030a11);
        g.line(sx-1.65f*dx,cy-1.65f*dy,sx+1.7f*dx,cy+1.7f*dy,s*2.8f,0xff11202b);
        g.line(sx-dx,cy-dy,sx+dx,cy+dy,s*1.5f,0xffacb8bb);
        for(int side=-1;side<=1;side+=2){
            float ex=sx-side*dy*1.52f,ey=cy+side*dx*1.52f;
            g.line(ex-1.8f*dx,ey-1.8f*dy,ex+dx,ey+dy,s*1.45f,0xff18242c);
            g.line(ex-1.2f*dx,ey-1.2f*dy,ex+.8f*dx,ey+.8f*dy,s*.91f,paint);
            g.line(ex-1.8f*dx,ey-1.8f*dy,ex-1.28f*dx,ey-1.28f*dy,s*.8f,light);
        }
        float lensX=sx+dx*1.6f,lensY=cy+dy*1.6f;
        if(target!=null)Theater.effect(g,0,lensX,lensY,s*(1+4*(p.now-launch)/AIM_TICKS),light);
        else if(age>=0&&age<6){
            float alpha=1-age/6;
            g.line(lensX,lensY,tx,ty,Math.max(2,s*1.2f),fade(light,alpha*.8f));
            g.line(lensX,lensY,tx,ty,Math.max(1,s*.44f),fade(WHITE,alpha));
            if(!diverted){
                Theater.effect(g,0,tx,ty,z*.72f,fade(light,alpha));
                Theater.effect(g,2,tx,ty,z*.3f,fade(WHITE,alpha));
            }
        }
        if(target==null&&diverted&&age>=0&&age<RETURN){
            float f=age/RETURN;
            Theater.effect(g,0,tx,ty,z*(.8f+f),fade(GOLD,1-f));
            for(int i=0;i<8;i++){
                float angle=i*.7854f,r=z*(.09f+f*.64f);
                float vx=(float)Math.cos(angle)*r,vy=(float)Math.sin(angle)*r;
                g.line(tx+vx*.45f,ty+vy*.45f,tx+vx,ty+vy,Math.max(1,z*.04f),fade(GOLD,1-f));
            }
            if(z>=20)g.center("Decoy",tx,ty-z*(.6f+f*.4f)-12,InterfaceFont.Style.READOUT,fade(GOLD,1-f*f));
        }
    }
}
