package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;
import static dropamarine.Scenery.*;

/** Furnishes the map with solid objects: walled compounds, container yards, fuel dumps, checkpoints and field positions. */
final class Works {
    static final int[] CARGO={0xffb4563f,0xff527f96,0xffc7a04d,0xff6d8c63,0xffc4c0b4,0xff84608c};
    final Battle b;
    final Scenery s;
    final Random r;
    final boolean[] lane;
    private final List<Prop> batch=new ArrayList<>();
    private int reachArmor,reachFoot;
    private boolean crashed;
    Works(Battle b,Scenery s,District d,Random r){
        this.b=b;this.s=s;this.r=r;lane=b.threshold.clone();
        for(Theater.Road a:d.roads)pave(a.x(),a.y(),a.ex(),a.ey(),a.width()*.5f+.9f);
        for(District.Block a:d.blocks)pave(a.x(),a.y(),a.toX(),a.toY(),1.5f);
        for(Base a:b.bases){
            // Service lanes, wide enough for armor, run right through and leave by the gates.
            for(int j=-1;j<=1;j+=2){
                float x=a.x+j*(a.w+LANE),y=a.y+j*(a.h+LANE);
                pave(x,a.y-a.deep-1,x,a.y+a.deep+1,1.5f);pave(a.x-a.wide-1,y,a.x+a.wide+1,y,1.5f);
            }
        }
        survey();
        for(int i=0;i<b.bases.size();i++)compound(b.bases.get(i),Theater.kind(b.bases.get(i),i));
        roads(d);
        for(District.Block a:d.blocks)yard(a);
        for(int side=0;side<2;side++)for(int y=6;y<b.h-8;y+=9+r.nextInt(5)){
            int x=side==0?ZONE+2+r.nextInt(3):b.w-18-r.nextInt(3);
            put(r.nextInt(3)==0?CRATES:BAGS,x,y,1);
            if(r.nextBoolean())put(BARRIER,x+(side==0?3:-3),y+3,1);
            commit();
        }
        for(int i=0;i<60&&!crashed;i++){
            put(CRASH,(int)(b.w*(.25f+r.nextFloat()*.4f)),4+r.nextInt(b.h-14),0);
            crashed=commit();
        }
        for(int i=0;i<b.w*b.h/80;i++)field(ZONE+2+r.nextInt(b.w-ZONE-20),3+r.nextInt(b.h-8));
        b.history.barricade(this);
        s.props.sort(Comparator.comparingDouble(p->p.y));
    }
    void pave(float x,float y,float ex,float ey,float half){
        int n=1+(int)(2*Math.sqrt(dist(x,y,ex,ey)));
        int k=(int)Math.ceil(half);
        for(int i=0;i<=n;i++){
            float u=x+(ex-x)*i/n,v=y+(ey-y)*i/n;
            for(int q=(int)v-k;q<=(int)v+k;q++)for(int p=(int)u-k;p<=(int)u+k;p++)
                if(p>=0&&q>=0&&p<b.w&&q<b.h&&dist(p+.5f,q+.5f,u,v)<sq(half+.35f))lane[b.slot(p,q)]=true;
        }
    }
    void survey(){b.clearances();reachArmor=reach(true);reachFoot=reach(false);}
    int reach(boolean big){
        int n=0;
        for(int i=0;i<b.blocks.length;i++)if(b.open(i,big))n++;
        return n;
    }
    boolean put(int kind,int x,int y,int turn){
        int w=turn==0?WIDE[kind]:DEEP[kind],h=turn==0?DEEP[kind]:WIDE[kind];
        if(x<ZONE||y<2||x+w>b.w-14||y+h>b.h-2)return false;
        int[] cells=new int[w*h];
        int used=0;
        for(int i=0;i<cells.length;i++){
            int q=b.slot(x+i%w,y+i/w);
            // A gun nest is a horseshoe with room for the crew.
            if(kind!=NEST||i!=4&&i!=(turn==0?5:7))cells[used++]=q;
            if(b.blocks[q]!=0||b.soft[q]!=0||lane[q])return false;
        }
        Prop p=new Prop();
        p.kind=kind;p.turn=turn;p.x=p.px=x+w*.5f;p.y=p.py=y+h*.5f;p.angle=p.pangle=turn*1.5707963f;
        p.hp=TOUGH[kind];p.cells=cells=Arrays.copyOf(cells,used);p.reach=(WIDE[kind]-1)*.5f;
        p.color=kind<=STACK?CARGO[r.nextInt(CARGO.length)]:kind==PIPES||kind==SHED?0xffb9b3a6:0xffd8d3c8;
        for(int q:cells)if(SOLID[kind])b.blocks[q]=-1;else b.soft[q]=(byte)(kind==FENCE?2:1);
        batch.add(p);
        return true;
    }
    /** A parked car, off every road and lane. */
    void park(float x,float y,float angle){
        for(float i=-.7f;i<=.7f;i+=.35f){
            int q=b.cell(x+i*(float)Math.cos(angle),y+i*(float)Math.sin(angle));
            if(lane[q]||b.blocks[q]!=0||b.soft[q]!=0)return;
        }
        s.add(x,y,angle,0,r);
    }
    /** Inside the walls of a site. Street furniture stays out. */
    boolean inside(float x,float y){
        for(Base a:b.bases)if(Math.abs(x-a.x)<a.wide+1&&Math.abs(y-a.y)<a.deep+1)return true;
        return false;
    }
    /** Keep the last group of objects unless it walls something in. */
    boolean commit(){
        if(batch.isEmpty())return false;
        b.clearances();
        int armor=reach(true),foot=reach(false);
        // What the objects themselves take up is fine. Anything beyond that has been walled in.
        int margin=50,taken=30;
        for(Prop p:batch){taken+=p.cells.length;if(SOLID[p.kind])margin+=(WIDE[p.kind]+2)*(DEEP[p.kind]+2);}
        boolean fits=armor>reachArmor-margin&&foot>reachFoot-taken;
        for(Base a:b.bases)if(!b.wide[b.approach(a)]||!b.foot[b.approach(a)]||!b.wide[b.slot(a.x+a.w+2,a.y)])fits=false;
        if(!b.wide[b.slot(b.w-6,b.h/2)])fits=false;
        if(fits)for(FloorPlan f:b.plans)if(!b.foot[f.center]){fits=false;break;}
        if(fits){s.props.addAll(batch);reachArmor=armor;reachFoot=foot;}
        else{
            for(Prop p:batch)for(int q:p.cells)if(SOLID[p.kind])b.blocks[q]=0;else b.soft[q]=0;
            b.clearances();
        }
        batch.clear();
        return fits;
    }
    /** A run of wall or fence. Roads and anything already standing leave a gap, which becomes the gate. */
    void run(int kind,int x,int y,int length,int turn){
        for(int i=0;i+3<=length;)i+=put(kind,turn==0?x+i:x,turn==0?y:y+i,turn)?3:1;
    }
    void compound(Base a,int type){
        int hw=a.wide,hh=a.deep,x=a.x,y=a.y;
        boolean fort=type==0||type==1||type==8||type==10,yard=type==2||type==4||type==7||type==11;
        int kind=type==5||type==9?PLANTER:type==11||type==7||type==3?FENCE:WALL;
        // Closed all round. The service lanes lead out through the gates.
        run(kind,x-hw,y-hh,2*hw,0);commit();run(kind,x-hw,y+hh-1,2*hw,0);commit();
        run(kind,x-hw,y-hh+1,2*hh-2,1);commit();run(kind,x+hw-1,y-hh+1,2*hh-2,1);commit();
        for(int i=0;i<4;i++){
            boolean right=(i&1)==1,low=i>=2;
            if(!fort&&i%3!=0)continue;
            int tower=type==1||type==8?BUNKER:POST,n=tower==BUNKER?4:3;
            put(tower,right?x+hw-n:x-hw+1,low?y+hh-n:y-hh+1,0);commit();
        }
        // Firing positions cover the gates on the landing side, and the far gates of fortified sites.
        for(int j:new int[]{-1,1}){
            int gate=y+j*(a.h+LANE);
            put(NEST,x-hw-5,gate+(j<0?-6:3),0);commit();
            put(fort?HEDGEHOG:BARRELS,x-hw-3,gate-j*3,0);put(fort?HEDGEHOG:CRATES,x-hw-5,gate-j*4,0);
            put(BAGS,x-hw+2,gate+(j<0?2:-5),1);put(BAGS,x-hw+2,gate+(j<0?-5:2),1);
            commit();
            if(fort){put(BAGS,x+hw+2,gate+(j<0?2:-5),1);put(BARRIER,x+hw+3,gate+(j<0?-5:2),1);commit();}
        }
        // Sheds, tents and stores line the outer walls between the lanes.
        for(int side:new int[]{-1,1})for(int i=-hw+5;i<hw-5;i+=4+r.nextInt(3)){
            int row=side<0?y-hh+2:y+hh-4,n=r.nextInt(8);
            if(type==3){
                // The landing fields stay open.
                if(Math.abs(i)>a.w)continue;
                put(n<4?BOX:CRATES,x+i,row,0);
            }else if(yard){
                put(r.nextInt(3)==0?STACK:BOX,x+i,row,0);
                if(n<5)put(BOX,x+i,row+1,0);
            }else if(type==8||type==0||type==1)put(n<4?TENT:n<6?BOX:SHED,x+i,row,0);
            else put(n<3?SHED:n<5?PLANTER:n<6?BOX:PIPES,x+i,row,0);
            commit();
        }
        for(int side:new int[]{-1,1})for(int j=-hh+6;j<hh-7;j+=3+r.nextInt(4)){
            int u=x+side*((a.w+hw)/2+2)-1,n=r.nextInt(9);
            if(type==3||type==6)continue;
            if(yard&&n<5){put(n<2?STACK:BOX,u,y+j,1);if(n<4)put(BOX,u+1,y+j,1);}
            else if(n<2)put(CRATES,u,y+j,0);
            else if(n==2)put(BARRELS,u+1,y+j,0);
            else if(n==3)put(GENERATOR,u,y+j,0);
            else if(n==4)put(PIPES,u,y+j,1);
            commit();
        }
        // Fuel stands in rows, where one hit takes the whole dump along.
        int tanks=type==6?10:type==4||type==3?4:type==7||type==1||type==8?2:0;
        for(int i=0;i<tanks;i++){
            int side=type==6&&i>=5?-1:1,k=i%5;
            if(type==6)put(FUEL,x+side*((a.w+hw)/2+3)-1,y-7+k*3,0);
            else put(FUEL,x+i%2*3-2,y+(i<2?hh-4:-hh+2),0);
            commit();
        }
        if(type==5||type==0||type==9||type==2){put(WATER,x+hw-4,y+hh-4,0);commit();}
        if(type==3&&hw>=27){
            // Freight haulers caught on the ground.
            put(LIFTER,x+Theater.FIELD-3,y-5,0);commit();
            put(LIFTER,x+Theater.FIELD-3,y+2,0);commit();
            put(LIFTER,x-Theater.FIELD-3,y-1,0);commit();
        }
        // Parking bays on the outer strips.
        for(int side:new int[]{-1,1})for(int i=-hh+5;i<hh-4;i++)
            if(type!=3&&r.nextInt(5)<2)park(x+side*(hw-2.2f),y+i*1.25f+.5f,side<0?0:(float)Math.PI);
        survey();
    }
    void roads(District d){
        for(Theater.Road a:d.roads){
            float dx=a.ex()-a.x(),dy=a.ey()-a.y(),len=(float)Math.sqrt(dx*dx+dy*dy)+.001f;
            float nx=-dy/len,ny=dx/len;
            if(inside(a.x(),a.y()))continue;
            if(a.index()%4==0){
                int side=a.index()%8==0?1:-1;
                s.lamp(a.x()+nx*side*(a.width()*.5f+.6f),a.y()+ny*side*(a.width()*.5f+.6f),(float)Math.atan2(-ny*side,-nx*side));
            }
            if(a.index()%6!=3||r.nextInt(3)==0)continue;
            int turn=Math.abs(dx)>Math.abs(dy)?0:1,kind=r.nextInt(3)==0?BAGS:BARRIER;
            for(int side:new int[]{-1,1}){
                float off=a.width()*.5f+1.9f;
                put(kind,(int)(a.x()+nx*side*off-(turn==0?1:0)),(int)(a.y()+ny*side*off-(turn==0?0:1)),turn);
            }
            commit();
        }
    }
    void yard(District.Block a){
        int side=r.nextBoolean()?1:-1,n=r.nextInt(9),e=a.radius(),x=a.x()+(side>0?e+1:-e-4),y=a.y()+r.nextInt(3)-1;
        // Garden walls and fences close the gap to the next building.
        for(int k=0;k<4;k++){
            if(r.nextInt(3)==0)continue;
            boolean across=k<2;
            int s=k%2==0?1:-1,c=across?a.y()+(r.nextBoolean()?-e:e-1):a.x()+(r.nextBoolean()?-e:e-1);
            int from=(across?a.x():a.y())+(s>0?e:-e-1),gap=0;
            while(gap<17){
                int u=across?from+s*gap:c,v=across?c:from+s*gap;
                if(u<ZONE||v<3||u>b.w-15||v>b.h-4){gap=99;break;}
                if(b.blocks[b.slot(u,v)]!=0)break;
                gap++;
            }
            if(gap<3||gap>16)continue;
            int start=s>0?from:from-gap+1;
            run(r.nextInt(3)==0?WALL:FENCE,across?start:c,across?c:start,gap,across?0:1);
            commit();
        }
        if(n==0){put(GENERATOR,x,y,1);put(BARRELS,x+1,y,0);}
        else if(n<3)put(PLANTER,a.x()-1,a.y()+(side>0?e+1:-e-2),0);
        else if(n==3){put(CRATES,x,y,0);put(BARRELS,x,y+1,0);put(CRATES,x+1,y+2,0);}
        else if(n==4){put(BOX,x,y,1);put(BOX,x+1,y,1);}
        else if(n<7)put(SHED,x,y,0);
        else if(n==7)put(TENT,x,y,1);
        commit();
        for(int k:new int[]{-1,1})for(int i=-1;i<=1;i++)if(r.nextInt(3)>0)park(a.x()+k*(e+1.4f),a.y()+i*2.1f,1.57f);
        survey();
    }
    /** Something to fight over in the open ground between districts. */
    void field(int x,int y){
        for(Base a:b.bases)if(Math.abs(x-a.x)<a.wide+5&&Math.abs(y-a.y)<a.deep+4)return;
        int turn=r.nextInt(4)==0?0:1;
        switch(r.nextInt(13)){
            case 0,1 -> {put(NEST,x,y,0);put(BAGS,x,y-3,1);put(BAGS,x,y+3,1);}
            case 2 -> {for(int i=0;i<3;i++)put(BAGS,turn==1?x+(i&1):x+i*3,turn==1?y+i*3:y+(i&1),turn);}
            case 3 -> {put(BOX,x,y,0);put(STACK,x,y+1,0);put(CRATES,x+4,y,0);}
            case 4 -> {put(PIPES,x,y,0);put(PIPES,x,y+2,0);put(BARRELS,x+4,y+1,0);}
            case 5 -> {for(int i=0;i<3;i++)put(i==1?WALL:BARRIER,turn==1?x:x+i*4,turn==1?y+i*4:y,turn);}
            case 6 -> {put(SHED,x,y,0);put(BOX,x+4,y,1);put(BARRELS,x,y+3,0);put(FENCE,x,y-2,0);put(FENCE,x+3,y-2,0);}
            case 7 -> {put(TENT,x,y,0);put(TENT,x,y+3,0);put(CRATES,x+4,y+1,0);put(BAGS,x-2,y+1,1);}
            case 8 -> {for(int i=0;i<5;i++)put(HEDGEHOG,x+(i&1)*2,y+i*2,0);}
            case 9 -> {put(FUEL,x,y,0);put(BARRELS,x+3,y+1,0);put(BAGS,x-1,y-1,1);}
            case 10 -> {run(WALL,x,y,9,0);run(WALL,x,y+1,6,1);put(CRATES,x+2,y+2,0);}
            case 11 -> {put(BUNKER,x,y,0);put(BAGS,x-2,y,1);put(HEDGEHOG,x-4,y-1,0);put(HEDGEHOG,x-4,y+3,0);}
            default -> {put(WATER,x,y,0);put(PLANTER,x-1,y+3,0);put(CRATES,x+3,y,0);}
        }
        commit();
    }
}
