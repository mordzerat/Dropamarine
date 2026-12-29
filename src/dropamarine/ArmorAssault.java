package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;

/** Local maneuvers for armor under Advance or counterattack orders. Command
 * still chooses the objective. Only an explicit order can level it for capture. */
final class ArmorAssault {
    private static boolean eligible(Unit u){
        return u!=null&&u.team==0&&u.hp>0&&u.type>=2&&u.selected;
    }

    static boolean selected(Battle b){
        if(!b.started||b.state!=RUNNING||b.withdrawal.active)return false;
        for(Unit u:b.units)if(eligible(u))return true;
        return false;
    }

    static String breach(Battle b,int cell){
        if(!selected(b))return "Select tanks or mechs first";
        int index=cell>=0&&cell<b.blocks.length?b.blocks[cell]-1:-1;
        if(index<0||index>=b.bases.size())return "Target a defended facility";
        Base a=b.bases.get(index);
        if(a.owner==0||a.hp<=0)return "Target a defended facility";
        int focus=CAP+index;
        var formation=ArmorFormation.manual(b,b.approach(a),b.building(cell),focus,false);
        for(Unit u:b.units)if(eligible(u)){
            b.command.manual(u);
            formation.assign(u,FOCUS,focus,false);
            // ArmorFormation.cleared moves this queued rank onto the ruins.
            formation.assign(u,ATTACK_MOVE,-1,true);
        }
        b.command.updateArrows();
        return null;
    }

    private static final class Track {
        int checked,hp,since,retry,reverseUntil;
        float x,y;
        void mark(Unit u,int tick){x=u.x;y=u.y;since=tick;}
    }
    private final Map<Unit,Track> tracks=new IdentityHashMap<>();

    void step(Battle b){
        if(b.tick%15!=0||b.withdrawal.active)return;
        for(Command.Squad s:b.command.squads){
            Base a=s.site;
            if(!s.armor||s.phase!=Command.Phase.ASSAULT||a==null||a.owner==s.team)continue;
            Unit stalled=null;
            int age=0;
            boolean splitting=false;
            for(Unit u:s.members){
                if(u.hp<=0||u.manual!=-1||u.via>=0||u.jammedUntil>b.tick||u.queue!=null&&!u.queue.isEmpty())continue;
                Track t=tracks.get(u);
                if(t==null){
                    t=new Track();t.mark(u,b.tick);t.hp=u.hp;
                    tracks.put(u,t);
                }
                t.checked=b.tick;
                boolean damaged=u.hp<t.hp;
                t.hp=u.hp;
                if(u.reversing){
                    if(t.reverseUntil>0&&b.tick>=t.reverseUntil)u.arrived();
                    continue;
                }
                if(damaged&&u.hp*3<=HP[u.type]&&b.tick>=t.reverseUntil&&reverse(b,u)){
                    t.reverseUntil=b.tick+5*HZ;t.mark(u,b.tick);
                    continue;
                }
                // Track displacement, not requested speed. A queue may be
                // creeping against the same corner for several seconds.
                if(dist(u.x,u.y,t.x,t.y)>=sq(2))t.mark(u,b.tick);
                if(b.tick<t.retry){splitting=true;continue;}
                int idle=b.tick-Math.max(s.since,Math.max(t.since,u.fired));
                if(idle>=6*HZ&&idle>=age){stalled=u;age=idle;}
            }
            // Peel off one idle hull at a time. Keep the other guns covering
            // the approach, including when multiple turrets lose sight at once.
            if(stalled==null||splitting)continue;
            Track t=tracks.get(stalled);
            int lane=lane(b,stalled,a);
            t.mark(stalled,b.tick);
            if(lane<0)continue;
            stalled.assign(lane,ATTACK_MOVE,-1,false);
            stalled.formationChecked=true;
            t.retry=b.tick+2*HZ;
        }
        tracks.values().removeIf(t->t.checked!=b.tick);
    }

