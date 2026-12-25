package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;
import static dropamarine.FloorPlan.*;

/** Exercise real generated plans, including party walls between adjoining houses. */
public class InteriorTest {
    static void layout(Battle b){
        int[] dirs={1,-1,b.w,-b.w};
        int[] distance=b.new Field(b.slot(5,b.h/2),false).d;
        for(Base a:b.bases)assert b.building(b.slot(a.x,a.y))!=null;
        for(FloorPlan f:b.plans){
            String where=b.world.seed()+" at "+f.x+","+f.y;
            assert f.doors.length>0&&f.windows.length>0:where;
            for(int p:f.doors){
                boolean outside=false;
                for(int d:dirs)if(b.building(p+d)==null&&b.edge(p,p+d)==DOOR){
                    assert b.foot[p+d]&&distance[p+d]>=0:"blocked door "+where;
                    outside=true;
                }
                assert outside:where;
            }
            for(int y=f.y;y<f.y+f.h;y++)for(int x=f.x;x<f.x+f.w;x++){
                int p=b.slot(x,y);
                assert b.building(p)==f&&!b.wide[p]&&b.blocks[p]!=0:where;
                if(b.furniture[p]!=0){assert !b.foot[p];continue;}
                assert b.foot[p]&&distance[p]>=0:"unreachable room "+where+" cell "+x+","+y;
            }
        }
    }
    static void edges(Battle b){
        int seen=0;
        for(FloorPlan f:b.plans)for(int y=f.y;y<f.y+f.h;y++)for(int x=f.x;x<f.x+f.w;x++){
            int p=b.slot(x,y);
            for(int d:new int[]{1,-1,b.w,-b.w}){
                int q=p+d,e=b.edge(p,q);
                if(e==0||!b.foot[p]||!b.foot[q])continue;
                float a=x+.5f,c=y+.5f,h=q%b.w+.5f,k=q/b.w+.5f;
                assert b.edge(q,p)==e;
                assert b.clear(a,c,h,k,false)==(e==DOOR):"passage "+e;
                assert b.sight(a,c,h,k)==(e!=WALL)&&b.sight(h,k,a,c)==(e!=WALL):"sight "+e;
                seen|=1<<e;
            }
        }
        assert seen==((1<<WALL)|(1<<WINDOW)|(1<<DOOR));
    }
    static void capture(){
        Battle b=BattleTest.make(4,17,100);
        Base site=b.bases.get(0);
        FloorPlan f=b.building(b.slot(site.x,site.y));
        b.deploy(0,0,15);b.deploy(1,0,1);
        for(Unit u:b.units)if(u!=null){
            int q=u.team==1?f.windows[0]:b.approach(site);
            MotionTest.place(u,q%b.w+.5f,q/b.w+.5f,0);
        }
        for(int i=0;i<12;i++)b.objectives();
        assert site.owner==1;
        b.hit(b.units[15],500);
        for(int i=0;i<12;i++)b.objectives();
        assert site.owner==0;
    }
    /** Shared by the simulation check and the LWJGL close-ups. */
    static final class Raid {
        final TacticalPanel panel=Scenarios.panel(0,0);
        final Battle b=panel.b;
        final FloorPlan f;
        final Unit defender;
        final int n=8;
        Raid(){
            f=b.plans.stream().filter(a->b.blocks[a.center]==-1&&a.doors.length==4&&a.h<=10&&a.windows.length>=n
                &&a.y>7&&a.y+a.h<b.h-7).findFirst().orElseThrow();
            int entry=Arrays.stream(f.doors).filter(q->q%b.w==f.x).findFirst().orElseThrow();
            b.deploy(0,0,n);b.deploy(0,2,1);b.deploy(1,0,1);
            for(int i=0;i<n;i++){
                Unit u=b.units[i];
                MotionTest.place(u,f.x-.55f-.45f*(i/2),entry/b.w+.28f+.44f*(i%2),0);
                u.selected=true;
            }
            b.units[n].selected=true;
            defender=b.units[n+1];
            int post=Arrays.stream(f.windows).filter(q->q%b.w==f.x+f.w-1).findFirst().orElseThrow();
            MotionTest.place(defender,post%b.w+.5f,post/b.w+.5f,3.14f);
            defender.assign(post,HOLD,-1,false);
            panel.planning=false;panel.paused=true;
            panel.order(f.x+1,f.y+1,-1,false,false);
            for(int i=0;i<=n;i++)b.units[i].selected=false;
            panel.zoom=480f/f.h;panel.cx=f.x+f.w*.5f-1;panel.cy=f.y+f.h*.5f;
            panel.camera();panel.markerTime=panel.noticeTime=0;
        }
        int inside(){
            int count=0;
            for(int i=0;i<n;i++)if(b.building(b.cell(b.units[i].x,b.units[i].y))==f)count++;
            return count;
        }
        void tick(){
            defender.delay=1000;
            MotionTest.run(b,1);
            for(int i=0;i<=n;i++){
                Unit u=b.units[i];int p=b.cell(u.px,u.py),q=b.cell(u.x,u.y);
                assert b.open(q,i==n):"obstacle at "+u.x+","+u.y;
                if(p==q)continue;
                if(Math.abs(q-p)==1||Math.abs(q-p)==b.w){
                    assert b.edge(p,q)!=WALL&&b.edge(p,q)!=WINDOW:"wall crossing";
                }
            }
        }
    }
    static void raid(){
        Raid r=new Raid();Battle b=r.b;
        Set<Integer> checked=new HashSet<>();
        boolean stacked=false;
        for(int t=0;t<600;t++){
            r.tick();
            for(int i=0;i<r.n;i++){
                Unit u=b.units[i];
                Breach entry=u.breach;
                if(entry==null||entry.ready<0)continue;
                if(entry.stage==Breach.Stage.CLEAR)checked.add(u.goal);
                if(entry.stage==Breach.Stage.STACK){
                    Unit mate=b.units[i^1];
                    if(mate.breach!=null&&mate.breach.stage==entry.stage&&mate.breach.ready>=0&&mate.goal!=u.goal)stacked=true;
                }
            }
        }
        assert stacked:"entry pair never assembled";
        for(FloorPlan.Room room:r.f.rooms)assert checked.contains(room.upper())&&checked.contains(room.lower()):"missed corner "+room;
        assert r.defender.hp<=0:"uncleared room";
        Set<Integer> posts=new HashSet<>();
        for(int i=0;i<r.n;i++){
            Unit u=b.units[i];int q=b.cell(u.x,u.y);
            assert b.building(q)==r.f&&u.order==HOLD:"unit "+i+" stalled at "+u.x+","+u.y+" aiming for "+u.goal%b.w+","+u.goal/b.w;
            if(Arrays.stream(r.f.windows).anyMatch(p->p==q))posts.add(q);
        }
        assert posts.size()==r.n:"only "+posts.size()+" windows held";
        int hp=b.units[0].hp,armor=b.units[r.n].hp;
        b.collapse(r.f);
        assert b.units[0].hp<hp&&b.units[r.n].hp==armor&&b.building(r.f.center)==null;
    }
    public static void main(String[] args){
        Battle b=Scenarios.battle(0,0);new Theater(b);
        layout(b);edges(b);capture();raid();
        System.out.println("Doors, room access, sight, entry, clearing, window posts, collapse and contested capture passed.");
    }
}
