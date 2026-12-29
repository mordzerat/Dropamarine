package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;
import dropamarine.Command.Squad;

/** A small infantry screen covering a likely crossing, attached to a real squad. */
final class Ambush {
    final int crossing,blind;
    private final int readyHP,deadline;
    private int spotted=-1,disperse;
    boolean quiet=true;

    private Ambush(Battle b,Squad s,int crossing,int blind){
        this.crossing=crossing;this.blind=blind;
        readyHP=s.health();
        deadline=b.tick+65*HZ;
    }
    private static boolean available(Squad s){
        return s.team==1&&!s.armor&&!s.reserve&&s.post==null&&s.ambush==null&&s.members.size()>=4;
    }
    private static boolean room(Battle b){
        int foot=0,watch=0;
        for(Squad s:b.command.squads)if(s.team==1&&!s.armor){
            foot++;
            if(s.ambush!=null)watch++;
        }
        return watch<Math.min(4,(foot+2)/5);
    }
    /** Only the untouched first deployment can start in position. Keep the
     * remaining squads, reserves and window guards on their existing orders. */
    static void seed(Battle b){
        if(b.tick>1||b.active[0]==0||!room(b))return;
        for(Unit u:b.units)if(u!=null&&u.team==0&&u.hp>0&&u.x>=ZONE)return;
        var sites=new ArrayList<>(b.bases);
        sites.sort(Comparator.comparingInt(a->a.x+(b.raid!=null&&!b.raid.target(b.bases.indexOf(a))?b.w:0)));
        for(Base a:sites){
            if(!room(b))break;
            for(Squad s:b.command.squads){
                if(!available(s)||s.phase!=null||s.members.stream().anyMatch(u->u.x<b.w-13||u.fired>=0||u.hp<HP[u.type]))continue;
                set(b,s,a,true);
                break;
            }
        }
    }
    /** Later teams must physically reach their posts. Never pull the last
     * defense away from a building or turn a counterattack into a stakeout. */
    static boolean assign(Battle b,Squad s,Base a){
        if(!available(s)||s.rank<1||s.nextAmbush>b.tick||s.suppression>.05f||!room(b))return false;
        if(b.withdrawal.active||a.owner!=1||a.capture<1||a.contested)return false;
        for(Unit u:s.members)if(u.target>=0||u.burst>0||b.tick-u.fired<2*HZ)return false;
        for(Squad other:b.command.squads)if(other.site==a&&other.ambush!=null)return false;
        s.nextAmbush=b.tick+12*HZ;
        return set(b,s,a,false);
    }
    private static boolean set(Battle b,Squad s,Base a,boolean initial){
        if(b.shipCount==0||b.active[0]==0||a.owner!=1)return false;
        // Trace the same navigable approach an armored column could take from
        // the landing fields. Sample both shoulders of bends on the final leg.
        int[] d=b.path(b.approach(a),true).d;
        int[] route=new int[b.w+b.h];
        int[] directions={1,b.w,-b.w,-1};
        int chosen=-1,point=-1;
        float best=0;
        for(int pad=0;pad<b.shipCount;pad++){
            int q=b.cell(PAD,b.padY(b.padForShip(pad)));
            int n=0;
            while(d[q]>=0&&n<route.length){
                route[n++]=q;
                if(d[q]==0)break;
                int next=-1;
                float line=Float.MAX_VALUE;
                for(int step:directions){
                    int p=q+step;
                    if(d[p]!=d[q]-1)continue;
                    float gap=dist(p%b.w,p/b.w,a.x-a.w-2,a.y);
                    if(gap<line){line=gap;next=p;}
                }
                if(next<0)break;
                q=next;
            }
            for(int i=n-4;i>=8&&i>=n-35;i--){
                int target=route[i],approach=route[i-8];
                int x=target%b.w,y=target/b.w;
                if(x<ZONE+8||!b.foot[target])continue;
                float tx=x+.5f,ty=y+.5f,px=approach%b.w+.5f,py=approach/b.w+.5f;
                for(int v=Math.max(2,y-5);v<=Math.min(b.h-3,y+5);v++)
                    for(int u=Math.max(ZONE+6,x-5);u<=Math.min(b.w-3,x+5);u++){
                        int p=b.slot(u,v);
                        if(!b.foot[p]||b.inside[p]!=null||b.threshold[p])continue;
                        float fx=u+.5f,fy=v+.5f,r=dist(fx,fy,tx,ty);
                        if(r<7||r>26)continue;
                        float cover=b.coverScore(fx,fy,tx,ty);
                        if(cover==0||!b.sight(fx,fy,tx,ty))continue;
                        // Reward enfilade from a blind bend, especially where a ridge
                        // hides the waiting team until the lead troops round it.
                        float side=Math.abs((u-x)*(ty-py)-(v-y)*(tx-px));
                        float score=cover+side*.19f+(b.sight(fx,fy,px,py)?0:11);
                        float span=(float)Math.sqrt(r);
                        if(Terrain.shoulder(b,fx,fy,(tx-fx)/span,(ty-fy)/span))score+=6;
                        if(b.covered(tx,ty,fx,fy))score-=4;
                        if(!initial)score-=.12f*(float)Math.sqrt(dist(fx,fy,s.leader().x,s.leader().y));
                        score+=b.history.ambushScore(b,p);
                        if(score<=best||occupied(b,s,p,target))continue;
                        best=score;chosen=p;point=target;
                    }
            }
        }
        if(chosen<0)return false;
        int[] posts=positions(b,s,point,chosen);
        if(posts==null)return false;
        s.ambush=new Ambush(b,s,point,chosen);
        s.phase=Command.Phase.HOLD;s.flank=null;s.since=b.tick;s.site=a;s.dest=chosen;s.covering=-1;
        s.nextAmbush=b.tick+90*HZ;
        for(int i=0;i<posts.length;i++){
            Unit u=s.members.get(i);
            int p=posts[i];
            u.assign(p,initial?HOLD:MOVE,-1,false);
            if(initial){
                u.x=u.px=p%b.w+.5f;u.y=u.py=p/b.w+.5f;
                u.hull=u.phull=u.angle=u.pangle=(float)Math.atan2(point/b.w-p/b.w,point%b.w-p%b.w);
            }
        }
        return true;
    }
    private static boolean occupied(Battle b,Squad s,int p,int target){
        for(Squad other:b.command.squads)if(other!=s&&other.ambush!=null){
            int q=other.ambush.blind,k=other.ambush.crossing;
            if(dist(q%b.w,q/b.w,p%b.w,p/b.w)<81||dist(k%b.w,k/b.w,target%b.w,target/b.w)<100)return true;
        }
        return false;
    }
    /** Fan out on separate cells within actual weapon range. Short-range
     * troopers watch the near edge of the crossing. */
    private static int[] positions(Battle b,Squad s,int target,int blind){
        int[] result=new int[s.members.size()];
        int x=blind%b.w,y=blind/b.w;
        float tx=target%b.w+.5f,ty=target/b.w+.5f;
        for(int n=0;n<result.length;n++){
            Unit unit=s.members.get(n);
            int chosen=-1;
            float best=-Float.MAX_VALUE;
            for(int j=y-4;j<=y+4;j++)for(int i=x-4;i<=x+4;i++){
                if(i<ZONE+4||i>=b.w-1||j<1||j>=b.h-1)continue;
                int q=b.slot(i,j);
                if(!b.foot[q]||b.inside[q]!=null||b.threshold[q])continue;
                float fx=i+.5f,fy=j+.5f,r=dist(fx,fy,tx,ty);
                if(r<5||r>sq(unit.arm.range)||!b.sight(fx,fy,tx,ty))continue;
                boolean taken=false;
                for(int k=0;k<n;k++)if(q==result[k])taken=true;
                if(taken)continue;
                float score=b.coverScore(fx,fy,tx,ty)-.68f*dist(i,j,x,y)+(q==blind?12:0);
                if(score>best){best=score;chosen=q;}
            }
            if(chosen<0)return null;
            result[n]=chosen;
        }
        return result;
    }
    /** Reviews are half a second apart. Hold fire through the approach, then
     * engage together on a visible crossing, a close threat, or incoming fire. */
    boolean watch(Battle b,Squad s){
        if(s.reserve||b.withdrawal.active||s.site.owner!=1)return false;
        if(!quiet)return b.tick<disperse;
        float x=blind%b.w+.5f,y=blind/b.w+.5f,tx=crossing%b.w+.5f,ty=crossing/b.w+.5f;
        boolean hit=s.health()<readyHP||s.suppression>.04f;
        boolean contact=false,trigger=hit;
        for(Unit u:s.members){
            int k=b.nearestEnemy(u.x,u.y,u.team,u.arm.range);
            if(k<0)continue;
            Unit enemy=b.units[k];
            contact=true;
            if(dist(enemy.x,enemy.y,tx,ty)<=sq(2.5f)||dist(enemy.x,enemy.y,u.x,u.y)<=9)trigger=true;
        }
        if(!contact)spotted=-1;
        else if(spotted<0)spotted=b.tick;
        if(!trigger&&(!contact||b.tick-spotted<HZ))
            return b.tick<deadline&&s.site.capture==1&&b.covered(x,y,tx,ty)&&b.sight(x,y,tx,ty);
        quiet=false;
        disperse=b.tick+6*HZ;
        for(Unit u:s.members){
            int k=b.nearestEnemy(u.x,u.y,u.team,u.arm.range);
            u.assign(u.goal,ATTACK_MOVE,-1,false);
            u.target=k;
        }
        b.command.alert((hit?"Ambush exposed near ":"Ambush near ")+s.site.site.name(),b.cell(s.leader().x,s.leader().y));
        return true;
    }
}
