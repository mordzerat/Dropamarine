package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;

/** Allocate on the order, never per frame. Vehicles on the same approach keep
 * their relative left/right order, with staggered ranks behind the first. */
final class ArmorFormation {
    private final Battle b;
    private final Map<Unit,Integer> slots=new IdentityHashMap<>();
    private final int[] occupied=new int[CAP];
    private int count;
    private int capture=-1;

    // A capture queued while a site was standing had to aim for its
    // perimeter. The instant it falls the footprint is drivable too.
    static void cleared(Battle b,int center){
        for(int team=0;team<2;team++){
            List<Unit> group=new ArrayList<>();
            for(Unit u:b.units)if(u!=null&&u.hp>0&&u.team==team&&u.type>=2&&u.queue!=null
                    &&!u.queue.isEmpty()&&u.queue.peek()[4]==center)group.add(u);
            if(group.isEmpty())continue;
            var ranks=new ArmorFormation(b,group,center,null,false,false,false);
            for(Unit u:group)u.queue.peek()[0]=ranks.slots.get(u);
        }
    }

    // Orders issued directly to several hulls can share a single destination.
    // Assign the ranks once, leaving any queued legs and exact evac pads alone.
    static void spreadShared(Battle b,Unit lead){
        lead.formationChecked=true;
        List<Unit> group=null;
        for(Unit v:b.units)if(v!=null&&v.hp>0&&v.team==lead.team&&v.type>=2&&v.order==MOVE
                &&!v.formationChecked&&v.goal==lead.goal&&v.via<0){
            if(group==null){group=new ArrayList<>();group.add(lead);}
            group.add(v);
            v.formationChecked=true;
        }
        if(group==null)return;
        var ranks=new ArmorFormation(b,group,lead.goal,null,false,false,false);
        for(Unit v:group){
            v.goal=ranks.slots.get(v);v.field=null;v.guided=false;
        }
    }

