package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;

/** Join service lanes at their gates. A route is shared by traffic, street art
 * and the clearance pass that keeps the carriageway free of fortifications. */
final class RoadNetwork {
    private final Battle b;
    private final List<Theater.Road> roads;
    private final int[] cost,prev,price;
    private final Map<Base,List<Gate>> gates=new HashMap<>();
    private record Gate(int cell,int inner){}
    private record Step(int cell,int cost) implements Comparable<Step>{
        public int compareTo(Step s){return cost==s.cost?cell-s.cell:cost-s.cost;}
    }
    RoadNetwork(Battle b,List<Theater.Road> roads){
        this.b=b;this.roads=roads;
        int size=b.w*b.h;
        cost=new int[size];prev=new int[size];price=new int[size];
        for(var f:b.features){
            for(int y=f.y()-f.ry()-3;y<f.y()+f.ry()+3;y++)
                for(int x=f.x()-f.rx()-3;x<f.x()+f.rx()+3;x++)
                    price[b.slot(x,y)]=f.rocks()?35:24;
        }
        for(Base a:b.bases){
            for(int y=a.y-a.deep-1;y<=a.y+a.deep+1;y++)
                Arrays.fill(price,b.slot(a.x-a.wide-1,y),b.slot(a.x+a.wide+2,y),-1);
            var ports=new ArrayList<Gate>();
            for(int i=-1;i<=1;i+=2)for(int j=-1;j<=1;j+=2){
                int x=a.x+i*(a.w+LANE),y=a.y+j*(a.h+LANE);
                int inner=b.slot(x,y);
                ports.add(new Gate(b.slot(a.x+i*(a.wide+2),y),inner));
                ports.add(new Gate(b.slot(x,a.y+j*(a.deep+2)),inner));
            }
            gates.put(a,ports);
        }
        // Lay a trunk from the port district across the colony. A second
        // landing approach and a cross street let armor bypass a defended gate.
        Base hq=b.bases.get(0),west=b.bases.stream().min(Comparator.comparingInt(a->a.x)).orElseThrow();
        var connected=new ArrayList<Base>();connected.add(west);
        var missing=new ArrayList<>(b.bases);missing.remove(west);
        var links=new HashSet<Long>();
        while(!missing.isEmpty()){
            Base from=null,to=null;
            float best=Float.MAX_VALUE;
            for(Base a:connected)for(Base c:missing){
                float d=dist(a.x,a.y,c.x,c.y);
                if(d<best){from=a;to=c;best=d;}
            }
            link(gates.get(from),gates.get(to),4);
            links.add(pair(from,to));
            connected.add(to);missing.remove(to);
        }
        Base first=null,second=null;
        float best=Float.MAX_VALUE;
        for(Base a:b.bases)for(Base c:b.bases){
            if(a==c||links.contains(pair(a,c)))continue;
            float d=dist(a.x,a.y,c.x,c.y);
            if(d<best){best=d;first=a;second=c;}
        }
        if(first!=null)link(gates.get(first),gates.get(second),3.5f);
        link(edge(PAD+7,b.h/2),gates.get(west),4.6f);
        int flank=west.y<b.h/2?2:0;
        int y=Math.round(b.padY(flank));
        Base far=b.bases.stream().filter(a->a!=west)
            .min(Comparator.comparingDouble(a->dist(ZONE,y,a.x,a.y))).orElse(west);
        link(edge(PAD+7,y),gates.get(far),3.6f);
        link(gates.get(hq),edge(b.w-1,hq.y+hq.h+LANE),4.6f);
    }
    private long pair(Base a,Base c){
        int u=b.slot(a.x,a.y),v=b.slot(c.x,c.y);
        return ((long)Math.min(u,v)<<32)|Math.max(u,v);
    }
    private List<Gate> edge(int x,int y){
        int p=b.slot(x,y);
        return List.of(new Gate(p,p));
    }
    private void link(List<Gate> start,List<Gate> end,float width){
        Arrays.fill(cost,Integer.MAX_VALUE);
        var open=new PriorityQueue<Step>();
        for(Gate g:start){
            cost[g.cell]=0;prev[g.cell]=-1;
            open.add(new Step(g.cell,0));
        }
        int[] delta={1,b.w,-1,-b.w};
        while(!open.isEmpty()){
            Step next=open.poll();
            int p=next.cell;
            if(cost[p]!=next.cost)continue;
            for(Gate target:end)if(p==target.cell){
                var path=new ArrayList<Integer>();
                int at=p,previousDirection=0;
                if(target.inner!=p)path.add(target.inner);
                while(prev[at]!=-1){
                    int direction=at-prev[at];
                    if(direction!=previousDirection)path.add(at);
                    previousDirection=direction;
                    price[at]=3;
                    at=prev[at];
                }
                path.add(at);
                for(Gate g:start)if(g.cell==at&&g.inner!=at)path.add(g.inner);
                pave(path,width);
                return;
            }
            for(int dir:delta){
                int q=p+dir;
                if(q<0||q>=price.length||price[q]<0||q%b.w<PAD+7||q/b.w<2||q/b.w>b.h-2)continue;
                int turn=prev[p]!=-1&&p-prev[p]!=dir?42:0;
                int value=next.cost+10+turn+price[q];
                if(value>=cost[q])continue;
                cost[q]=value;prev[q]=p;
                open.add(new Step(q,value));
            }
        }
        throw new IllegalStateException("No route between compound gates");
    }
    /** Round corners, then resample at the spacing used by civilian traffic. */
    private void pave(List<Integer> path,float width){
        int last=path.get(0);
        float x=last%b.w,y=last/b.w;
        int index=1;
        for(int i=1;i<path.size();i++){
            int cell=path.get(i),after=path.get(Math.min(i+1,path.size()-1));
            float u=cell%b.w,v=cell/b.w;
            float dx=after%b.w-u,dy=after/b.w-v;
            float radius=Math.min(3,Math.min(Math.abs(u-x)+Math.abs(v-y),Math.abs(dx)+Math.abs(dy))*.45f);
            float ax=u+Math.signum(x-u)*radius,ay=v+Math.signum(y-v)*radius;
            float bx=u+Math.signum(dx)*radius,by=v+Math.signum(dy)*radius;
            int steps=Math.max(1,Math.round((float)Math.sqrt(dist(x,y,ax,ay))/2));
            float px=x,py=y;
            for(int j=1;j<=steps;j++){
                float nx=x+(ax-x)*j/steps,ny=y+(ay-y)*j/steps;
                if(dist(px,py,nx,ny)>.001f)roads.add(new Theater.Road(px,py,nx,ny,width,index++));
                px=nx;py=ny;
            }
            steps=radius==0?0:Math.max(1,Math.round(radius));
            for(int j=1;j<=steps;j++){
                float t=j/(float)steps,s=1-t;
                float nx=s*s*ax+2*s*t*u+t*t*bx,ny=s*s*ay+2*s*t*v+t*t*by;
                if(dist(px,py,nx,ny)>.001f)roads.add(new Theater.Road(px,py,nx,ny,width,index++));
                px=nx;py=ny;
            }
            x=bx;y=by;
        }
    }
}
