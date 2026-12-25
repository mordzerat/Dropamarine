package dropamarine;

import static dropamarine.Battle.*;

/** Local traffic around a moving hull. One scratch buffer per battlefield,
 * populated by the same spatial query that steers troops around each other. */
final class ArmorTraffic {
    private final Unit[] nearby=new Unit[32];
    private int count;
    float limit;
    void reset(){count=0;}
    void add(Unit v){if(count<nearby.length)nearby[count++]=v;}

    // A jam on a bridge is a queue. Only swing out to overtake if there is
    // actually a lane for the hull on that side of the vehicle in front.
    private boolean lane(Battle b,Unit u,float dx,float dy,float shift){
        float x=u.x-dy*shift,y=u.y+dx*shift;
        if(!b.clear(u.x,u.y,x+dx,y+dy,true)||!b.clear(x+dx,y+dy,x+dx*4,y+dy*4,true))return false;
        for(int i=0;i<count;i++){
            Unit v=nearby[i];
            if(dist(x+dx*2,y+dy*2,v.x,v.y)<sq(2.12f))return false;
        }
        return true;
    }
    float steer(Battle b,Unit u,float dx,float dy){
        float bend=0,closest=6;
        limit=Float.MAX_VALUE;
        for(int i=0;i<count;i++){
            Unit v=nearby[i];
            float x=v.x-u.x,y=v.y-u.y;
            float ahead=x*dx+y*dy,side=dx*y-dy*x;
            float gap=SPACE[u.type]+SPACE[v.type];
            if(ahead<=0||Math.abs(side)>=gap||ahead>gap+2.5f)continue;
            // Two columns can meet nose to nose at a narrow opening. Let
            // one back off slowly so its opposite can turn through the gap.
            if(u.stall>HZ/2&&v.stall>HZ/2&&u.team==v.team&&v.order!=HOLD
                    &&u.id>v.id&&ahead<gap+.8f&&Math.cos(u.hull-v.hull)<-.7){
                limit=-.14f*SPEED[u.type];
                bend=0;
                break;
            }
            // Merge on the shared heading. At a gate two approaching tanks
            // can each see the other in front. Only the trailing one yields.
            if(v.order!=HOLD&&ahead<gap&&Math.abs(side)>.45f*gap){
                float progress=x*(float)(Math.cos(u.hull)+Math.cos(v.hull))
                              +y*(float)(Math.sin(u.hull)+Math.sin(v.hull));
                if(progress<-.25f||progress<=.25f&&u.id<v.id)continue;
            }
            float free=ahead-(float)Math.sqrt(gap*gap-side*side);
            float pace=Math.max(0,((v.x-v.px)*dx+(v.y-v.py)*dy)*HZ);
            // Keep a following distance even if the leader suddenly stops to shoot.
            float safe=(float)Math.sqrt(pace*pace+4*ACCEL[u.type]*Math.max(0,free));
            if(free<0)safe*=Math.max(0,1+free);
            limit=Math.min(limit,safe);
            if(ahead>=closest||pace>1.1f||Math.abs(side)>gap*.87f||v.order!=HOLD&&v.stall<12)continue;
            float pass=Math.abs(side)<.4f?1:-Math.signum(side);
            if(!lane(b,u,dx,dy,pass*gap)){
                if(!lane(b,u,dx,dy,-pass*gap))continue;
                pass=-pass;
            }
            closest=ahead;
            bend=pass*Math.min(1.25f,(gap+2.5f-ahead)*.53f);
        }
        // Turn before driving past a stationary neighbor. Braking along
        // the old direction would otherwise prevent the turn altogether.
        if(bend!=0)limit=Math.max(limit,1.4f);
        u.avoid+=(bend-u.avoid)*.22f;
        return u.avoid;
    }

    /** Clip a single proposed stride against the nearest hull. This also
     * covers firing and braking, when normal steering has already stopped. */
    float fraction(Unit u,float vx,float vy){
        float length=vx*vx+vy*vy;
        if(length<1.e-12f)return 1;
        float fraction=1;
        for(int i=0;i<count;i++){
            Unit v=nearby[i];
            float dx=v.x-u.x,dy=v.y-u.y,dot=dx*vx+dy*vy;
            if(dot<=0)continue;
            float radius=.77f*(SPACE[u.type]+SPACE[v.type]);
            float clearance=dx*dx+dy*dy-radius*radius;
            if(clearance<=0)return 0;
            if(clearance>2*dot)continue;
            float discriminant=dot*dot-length*clearance;
            if(discriminant>=0)
                fraction=Math.min(fraction,clearance/(dot+(float)Math.sqrt(discriminant)));
        }
        return fraction;
    }

    /** Keep successive waves from being placed inside parked armor. */
    static void unload(Battle b,Unit u){
        int x0=(int)u.x,y0=(int)u.y;
        float best=-1;
        for(int r=0;r<=12;r++)for(int j=-r;j<=r;j++)for(int i=-r;i<=r;i++){
            if(Math.max(Math.abs(i),Math.abs(j))!=r)continue;
            int x=x0+i,y=y0+j;
            if(y<2||y>=b.h-2||x<2||x>=b.w-2||(u.team==0?x>=ZONE-1:x<b.w-13))continue;
            if(!b.wide[b.slot(x,y)])continue;
            float slack=1;
            for(Unit v:b.units){
                if(v==null||v==u||v.type<2||v.hp<=0)continue;
                slack=Math.min(slack,dist(x+.5f,y+.5f,v.x,v.y)/sq(SPACE[u.type]+SPACE[v.type]));
                if(slack<=best)break;
            }
            if(slack<=best)continue;
            u.x=u.px=x+.5f;u.y=u.py=y+.5f;
            if(slack>=1)return;
            best=slack;
        }
    }
}
