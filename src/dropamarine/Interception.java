package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;
import dropamarine.Command.Squad;
import static dropamarine.Command.Phase.*;

/** A raid's mobile screen. The patrol starts off the approach, then the reserve
 * races to a firing position along the route back to the occupied pads. */
final class Interception {
    private record Order(int cell,int crossing,boolean pursuit){}
    private record Point(int cell,float seconds){}
    private final Map<Squad,Order> orders=new IdentityHashMap<>();
    private Squad patrol;
    private int next,completed,stageX;
    private boolean extracting,warned,pursued,alarm;
    private int width;

    /** Initial placement only. Keep the buildings manned and the pads out of range. */
    void patrol(Battle b,List<Squad> squads){
        if(b.tick>1||b.active[0]==0||patrol!=null||b.raid==null||b.raid.total()==0)return;
        for(Unit u:b.units)if(u!=null&&u.team==0&&u.hp>0&&u.x>=ZONE)return;
        int defenders=0;
        Squad infantry=null,armor=null;
        for(Squad s:squads)if(s.team==1){
            defenders++;
            if(s.ambush!=null||s.post!=null||s.phase!=null||
                    s.members.stream().anyMatch(u->u.x<b.w-13||u.fired>=0||u.hp<HP[u.type]))continue;
            if(s.armor&&armor==null)armor=s;
            if(!s.armor&&infantry==null)infantry=s;
        }
        Squad mobile=armor!=null&&defenders>=10?armor:infantry;
        if(defenders<3||mobile==null)return;
        Base a=b.bases.get(b.raid.site(0));
        for(int i=1;i<b.raid.total();i++){
            Base other=b.bases.get(b.raid.site(i));
            if(other.x<a.x)a=other;
        }
        int cx=Math.max(ZONE+20,(a.x+ZONE)/2-6),cy=a.y,best=-1;
        Unit origin=new Unit();origin.x=a.x-a.w-2;origin.y=a.y;
        var approach=route(b,origin);
        float score=-Float.MAX_VALUE;
        for(int j=-24;j<=24;j++)for(int i=-10;i<=10;i++){
            int x=cx+i,y=cy+j;
            if(Math.abs(j)<10||x<ZONE+19||y<5||y>=b.h-5)continue;
            int q=b.slot(x,y);
            if(!b.wide[q]||!b.foot[q])continue;
            float gap=Float.MAX_VALUE;
            int near=-1;
            for(Point p:approach){
                float d=dist(x,y,p.cell%b.w,p.cell/b.w);
                if(d<gap){gap=d;near=p.cell;}
            }
            if(near<0||gap<sq(15))continue;
            float value=-Math.abs(i)-Math.abs((float)Math.sqrt(gap)-18)*2;
            if(!b.sight(x+.5f,y+.5f,near%b.w+.5f,near/b.w+.5f))value+=6;
            if((y-cy)*(a.y-b.h/2)>0)value+=4;
            if(!mobile.armor)value+=b.coverScore(x+.5f,y+.5f,a.x,a.y);
            value+=b.history.patrolScore(b,q);
            if(value>score){best=q;score=value;}
        }
        if(best<0)return;
        for(Unit u:b.units)if(u!=null&&u.team==0&&u.hp>0&&
                dist(u.x,u.y,best%b.w,best/b.w)<sq(Math.max(u.arm.range,9)+5))return;
        int[] cells=new int[mobile.members.size()];
        int n=0;
        for(int r=0;r<=3&&n<cells.length;r++)for(int j=-r;j<=r&&n<cells.length;j++)
            for(int i=-r;i<=r&&n<cells.length;i++){
                if(Math.max(Math.abs(i),Math.abs(j))!=r)continue;
                int q=best+i+j*b.w;
                if(mobile.armor&&(i%3!=0||j%3!=0))continue;
                if(b.open(q,mobile.armor)&&b.inside[q]==null&&b.clear(best%b.w+.5f,best/b.w+.5f,q%b.w+.5f,q/b.w+.5f,mobile.armor))
                    cells[n++]=q;
            }
        if(n<cells.length)return;
        patrol=mobile;stageX=best%b.w;
        patrol.site=a;patrol.dest=best;patrol.phase=INTERCEPT;patrol.reserve=true;
        for(int i=0;i<n;i++){
            Unit u=patrol.members.get(i);int q=cells[i];
            u.x=u.px=q%b.w+.5f;u.y=u.py=q/b.w+.5f;
            u.begin(q,Battle.HOLD,-1);
        }
    }

