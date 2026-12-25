package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;

/** A two-cell central hall links paired rooms. Coordinates are map cells.
 * A shared edge lives on the cell to its left or above it. */
final class FloorPlan {
    static final byte WALL=1, WINDOW=2, DOOR=3;
    final int x,y,w,h,center;
    final int[] windows,doors,slots;
    record Room(int stack,int upper,int lower){}
    final List<Room> rooms=new ArrayList<>();
    final Breach.Wave[] waves=new Breach.Wave[2];
    final int[] occupants=new int[2];
    boolean open;

    FloorPlan(Battle b,int cx,int cy,int rx,int ry){
        x=cx-rx;y=cy-ry;w=rx*2;h=ry*2;center=b.slot(cx,cy);
        List<Integer> posts=new ArrayList<>(),entries=new ArrayList<>(),free=new ArrayList<>();
        for(int j=y;j<y+h;j++)for(int i=x;i<x+w;i++)b.inside[b.slot(i,j)]=this;
        int rows=Math.max(2,Math.round(h/4f));
        for(int r=0;r<rows;r++){
            int top=y+r*h/rows,end=y+(r+1)*h/rows,mid=(top+end)/2;
            for(int side=0;side<2;side++){
                int left=side==0?x:cx+1,right=side==0?cx-1:x+w;
                for(int i=left;i<right;i++)if(r>0)b.south[b.slot(i,top-1)]=WALL;
                for(int j=top;j<end;j++)b.east[b.slot(side==0?right-1:left-1,j)]=j==mid?DOOR:WALL;
                // Desks and cabinets sit against partitions, away from the path between doors.
                int inner=side==0?right-1:left;
                b.furniture[b.slot(inner,r==0?end-1:top)]=(byte)(1+(cx+cy+r+side)%3);
                if(right-left>=5&&end-top>=4)b.furniture[b.slot((left+right)/2,end-2)]=2;
                int outer=side==0?left:right-1;
                rooms.add(new Room(b.slot(side==0?cx-1:cx,mid),b.slot(outer,top),b.slot(outer,end-1)));
                for(int j=top;j<end;j++){
                    int p=b.slot(outer,j);
                    exterior(b,p,side==0?-1:1,j==mid&&r==rows/2,j==mid||j==end-1,posts,entries);
                }
            }
        }
        for(int i=x;i<x+w;i++)for(int s:new int[]{-1,1}){
            int p=b.slot(i,s<0?y:y+h-1);
            exterior(b,p,s*b.w,i==cx,i>x&&i<x+w-1&&i%2==0,posts,entries);
        }
        for(int j=y;j<y+h;j++)for(int i=x;i<x+w;i++){
            int p=b.slot(i,j);
            if(b.furniture[p]==0&&!entries.contains(p)&&!posts.contains(p)&&i!=cx&&i!=cx-1)free.add(p);
        }
        windows=posts.stream().mapToInt(i->i).toArray();
        doors=entries.stream().mapToInt(i->i).toArray();
        posts.addAll(free);
        slots=posts.stream().mapToInt(i->i).toArray();
        b.plans.add(this);
    }
    private void exterior(Battle b,int p,int delta,boolean door,boolean window,List<Integer> posts,List<Integer> entries){
        byte edge=WALL;
        if(b.blocks[p+delta]==0&&b.furniture[p]==0){
            if(door){
                edge=DOOR;entries.add(p);
                b.threshold[p+delta]=b.threshold[p+2*delta]=true;
            }else if(window){
                edge=WINDOW;if(!posts.contains(p))posts.add(p);
            }
        }
        (Math.abs(delta)==1?b.east:b.south)[delta<0?p+delta:p]=edge;
    }
    /** Reserve a firing position, favouring the enemy-facing facade and empty rooms. */
    int post(Battle b,Unit u){
        for(int q:slots)b.reserved[q]=0;
        for(Unit v:b.units)if(v!=null&&v!=u&&v.team==u.team&&v.hp>0){
            if(v.garrison==this)b.reserved[v.post]++;
            if(v.queue!=null)for(int[] order:v.queue)if(order[2]==-2)b.reserved[order[0]]++;
        }
        int best=center,score=Integer.MAX_VALUE;
        for(int i=0;i<slots.length;i++){
            int q=slots[i],forward=u.team==0?x+w-1-q%b.w:q%b.w-x;
            int cost=1000*b.reserved[q]+(i<windows.length?0:100)+forward*3+(u.id*7+i*17)%11;
            if(cost<score){score=cost;best=q;}
        }
        return best;
    }
}