    /** Reserve a distinct perimeter slot, favoring windows or exposed
     * defenders another side of the compound can actually hit. */
    private static int lane(Battle b,Unit u,Base a){
        List<Unit> targets=new ArrayList<>(),neighbors=new ArrayList<>();
        for(Unit v:b.units)if(v!=null&&v.hp>0&&v!=u){
            if(v.team!=u.team){
                if(dist(v.x,v.y,a.x,a.y)<sq(a.w+12))targets.add(v);
            }else if(v.type>=2&&dist(v.goal%b.w,v.goal/b.w,a.x,a.y)<sq(a.w+12))neighbors.add(v);
        }
        float capture=sq(a.w+5);
        if(dist(u.x,u.y,a.x,a.y)<=capture&&(targets.isEmpty()||!a.contested))return -1;
        Battle.Field route=b.path(b.cell(u.x,u.y),true);
        float best=Float.MAX_VALUE;
        int goal=-1,r=a.w+8;
        for(int y=Math.max(1,a.y-r);y<=Math.min(a.y+r,b.h-2);y++)
            for(int x=Math.max(1,a.x-r);x<=Math.min(a.x+r,b.w-2);x++){
                int q=b.slot(x,y),travel=route.d[q];
                float px=x+.5f,py=y+.5f;
                if(q==u.goal||travel<0||dist(px,py,u.x,u.y)<sq(4))continue;
                float cost=travel;
                if(dist(px,py,a.x,a.y)>capture)cost+=18;
                if((u.x-a.x)*(px-a.x)+(u.y-a.y)*(py-a.y)>0)cost+=12;
                if(cost>=best)continue;
                for(Unit v:neighbors)if(dist(px,py,v.goal%b.w+.5f,v.goal/b.w+.5f)<sq(SPACE[u.type]+SPACE[v.type])){
                    cost+=40;break;
                }
                if(cost>=best)continue;
                if(!targets.isEmpty()){
                    // Hulls brake anywhere inside their destination cell. A
                    // shot grazing a corner at the exact center is unreliable.
                    int penalty=32;
                    for(Unit v:targets)if(dist(px,py,v.x,v.y)<sq(u.arm.range-1)&&b.sight(px,py,v.x,v.y)){
                        penalty=8;
                        if(b.sight(px-.45f,py,v.x,v.y)&&b.sight(px+.45f,py,v.x,v.y)
                                &&b.sight(px,py-.45f,v.x,v.y)&&b.sight(px,py+.45f,v.x,v.y)){
                            penalty=0;break;
                        }
                    }
                    cost+=penalty;
                }
                if(cost<best){best=cost;goal=q;}
            }
        return goal;
    }

    /** Back out down a clear, short lane, keeping the gun facing the threat.
     * Breaking sight behind a wall beats another few metres of open street. */
    private static boolean reverse(Battle b,Unit u){
        int danger=b.nearestEnemy(u.x,u.y,u.team,20);
        if(danger<0)return false;
        Unit enemy=b.units[danger];
        float hx=(float)Math.cos(u.hull),hy=(float)Math.sin(u.hull),best=0;
        int goal=-1;
        for(int j=-6;j<=6;j++)for(int i=-6;i<=6;i++){
            int q=b.cell(u.x+i,u.y+j);
            float x=q%b.w+.5f,y=q/b.w+.5f,d=dist(x,y,u.x,u.y);
            float back=(u.x-x)*hx+(u.y-y)*hy;
            if(d<9||d>36||back<.7f*Math.sqrt(d)||!b.wide[q])continue;
            if(dist(x,y,enemy.x,enemy.y)<=dist(u.x,u.y,enemy.x,enemy.y)||!b.clear(u.x,u.y,x,y,true))continue;
            float score=back+(b.sight(x,y,enemy.x,enemy.y)?0:10);
            if(score>best){best=score;goal=q;}
        }
        if(goal<0)return false;
        u.assign(goal,MOVE,-1,false);u.formationChecked=true;u.reversing=true;
        return true;
    }
}