    /** Group by the nearest occupied pad. Use a real raider near the center
     * of the column, so the predicted route starts on passable ground. */
    private List<Unit> columns(Battle b){
        float[] x=new float[PADS],y=new float[PADS];
        int[] weight=new int[PADS];
        Unit[] center=new Unit[PADS];
        for(int pass=0;pass<2;pass++)for(Unit u:b.units){
            if(u==null||u.team!=0||u.hp<=0||u.x<ZONE+3)continue;
            int goal=extracting?u.goal:b.withdrawal.pad(b,u);
            int lane=Math.max(0,Math.min(PADS-1,Math.round((goal/b.w-b.h*.2f)/(b.h*.3f))));
            if(pass==0){
                x[lane]+=u.x*MEN[u.type];y[lane]+=u.y*MEN[u.type];weight[lane]+=MEN[u.type];
            }else{
                float cx=x[lane]/weight[lane],cy=y[lane]/weight[lane];
                Unit best=center[lane];
                if(best==null||dist(u.x,u.y,cx,cy)<dist(best.x,best.y,cx,cy))center[lane]=u;
            }
        }
        var result=new ArrayList<Unit>();
        for(int k=0;k<2;k++){
            int lane=0;
            for(int i=1;i<PADS;i++)if(weight[i]>weight[lane])lane=i;
            if(weight[lane]==0)break;
            result.add(center[lane]);weight[lane]=0;
        }
        return result;
    }