    static ArmorFormation manual(Battle b,int dest,FloorPlan plan,int focus,boolean queued){
        List<Unit> group=new ArrayList<>();
        for(Unit u:b.units)if(u!=null&&u.selected&&u.hp>0&&u.type>=2)group.add(u);
        if(group.isEmpty())return null;
        // A click anywhere on the roof refers to the whole footprint.
        if(plan!=null)dest=plan.center;
        boolean hunter=focus>=0&&focus<CAP;
        return new ArmorFormation(b,group,dest,plan,queued,hunter,true);
    }
    static ArmorFormation squad(Battle b,Command.Squad s){
        Base a=s.site;
        boolean storm=a!=null&&s.phase==Command.Phase.ASSAULT;
        FloorPlan plan=storm?b.inside[b.slot(a.x,a.y)]:null;
        return new ArmorFormation(b,s.members,s.dest,plan,false,false,false);
    }
    private static int origin(Battle b,Unit u,boolean queued){
        if(queued&&u.queue!=null&&!u.queue.isEmpty())return u.queue.getLast()[0];
        if(queued&&u.order!=HOLD)return u.goal;
        return b.cell(u.x,u.y);
    }
    private ArmorFormation(Battle b,List<Unit> group,int dest,FloorPlan plan,boolean queued,boolean hunter,boolean manual){
        this.b=b;
        int n=group.size();
        if(manual&&n==1&&plan==null&&!hunter){
            slots.put(group.get(0),b.nearest(dest,true));return;
        }
        float x=0,y=0;
        int step=3;
        for(Unit u:group){
            int p=origin(b,u,queued);
            x+=p%b.w;y+=p/b.w;
            if(u.type>2)step=4;
        }
        int tx=dest%b.w,ty=dest/b.w;
        float dx=tx-x/n,dy=ty-y/n;
        if(plan!=null){
            tx=plan.center%b.w;ty=plan.center/b.w;
            if(!manual){dx=tx-dest%b.w;dy=ty-dest/b.w;}
        }
        // Use a cardinal facing to align spacing with the collision grid and
        // keep the forward line parallel to a compound's walls.
        int fx=Math.abs(dx)>=Math.abs(dy)?(dx<0?-1:1):0,fy=fx==0?(dy<0?-1:1):0;
        int ox=dest%b.w,oy=dest/b.w;
        if(plan!=null&&manual){
            capture=plan.center;
            // Wrap larger groups around the compound instead of extending
            // the rear ranks beyond their weapons' effective range.
            if(n<=7){ox=tx-fx*(plan.w/2+2);oy=ty-fy*(plan.h/2+2);}
        }else if(hunter){ox-=fx*7;oy-=fy*7;}
        for(Unit u:b.units){
            if(u==null||u.hp<=0||u.team!=group.get(0).team||u.type<2)continue;
            if(manual?u.selected:group.contains(u))continue;
            int q=origin(b,u,true);
            if(dist(q%b.w,q/b.w,ox,oy)<sq(32))occupied[count++]=q;
        }
        List<Unit> sorted=new ArrayList<>(group);
        sorted.sort(Comparator.comparingInt(u->{
            int p=origin(b,u,queued);
            return -(p%b.w*fx+p/b.w*fy);
        }));
        int cols=Math.min(7,Math.min(n,(int)Math.ceil(Math.sqrt(2*n))));
        int rows=(n+cols-1)/cols;
        for(int row=0;row<rows;row++){
            List<Unit> line=sorted.subList(row*cols,Math.min(n,(row+1)*cols));
            line.sort(Comparator.comparingInt(u->{
                int p=origin(b,u,queued);
                return p/b.w*fx-p%b.w*fy;
            }));
            int back=step*row-(plan!=null&&(!manual||n<=7)||hunter?0:(rows-1)*step/2);
            for(int i=0;i<line.size();i++){
                Unit unit=line.get(i);
                int side=i*step-(line.size()-1)*step/2+(row%2)*step/2;
                int sx=ox-fx*back-fy*side,sy=oy-fy*back+fx*side;
                int q=find(sx,sy,step,tx,ty,plan,hunter,unit);
                slots.put(unit,q);occupied[count++]=q;
            }
        }
    }
    private boolean free(int x,int y,int step){
        for(int i=0;i<count;i++)if(dist(x,y,occupied[i]%b.w,occupied[i]/b.w)<step*step)return false;
        return true;
    }
    private int find(int sx,int sy,int step,int tx,int ty,FloorPlan plan,boolean hunter,Unit unit){
        int best=-1;
        float score=Float.MAX_VALUE;
        // Prefer a nearby lane with sight to the objective. Give the front
        // rank priority inside the capture circle, with supports behind.
        for(int r=0;r<=12&&r*r<score;r++){
            for(int j=-r;j<=r;j++)for(int i=-r;i<=r;i++){
                if(Math.abs(i)!=r&&Math.abs(j)!=r)continue;
                int x=sx+i,y=sy+j;
                if(x<1||y<1||x>=b.w-1||y>=b.h-1||!b.wide[b.slot(x,y)])continue;
                float cost=i*i+j*j;
                if(cost>=score||!free(x,y,step))continue;
                if(plan!=null){
                    if(dist(x,y,tx,ty)>sq(plan.w/2+5))cost+=9;
                    if(!b.sight(x+.5f,y+.5f,tx,ty,true))cost+=36;
                }else if(hunter&&(dist(x,y,tx,ty)>sq(unit.arm.range-1)||!b.sight(x+.5f,y+.5f,tx+.5f,ty+.5f)))cost+=25;
                if(cost<score){score=cost;best=b.slot(x,y);}
            }
        }
        return best>=0?best:b.nearest(b.cell(sx,sy),true);
    }
    void assign(Unit u,int mode,int focus,boolean queued){
        int previous=u.focusId;
        int length=u.queue==null?0:u.queue.size();
        if(focus>=0&&focus<CAP)u.focusId=b.units[focus].id;
        u.assign(slots.get(u),mode,focus,queued);
        if(queued&&u.queue!=null&&!u.queue.isEmpty()){
            u.focusId=previous;
            if(mode==ATTACK_MOVE&&u.queue.size()>length)u.queue.getLast()[4]=capture;
        }
        else u.formationChecked=true;
    }
    /** Keep the unit's own firing lane until the target actually escapes it.
     * Follow from the same side instead of driving to the enemy's center. */
    static int track(Battle b,Unit u,Unit enemy){
        float gx=u.goal%b.w+.5f,gy=u.goal/b.w+.5f;
        if(b.wide[u.goal]&&dist(gx,gy,enemy.x,enemy.y)<sq(u.arm.range-1)&&b.sight(gx,gy,enemy.x,enemy.y))
            return u.goal;
        float dx=u.x-enemy.x,dy=u.y-enemy.y;
        float scale=(u.arm.range*.62f)/Math.max(.01f,(float)Math.sqrt(dx*dx+dy*dy));
        float side=(u.id%3-1)*.42f;
        int q=b.nearest(b.cell(enemy.x+scale*(dx-side*dy),enemy.y+scale*(dy+side*dx)),true);
        if(b.sight(q%b.w+.5f,q/b.w+.5f,enemy.x,enemy.y))return q;
        return b.nearest(b.cell(enemy.x,enemy.y),true);
    }
}
