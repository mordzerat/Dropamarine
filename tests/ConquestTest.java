package dropamarine;

import static dropamarine.Battle.*;

public class ConquestTest {
    static void flags(){
        Battle b=BattleTest.make(3,17,100);
        Base a=b.bases.get(0);
        b.deploy(0,0,10);
        for(Unit u:b.units)if(u!=null)MotionTest.place(u,a.x-a.w-1,a.y,0);
        int initial=b.share;
        for(int i=0;i<3;i++)b.objectives();
        assert a.owner==-1&&a.capture==0&&b.share>initial;
        assert Overlay.color(a)==Canvas.MUTED;
        for(int i=0;i<3;i++)b.objectives();
        assert a.owner==0&&a.capture==-1;
        b.deploy(1,0,10);
        for(Unit u:b.units)if(u!=null&&u.team==1)MotionTest.place(u,a.x-a.w-1,a.y,0);
        b.objectives();
        assert a.contested&&a.capture==-1;
        for(Unit u:b.units)if(u!=null&&u.team==0)MotionTest.place(u,2,2,0);
        for(int i=0;i<6;i++)b.objectives();
        assert a.owner==1&&a.capture==1&&!a.contested;
        assert b.bleeding==-1&&b.morale[0]==100;
        b.tick=60*HZ;b.objectives();
        assert b.bleeding==0&&b.morale[0]<100;
        for(int i=1;i<=3;i++){Base site=b.bases.get(i);site.owner=0;site.capture=-1;}
        b.objectives();assert b.bleeding==-1;
        b.bases.get(4).owner=0;b.bases.get(4).capture=-1;
        float before=b.morale[1];
        b.objectives();assert b.bleeding==1&&b.morale[1]<before;
    }
    static void garrison(){
        Battle b=BattleTest.make(3,17,100);
        FloorPlan f=b.plans.get(0);
        int q=f.windows[0];
        int out=q%b.w==f.x?-1:q%b.w==f.x+f.w-1?1:q/b.w==f.y?-b.w:b.w;
        b.deploy(1,0,1);
        Unit u=b.units[0];
        MotionTest.place(u,q%b.w+.5f,q/b.w+.5f,0);
        Weapon.Round r=new Weapon.Round();
        r.x=(q+4*out)%b.w+.5f;r.y=(q+4*out)/b.w+.5f;
        int hp=u.hp;
        for(int id:new int[]{0,4,6}){
            r.w=Weapon.ALL[id];u.hp=hp;u.chip=0;
            b.wound(u,r,40,1);
            assert hp-u.hp==(id==0?23:39):r.w.name;
        }
        b.index();
        r.ex=(q-out)%b.w+.5f;r.ey=(q-out)/b.w+.5f;
        r.w=Weapon.ALL[4];hp=u.hp;b.strike(r);
        assert u.hp<hp:"flame failed to spread indoors";
    }
    static void armorOnly(){
        var world=new World("Siege",3,17,0,10,java.util.List.of(new Site("population","HQ",0,false)));
        Battle b=new Battle(world,6,35,1,new int[]{2,0,0,0,0});
        TacticalPanel panel=new TacticalPanel(b,null);
        panel.manifest[0]=0;
        for(int k=2;k<MAX;k++)panel.change(k,1);
        panel.deploy();
        assert b.active[0]==3&&b.landed==6&&b.committed==35;
        Base hq=b.bases.get(0);
        int approach=b.approach(hq);
        assert b.wide[approach];
        for(int i=0;i<3;i++){
            Unit u=b.units[i];
            assert u.team==0&&u.type==i+2;
            MotionTest.place(u,approach%b.w+.5f,hq.y+(i-1)*3+.5f,0);
        }
        // One hidden defender blocks all three vehicles. A second, distant defender
        // ensures that victory must come from capture, not eliminating the garrison.
        MotionTest.place(b.units[3],hq.x+.5f,hq.y+.5f,0);
        MotionTest.place(b.units[4],5.5f,b.h/2+.5f,0);
        for(int i=0;i<20;i++)b.objectives();
        assert hq.contested&&hq.capture==1;
        panel.order(hq.x,hq.y,-1,false,true); // A-click the building
        panel.order(hq.x,hq.y,-1,true,false); // queue the advance
        for(int i=0;i<25*HZ&&b.state==RUNNING;i++)b.step();
        assert hq.hp==0&&b.building(b.slot(hq.x,hq.y))==null;
        assert hq.owner==0&&b.active[1]>0&&b.state==WON;
        assert b.landed==6&&b.capacity(0,0)==0;
    }
    public static void main(String[] args){
        flags();garrison();armorOnly();
        System.out.println("Neutralization, recapture, majority pressure, anti-garrison weapons and armor-only conquest passed.");
    }
}
