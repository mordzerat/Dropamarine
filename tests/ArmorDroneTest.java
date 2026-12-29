package dropamarine;

import static dropamarine.Battle.*;
import static dropamarine.MotionTest.place;
import static dropamarine.PropTest.unit;

public class ArmorDroneTest {
    static Unit operator(Battle b,int type){
        int n=type==0?8:5;
        assert b.deploy(0,type,n-1)==n-1;
        assert b.deploy(0,type,1)==1;
        Unit u=b.units[b.active[0]-1];
        place(u,40.5f,30.5f,0);
        u.begin(b.cell(u.x,u.y),HOLD,-1);
        u.delay=u.delay2=99999; // Isolate pulse damage from both weapon mounts.
        assert u.drone!=null&&u.drone.charges==3;
        return u;
    }
    static void run(Battle b,int ticks,Unit... operators){
        for(int i=0;i<ticks;i++){
            b.tick++;b.index();
            for(Unit u:operators)if(u.hp>0)b.act(u);
        }
    }
    static void issue(){
        Battle b=new Battle(MotionTest.field().world,90,90,90,new int[]{16,5,0,0,0},1,8,.5f);
        operator(b,0);operator(b,1);
        assert b.active[0]==13&&b.used[0]==18&&b.landed==13&&b.committed==5&&b.eaten==2;
        assert b.deploy(1,0,16)==16&&b.deploy(1,1,5)==5;
        int[][] count=new int[2][2];
        for(Unit u:b.units)if(u!=null&&u.drone!=null){
            assert !u.militia;
            count[u.team][u.type]++;
        }
        for(int[] team:count)assert team[0]==1&&team[1]==1;
    }
    static void sustained(int type,int armor){
        Battle b=MotionTest.field();
        Unit u=operator(b,type),v=unit(b,1,armor,49.5f,30.5f);
        assert v.drone==null;
        int damage=(type==0?38:46)-ARM[armor];
        run(b,ArmorDrone.AIM_TICKS,u);
        assert v.hp==HP[armor];
        run(b,HZ,u);
        assert v.hp==HP[armor]-damage&&u.drone.charges==2;
        assert Overlay.loadout(u).contains("AT drone  2 / 3");
        assert Overlay.unitHint(b,type,1,b.active[0]).contains("Drone charges  2 / 3");
        run(b,5*HZ,u);
        assert u.drone.charges==2;
        run(b,30*HZ,u);
        assert b.shots==3&&u.drone.charges==0&&v.hp==HP[armor]-3*damage;
        assert v.hp>.85f*HP[armor]:"a single operator is too strong";
        System.out.printf("%s drone vs %s, 3 shots depleted, %d / %d HP left%n",NAME[type],NAME[armor],v.hp,HP[armor]);
    }
    static void sharedTarget(){
        Battle b=MotionTest.field();
        Unit[] pilots=new Unit[5];
        for(int i=0;i<pilots.length;i++){
            pilots[i]=operator(b,1);
            place(pilots[i],40.5f,28.5f+i,0);
        }
        Unit v=unit(b,1,2,48.5f,30.5f);
        run(b,2*HZ,pilots);
        assert v.hp==HP[2]-34&&b.shots==1:"stacked fire";
        v.hp=1;
        run(b,4*HZ,pilots);
        assert b.shots==2&&b.kills[0]==1&&b.loss[1][2]==1&&b.active[1]==0&&b.used[1]==0;
    }
    static void interruptions(){
        Battle b=MotionTest.field();
        Unit u=operator(b,0),tank=unit(b,1,2,51.5f,30.5f);
        Unit inf=unit(b,1,0,42.5f,30.5f);
        unit(b,0,2,44.5f,30.5f);
        run(b,2*HZ,u);
        assert b.shots==0&&inf.hp==HP[0];
        place(tank,48.5f,30.5f,0);
        run(b,16,u);
        assert tank.droneReady>b.tick;
        b.blocks[b.slot(43,30)]=-1;
        run(b,2*HZ,u);
        assert b.shots==0&&tank.droneReady<=b.tick;
        b.blocks[b.slot(43,30)]=0;
        run(b,16,u);
        assert tank.droneReady>b.tick;
        u.focusId=inf.id;u.begin(b.cell(inf.x,inf.y),FOCUS,inf.id-1);
        run(b,HZ,u);
        assert b.shots==0&&tank.droneReady<=b.tick;
        u.focusId=tank.id;u.begin(b.cell(tank.x,tank.y),FOCUS,tank.id-1);
        run(b,16,u);
        assert tank.droneReady>b.tick;
        b.hit(tank,5000);
        Unit replacement=unit(b,1,3,48.5f,30.5f);
        run(b,20,u);
        assert b.shots==0&&replacement.hp==HP[3]&&u.drone.charges==3;
        run(b,30,u);
        assert replacement.droneReady>b.tick;
        b.withdrawal.begin(b);
        run(b,2*HZ,u);
        assert b.shots==0&&u.drone.charges==3;
    }
    static void decoys(){
        Battle b=MotionTest.field();
        Unit u=operator(b,0),tank=unit(b,1,2,48.5f,30.5f);
        Unit escort=unit(b,1,1,45.4f,30.5f);
        assert ArmorDrone.escort(b,tank)==null;
        place(escort,45.5f,30.5f,0);
        b.blocks[b.slot(46,30)]=-1;
        assert ArmorDrone.escort(b,tank)==null;
        b.blocks[b.slot(46,30)]=0;
        escort.order=MOVE;
        assert ArmorDrone.escort(b,tank)==null;
        escort.order=HOLD;
        assert ArmorDrone.escort(b,tank)==escort;
        run(b,2*HZ,u);
        assert b.shots==1&&tank.hp==HP[2]&&u.drone.charges==2&&b.kills[0]==0;
        assert escort.decoyReady==tank.decoyReady&&tank.decoyReady>b.tick;
        assert Overlay.decoyHint(b,tank).contains("recharging");
        Unit other=unit(b,1,3,47.5f,32.5f);
        assert ArmorDrone.escort(b,other)==null:"same dispenser protected two hulls";
        place(other,60,30,0);
        unit(b,1,1,48.5f,32);
        run(b,7*HZ,u);
        assert b.shots==2&&tank.hp==HP[2]-26:"escorts stacked on one hull";
        run(b,7*HZ,u);
        assert b.shots==3&&tank.hp==HP[2]-26&&u.drone.charges==0:"decoy never rearmed";
    }
    static void ceasefire(){
        Battle b=MotionTest.field();
        Unit guard=unit(b,0,1,40.5f,30.5f),mech=unit(b,0,4,43,30.5f);
        assert ArmorDrone.escort(b,mech)==guard;
        guard.selected=true;b.command.advance();
        guard.begin(b.cell(guard.x,guard.y),HOLD,-1);
        b.command.squads.get(0).suppression=.6f;
        assert ArmorDrone.escort(b,mech)==null;
        b.command.squads.get(0).suppression=0;
        assert ArmorDrone.escort(b,mech)==guard;
        b.withdrawal.begin(b);
        assert ArmorDrone.escort(b,mech)==null;
    }
    static void animation(){
        Battle b=MotionTest.field();
        Unit u=operator(b,1),v=unit(b,1,4,48.5f,30.5f);
        TacticalPanel p=new TacticalPanel(Scenarios.battle(0,0),null);
        p.zoom=45;p.cx=44;p.cy=30;
        FireEffectsTest g=new FireEffectsTest();
        run(b,16,u);
        p.now=b.tick-.5f;
        u.drone.draw(g,p,u,.5f);
        long rising=g.signature;
        assert g.count>0;
        run(b,v.droneReady-b.tick,u);
        p.now=b.tick-.5f;
        g.reset();u.drone.draw(g,p,u,.5f);
        long pulse=g.signature;
        assert g.count>0&&pulse!=rising&&u.drone.charges==2;
        g.reset();u.drone.draw(g,p,u,.5f);
        assert pulse==g.signature&&u.drone.charges==2;
        run(b,HZ,u);p.now=b.tick-.5f;
        g.reset();u.drone.draw(g,p,u,.5f);
        assert g.count==0;
    }
    public static void main(String[] args){
        issue();
        for(int t=0;t<2;t++)for(int a=2;a<MAX;a++)sustained(t,a);
        sharedTarget();interruptions();decoys();ceasefire();animation();
        System.out.println("Escort range, sight, suppression, decoy recharge and withdrawal passed.");
    }
}
