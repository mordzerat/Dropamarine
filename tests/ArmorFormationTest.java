package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;

/** The player, AI and shift-queued attacks must all release vehicles onto separate cells. */
public class ArmorFormationTest {
    static List<Unit> select(Battle b,int tanks,int mechs){
        assert b.deploy(0,2,tanks)==tanks;
        assert b.deploy(0,4,mechs)==mechs;
        var vehicles=new ArrayList<Unit>();
        for(Unit u:b.units)if(u!=null&&u.team==0&&u.type>=2){
            u.selected=true;
            vehicles.add(u);
        }
        return vehicles;
    }
    static void spread(Battle b,List<Unit> vehicles,int width,boolean queued){
        var taken=new ArrayList<Integer>();
        for(Unit u:vehicles){
            int q=queued?u.queue.getLast()[0]:u.goal;
            assert b.wide[q]&&b.inside[q]==null:q;
            for(int p:taken)assert dist(p%b.w,p/b.w,q%b.w,q/b.w)>=sq(width):
                "Overlapping goals "+p%b.w+","+p/b.w+" / "+q%b.w+","+q/b.w;
            taken.add(q);
        }
    }
    static void move(){
        Battle b=MotionTest.field();
        var armor=select(b,12,0);
        for(int i=0;i<armor.size();i++)MotionTest.place(armor.get(i),20.5f+(i/4)*4,33.5f+(i%4)*4,0);
        var route=ArmorFormation.manual(b,b.slot(56,42),null,-1,false);
        for(Unit u:armor)route.assign(u,MOVE,-1,false);
        spread(b,armor,3,false);
        MotionTest.run(b,40*HZ);
        float gap=100;
        for(Unit u:armor){
            assert u.order==HOLD&&dist(u.x,u.y,56,42)<sq(13);
            for(Unit v:armor)if(u!=v)gap=Math.min(gap,(float)Math.sqrt(dist(u.x,u.y,v.x,v.y)));
        }
        System.out.printf("Twelve tanks parked with %.2f cells of minimum center spacing.%n",gap);
        assert gap>2;
        for(Unit u:armor)u.selected=false;
        Unit one=armor.get(3);one.selected=true;
        ArmorFormation.manual(b,b.slot(33,47),null,-1,false).assign(one,MOVE,-1,false);
        assert one.goal==b.slot(33,47);
    }
    static void focus(){
        Battle b=MotionTest.field();
        var armor=select(b,4,0);
        int enemy=armor.size();
        assert b.deploy(1,0,1)==1;
        Unit v=b.units[enemy];
        MotionTest.place(v,65.5f,38.5f,3.14f);
        var strike=ArmorFormation.manual(b,b.cell(v.x,v.y),null,enemy,false);
        for(Unit u:armor){
            strike.assign(u,FOCUS,enemy,false);
            assert u.manual==enemy&&u.focusId==v.id;
            assert ArmorFormation.track(b,u,v)==u.goal;
            assert dist(u.goal%b.w,u.goal/b.w,65,38)<=sq(u.arm.range);
        }
        spread(b,armor,3,false);
    }
    static void assault(){
        Battle b=Scenarios.battle(0,0);
        var panel=new TacticalPanel(b,null);
        assert b.deploy(0,0,40)==40;
        var armor=select(b,6,3);
        for(Unit u:b.units)if(u!=null)u.selected=true;
        Base a=b.bases.get(1);
        panel.order(a.x,a.y,-1,false,true);
        spread(b,armor,4,false);
        for(Unit u:armor)assert u.order==FOCUS&&u.manual==CAP+1;
        panel.order(a.x,a.y,-1,true,false);
        spread(b,armor,4,true);
        int close=0;
        for(Unit u:armor){
            int[] tail=u.queue.getLast();
            assert tail[1]==ATTACK_MOVE&&tail[2]==-1&&u.manual==CAP+1;
            if(dist(tail[0]%b.w,tail[0]/b.w,a.x,a.y)<=sq(a.w+5))close++;
        }
        assert close>=2;
        panel.order(a.x,a.y,-1,false,false);
        assert b.units[0].garrison==b.inside[b.slot(a.x,a.y)];
        for(Unit u:armor)assert u.garrison==null;
        spread(b,armor,4,false);
        panel.advanceOrder();
        spread(b,armor,3,false);
    }
    public static void main(String[] args){
        move();focus();assault();
        System.out.println("Armor frontage, firing positions, mixed orders, queued assaults and squad spacing passed.");
    }
}
