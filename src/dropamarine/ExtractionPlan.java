package dropamarine;

import java.util.*;
import dropamarine.Battle.Field;
import static dropamarine.Battle.*;
import static dropamarine.FleetSupport.Task.SMOKE;

/** One snapshot while the confirmation is open. No orders, support calls or
 * randomness until the player commits. Both plans use the usual movement guide. */
final class ExtractionPlan {
    final byte[] fire;
    final Route fast=new Route(),safer=new Route();
    final String smokeBlock;
    Route selected=fast;
    boolean smoke;

    static final class Route {
        final Map<Unit,Field> orders=new IdentityHashMap<>();
        final List<int[]> lines=new ArrayList<>();
        int risk,exposed,window=30*HZ,screen=-1,priority;

        void add(Battle b,Unit u,Trace trace,int distance,byte[] fire){
            orders.put(u,trace.field);
            window=Math.max(window,Math.round(HZ*(20+2f*distance/SPEED[u.type])));
            if(trace.risk>0)exposed+=MEN[u.type];
            risk+=trace.risk*MEN[u.type];
            // Draw one representative line per cluster instead of hundreds
            // of overlapping arrows. Every unit still gets its own assignment.
            int[] path=trace.cells;
            boolean duplicate=false;
            for(int[] line:lines)if(dist(line[0]%b.w,line[0]/b.w,u.x,u.y)<sq(14)){duplicate=true;break;}
            if(!duplicate&&lines.size()<16)lines.add(path);
            if(u.type>=2)return; // Only dismounted troops benefit from smoke.
            for(int i=1;i<path.length&&i<=21;i++){
                int cell=path[i];
                if(dist(cell%b.w+.5f,cell/b.w+.5f,u.x,u.y)>sq(22))break;
                int score=20-Math.abs(i-10);
                for(int j=Math.max(1,i-6);j<=i+6&&j<path.length;j++)score+=fire[path[j]]*4;
                if(score>priority){priority=score;screen=cell;}
            }
        }
    }

    ExtractionPlan(Battle b){
        fire=new byte[b.w*b.h];
        for(Unit u:b.units)if(u!=null&&u.team==1&&u.hp>0)lane(b,u.x,u.y,u.arm.range);
        for(Base a:b.bases)if(a.owner==1&&a.hp>0&&a.site.defense()>0&&!a.site.damaged())
            lane(b,a.x,a.y,17);
        // Steering smooths corners and large hulls turn gradually. Leave a
        // shoulder beside fire lanes so a turn doesn't clip the exposed edge.
        byte[] penalty=fire.clone();
        for(int q=0;q<fire.length;q++)if(fire[q]>0){
            for(int j=-4;j<=4;j++)for(int i=-4;i<=4;i++){
                if(i*i+j*j>16)continue;
                int p=b.cell(q%b.w+i,q/b.w+j);
                if(penalty[p]==0)penalty[p]=1;
            }
        }
        Map<Integer,Field> detours=new HashMap<>();
        for(Unit u:b.units)if(u!=null&&u.team==0&&u.hp>0&&!Withdrawal.atPad(b,u)){
            boolean big=u.type>=2;
            int start=b.cell(u.x,u.y),goal=b.withdrawal.pad(b,u);
            Field direct=b.path(goal,big);
            int steps=direct.d[start]<0?b.w+b.h:direct.d[start];
            Trace normal=trace(b,u,direct),best=normal;
            fast.add(b,u,normal,steps,fire);
            if(normal.risk>0)for(int i=0;i<b.shipCount;i++){
                int pad=b.cell(PAD,b.padY(b.padForShip(i)));
                Field field=detours.computeIfAbsent(pad*2+(big?1:0),k->detour(b,pad,big,penalty));
                if(field.d[start]<0)continue;
                Trace candidate=trace(b,u,field);
                if(!candidate.arrived||candidate.cells.length>normal.cells.length*1.6f+10)continue;
                if(candidate.risk<best.risk||best!=normal&&candidate.risk==best.risk&&candidate.cells.length<best.cells.length)
                    best=candidate;
            }
            // The pickup clock accounts for real distance, never threat costs.
            safer.add(b,u,best,Math.max(steps,best.cells.length-1),fire);
        }
        smokeBlock=b.support.blocked(b,SMOKE,b.support.source(SMOKE,b.tick));
    }

    private void lane(Battle b,float x,float y,float range){
        for(int j=Math.max(0,(int)(y-range));j<b.h&&j<=y+range;j++)
            for(int i=Math.max(0,(int)(x-range));i<b.w&&i<=x+range;i++){
                int q=b.slot(i,j);
                if(fire[q]>=8||!b.foot[q]&&!b.wide[q]||dist(x,y,i+.5f,j+.5f)>sq(range)||!b.sight(x,y,i+.5f,j+.5f))continue;
                fire[q]=(byte)Math.min(8,fire[q]+(b.covered(i+.5f,j+.5f,x,y)?2:4));
            }
    }

    private record Node(int cell,int cost) {}
    // A private weighted field per occupied pad and footprint. Never rewrite
    // Battle.path() fields shared by the defenders and ordinary move orders.
    private Field detour(Battle b,int pad,boolean big,byte[] penalty){
        Field field=b.new Field(pad,big);
        int[] cost=field.d;
        Arrays.fill(cost,-1);
        PriorityQueue<Node> queue=new PriorityQueue<>(Comparator.comparingInt(Node::cost));
        queue.add(new Node(field.goal,0));cost[field.goal]=0;
        while(!queue.isEmpty()){
            Node node=queue.remove();
            int p=node.cell;
            if(cost[p]!=node.cost)continue;
            for(int k=0;k<4;k++){
                if(k==0&&p%b.w==0||k==1&&p%b.w==b.w-1)continue;
                int q=p+(k==0?-1:k==1?1:k==2?-b.w:b.w);
                if(q<0||q>=cost.length||!b.open(q,big)||!big&&!b.passage(p,q))continue;
                int next=node.cost+1+penalty[q];
                if(cost[q]>=0&&cost[q]<=next)continue;
                cost[q]=next;
                queue.add(new Node(q,next));
            }
        }
        return field;
    }

    private record Trace(Field field,int[] cells,int risk,boolean arrived) {}
    private Trace trace(Battle b,Unit u,Field field){
        Unit cursor=new Unit();
        cursor.x=u.x;cursor.y=u.y;cursor.field=field;
        int[] path=new int[3*(b.w+b.h)];
        int count=1,risk=0;
        path[0]=b.cell(u.x,u.y);
        while(count<path.length&&!Withdrawal.atPad(b,cursor)){
            int p=path[count-1];
            if(field.d[p]<=0)break;
            b.guide(cursor,p,u.type>=2);
            float dx=cursor.wx-cursor.x,dy=cursor.wy-cursor.y;
            float length=(float)Math.sqrt(dx*dx+dy*dy);
            if(length<.001f)break;
            float step=1/Math.max(1,length);
            cursor.x+=dx*step;cursor.y+=dy*step;
            int q=path[count++]=b.cell(cursor.x,cursor.y);
            risk+=fire[q];
        }
        return new Trace(field,Arrays.copyOf(path,count),risk,Withdrawal.atPad(b,cursor));
    }
}