    /** Sample the movement code's actual corner choices through gates, alleys and ridges.
     * This cursor is never inserted into the battle or into its spatial index. */
    private List<Point> route(Battle b,Unit raider){
        boolean big=raider.type>=2;
        var cursor=new Unit();
        cursor.x=raider.x;cursor.y=raider.y;
        cursor.field=b.path(extracting?raider.goal:b.withdrawal.pad(b,raider),big);
        var route=new ArrayList<Point>();
        float elapsed=0;
        for(int n=0;n<96&&cursor.x>=ZONE+3;n++){
            int q=b.cell(cursor.x,cursor.y);
            if(cursor.field.d[q]<=0)break;
            b.guide(cursor,q,big);
            float dx=cursor.wx-cursor.x,dy=cursor.wy-cursor.y;
            float length=(float)Math.sqrt(dx*dx+dy*dy);
            if(length<.01f)break;
            float t=Math.min(1,5/length);
            cursor.x+=t*dx;cursor.y+=t*dy;
            elapsed+=t*length/SPEED[raider.type];
            int cell=b.cell(cursor.x,cursor.y);
            if(cursor.x>=ZONE+5&&b.inside[cell]==null&&b.open(cell,big))
                route.add(new Point(cell,elapsed));
        }
        return route;
    }
    private static boolean eligible(Squad s){
        return s.team==1&&s.phase!=FALL_BACK&&s.post==null&&s.ambush==null
            &&s.suppression<.42f&&s.members.size()*2>s.strength;
    }
    private float priority(Squad s,Unit column){
        Unit u=s.leader();
        float distance=(float)Math.sqrt(dist(u.x,u.y,column.x,column.y));
        return distance+Math.max(0,u.x-column.x)*2-(s.reserve?12:0)-(s.phase==INTERCEPT?10:0);
    }
    /** Compare time to contact along both paths, favoring covered positions with a
     * clear field of fire. Leave the final stretch uncontested by the blocking force. */
    private Order block(Battle b,Squad s,List<Point> path,int other){
        Unit u=s.leader();
        var reach=b.path(b.cell(u.x,u.y),s.armor);
        float best=-Float.MAX_VALUE;
        Order result=null;
        int range=s.armor?8:5;
        for(Point p:path){
            int cx=p.cell%b.w,cy=p.cell/b.w;
            if(other>=0&&dist(cx,cy,other%b.w,other/b.w)<sq(10))continue;
            for(int j=-range;j<=range;j+=2)for(int i=-range;i<=range;i+=2){
                int x=cx+i,y=cy+j;
                if(x<ZONE+range+3||x>=b.w-2||y<2||y>=b.h-2||i*i+j*j>range*range)continue;
                int q=b.slot(x,y),d=reach.d[q];
                if(d<0||b.inside[q]!=null||!b.sight(x+.5f,y+.5f,cx+.5f,cy+.5f))continue;
                float margin=p.seconds-d/SPEED[u.type];
                if(margin<(extracting?-.6f:-8f))continue;
                float score=4*Math.min(2,margin)-d*.1f-Math.abs(j)*.3f;
                if(!s.armor)score+=b.coverScore(x+.5f,y+.5f,cx+.5f,cy+.5f);
                if(s.phase==INTERCEPT&&dist(x,y,s.dest%b.w,s.dest/b.w)<9)score+=5;
                if(score>best){result=new Order(q,p.cell,false);best=score;}
            }
        }
        return result;
    }
    void review(Battle b,List<Squad> squads){
        if(b.raid==null||b.shipCount==0)return;
        if(!alarm)for(Squad s:squads)if(s.team==1&&s.ambush!=null&&!s.ambush.quiet){alarm=true;break;}
        if(b.tick<next&&extracting==b.withdrawal.active&&completed==b.raid.done())return;
        width=b.w;extracting=b.withdrawal.active;completed=b.raid.done();
        next=b.tick+(extracting?2:3)*HZ;
        orders.clear();
        if(!extracting&&completed==0){
            boolean contact=false;
            for(int i=0;i<b.raid.total();i++){
                Base a=b.bases.get(b.raid.site(i));
                if(a.contested||a.capture<1||a.damage>0){contact=true;break;}
            }
            if(!contact&&!alarm)return;
        }
        List<Unit> lanes=columns(b);
        if(lanes.isEmpty())return;
        if(!extracting&&completed==0&&lanes.get(0).x<stageX+3)return;
        int other=-1;
        for(int i=0;i<(extracting||completed>0?2:1);i++){
            Unit column=lanes.get(i%lanes.size());
            var path=route(b,column);
            var candidates=new ArrayList<Squad>();
            for(Squad s:squads)if(eligible(s)&&!orders.containsKey(s)&&
                    (s.reserve||s.phase==INTERCEPT||extracting))candidates.add(s);
            candidates.sort(Comparator.comparingDouble(s->priority(s,column)));
            for(int j=0;j<Math.min(3,candidates.size());j++){
                Squad s=candidates.get(j);
                Order target=block(b,s,path,other);
                if(target==null)continue;
                orders.put(s,target);other=target.crossing;
                break;
            }
            if(extracting&&orders.size()==i&&!candidates.isEmpty()){
                // A trailing squad cannot win a footrace to the pad. Chase the
                // closest stragglers instead, without entering the landing zone.
                Squad s=candidates.get(0);
                Unit u=s.leader(),rear=null;
                float best=sq(24);
                for(Unit v:b.units)if(v!=null&&v.team==0&&v.hp>0&&v.x>=ZONE+8){
                    float d=dist(u.x,u.y,v.x,v.y);
                    if(d<best){rear=v;best=d;}
                }
                if(rear!=null){
                    int q=b.nearest(b.cell(rear.x-3,rear.y),s.armor);
                    if(q%b.w>=ZONE+5)orders.put(s,new Order(q,q,true));
                }
            }
        }
    }
    boolean order(Battle b,Squad s){
        Order plan=orders.get(s);
        if(plan==null||!eligible(s)){
            if(s.phase==INTERCEPT){
                if(patrol==s&&!extracting&&completed==0&&eligible(s)&&orders.isEmpty())return true;
                s.phase=null;
            }
            return false;
        }
        if(s.phase==INTERCEPT&&dist(plan.cell%b.w,plan.cell/b.w,s.dest%b.w,s.dest/b.w)<4&&b.open(s.dest,s.armor))return true;
        if(plan.pursuit&&!pursued){
            b.command.alert("Defenders pursuing the rear guard",plan.cell);pursued=true;
        }else if(!plan.pursuit&&!warned){
            b.command.alert("Reserve moving to cut off extraction",plan.cell);warned=true;
        }
        s.phase=INTERCEPT;s.since=b.tick;s.post=null;s.flank=null;s.dest=plan.cell;
        if(s.site==null)s.site=b.bases.get(b.raid.site(0));
        for(int i=0;i<s.members.size();i++){
            Unit u=s.members.get(i);
            int lateral=(i%4+1)/2*(i%2==0?1:-1)*(s.armor?3:1);
            int q=b.cell(s.dest%b.w+i/4,s.dest/b.w+lateral);
            if(!b.open(q,s.armor)||b.inside[q]!=null)q=s.dest;
            u.assign(q,ATTACK_MOVE,-1,false);
            if(i>0&&dist(u.x,u.y,s.dest%b.w,s.dest/b.w)>100)u.via=s.dest;
        }
        return true;
    }
    boolean contested(){
        for(Squad s:orders.keySet())if(s.phase==INTERCEPT&&s.health()>0)return true;
        return false;
    }
    void arrows(List<Squad> squads,List<Command.Arrow> arrows){
        for(Squad s:squads)if(s.phase==INTERCEPT&&orders.containsKey(s)){
            Unit lead=s.leader();
            arrows.add(new Command.Arrow(lead.x,lead.y,s.dest%width+.5f,s.dest/width+.5f,1));
        }
    }
}
