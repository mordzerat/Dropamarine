package dropamarine;

import static dropamarine.Battle.*;
import static dropamarine.FleetSupport.Task.FIRE;

/** A visible orbital marker gives defenders a chance to break contact.
 * A short dash uses the normal movement, clearance and traffic rules. */
final class OrbitalResponse {
    static void warn(Battle b,FleetSupport.Mission m){
        int elapsed=FIRE.delay+b.tick-m.due;
        if(elapsed<36)return;
        for(Unit u:b.units){
            if(u==null||u.team!=1||u.hp<=0||u.jammedUntil>b.tick)continue;
            // Finish avoiding the imminent shell before reacting to later salvos.
            if(u.evadeUntil>b.tick&&u.evadeUntil<=m.due)continue;
            int delay=(u.militia?66:u.type>=2?36:55)+Math.floorMod(u.id*17+m.due,22);
            if(elapsed<delay||dist(u.x,u.y,m.x,m.y)>sq(FIRE.radius))continue;
            // Even a pinned squad gets a last attempt to turn and dive.
            if(b.command.suppressed(u)&&elapsed<Math.min(FIRE.delay-14,delay+21))continue;
            u.evadeUntil=m.due;
            u.evade=destination(b,u,m);
            if(u.evade>=0){
                u.burst=u.burst2=0;
                u.hide=-1;u.guided=u.shielded=false;u.stall=0;
            }
        }
    }
    private static int destination(Battle b,Unit u,FleetSupport.Mission m){
        float start=dist(u.x,u.y,m.x,m.y);
        float cos=(float)Math.cos(u.hull),sin=(float)Math.sin(u.hull);
        float best=-Float.MAX_VALUE;
        int dest=-1;
        // Choose a short, clear line. A trapped unit may only get partway out.
        for(int j=-6;j<=6;j++)for(int i=-6;i<=6;i++){
            int x=(int)u.x+i,y=(int)u.y+j;
            if(x<1||y<1||x>=b.w-1||y>=b.h-1)continue;
            int q=b.slot(x,y);
            if(b.head[q]>=0||!b.open(q,u.type>=2))continue;
            float fx=x+.5f,fy=y+.5f,dx=fx-u.x,dy=fy-u.y;
            float d=(float)Math.sqrt(dx*dx+dy*dy),gap=dist(fx,fy,m.x,m.y);
            if(d<.7f||d>6.5f||gap<=start)continue;
            float face=(dx*cos+dy*sin)/d;
            if(u.type==2&&face>-.5f)continue;
            float score=Math.min(25,gap)-d*2;
            if(u.type==2)score-=face*13;                 // back up under armor
            else if(u.type>=3)score-=Math.abs(face)*10;  // step across the firing line
            else if(u.militia)score+=Math.floorMod(u.id*31+q*13,11);
            else score+=b.coverScore(fx,fy,m.x,m.y);
            if(score>best&&b.clear(u.x,u.y,fx,fy,u.type>=2)){best=score;dest=q;}
        }
        return dest;
    }
    static boolean evade(Battle b,Unit u){
        if(u.evade<0)return false;
        if(b.tick>=u.evadeUntil||b.withdrawal.active){
            u.evade=-1;u.guided=false;return false;
        }
        // Keep the squad's orders and garrison post intact. Don't advance a
        // waypoint or complete the underlying order by reaching the dash point.
        boolean reverse=u.reversing;
        u.reversing=u.type==2;
        u.stall=0;u.hide=u.evade;
        b.move(u,true);
        u.hide=-1;u.stall=0;u.reversing=reverse;
        if(u.type<2){u.angle=u.hull;u.swing=u.spin;}
        else b.rest(u);
        return true;
    }
}
