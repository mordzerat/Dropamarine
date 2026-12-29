package dropamarine;

import java.util.Arrays;
import java.util.List;
import org.lwjgl.input.Keyboard;
import static dropamarine.Battle.*;
import static dropamarine.FleetSupport.Task.SMOKE;
import static dropamarine.MotionTest.place;
import static dropamarine.PanelTest.*;

/** Exercise confirmation through the real panel, then let movement and fire resolve. */
public class ExtractionPlanTest {
    static Battle crossing(int type,boolean safer){
        Battle b=new Battle(new World("Battery",5,9,0,10,List.of(new Site("grounddefenses","Battery",2,false))),
            100,100,10,new int[MAX],1);
        var panel=new TacticalPanel(b,null);panel.pos=frame();panel.planning=false;
        for(var f:List.copyOf(b.plans))b.collapse(f);
        Arrays.fill(b.blocks,0);Arrays.fill(b.soft,(byte)0);b.features.clear();b.scenery=null;b.clearances();
        int y=(int)b.padY(1);
        b.bases.set(0,new Base(b.world.sites().get(0),60,y,3,3,4,4));
        b.raid=new Raid(1,false);b.raid.add(0,"Supplies");
        b.deploy(0,type,1);
        Unit u=b.units[0];
        place(u,110.5f,y+.5f,(float)Math.PI);
        int home=b.slot(PAD,y);
        var shared=b.path(home,type>=2);
        int[] original=shared.d.clone();
        int window=b.withdrawal.window(b),goal=u.goal;
        key(panel,Keyboard.KEY_X);
        var plan=b.withdrawal.plan;
        assert plan!=null&&panel.ask&&panel.pickupWindow==window;
        assert plan.fast.exposed==MEN[type]&&plan.safer.risk<plan.fast.risk;
        assert plan.fast.orders.get(u)==shared&&plan.safer.orders.get(u)!=shared;
        assert Arrays.equals(original,shared.d);
        key(panel,Keyboard.KEY_D);key(panel,Keyboard.KEY_S);
        assert plan.selected==plan.safer&&!plan.smoke;
        key(panel,Keyboard.KEY_F);
        assert plan.selected==plan.fast&&!panel.fast;
        if(safer)click(panel,706,616);
        assert b.tick==0&&u.goal==goal&&!b.raid.locked&&b.used[0]==DP[type];
        key(panel,Keyboard.KEY_RETURN);
        assert b.raid.locked&&b.withdrawal.remaining==panel.pickupWindow;
        var field=u.field;
        key(panel,Keyboard.KEY_D);key(panel,Keyboard.KEY_S);click(panel,511,615);
        assert u.field==field&&plan.selected==(safer?plan.safer:plan.fast);
        float deviation=0;
        int ticks=b.withdrawal.remaining;
        while(b.state==RUNNING&&ticks-->0){
            if(b.tick==60)b.clearances(); // A prop destroyed elsewhere resets path caches.
            b.step();
            deviation=Math.max(deviation,Math.abs(u.y-y));
        }
        assert b.state!=RUNNING&&b.withdrawal.stranded==0&&u.rounds==0;
        if(safer)assert deviation>14&&b.withdrawal.recovered==MEN[type]:deviation+" / "+u.hp;
        else assert deviation<2&&u.hp<HP[type]:deviation+" / "+u.hp;
        assert b.withdrawal.recovered+personnel(b.loss[0])==b.landed;
        assert Arrays.equals(original,shared.d);
        return b;
    }
    static void support(){
        CampaignTest.init();
        var fixture=new FleetSupportTest();fixture.fleet();
        Battle b=fixture.deployed();
        Unit u=b.units[0];place(u,39.5f,b.padY(1)+.5f,(float)Math.PI);
        var panel=new TacticalPanel(b,null);panel.pos=frame();panel.planning=false;
        int stock=fixture.supplies,goal=u.goal;
        key(panel,Keyboard.KEY_X);key(panel,Keyboard.KEY_S);
        assert b.withdrawal.plan.smoke&&b.support.missions.isEmpty();
        key(panel,Keyboard.KEY_ESCAPE);
        assert !panel.ask&&b.withdrawal.plan==null&&fixture.supplies==stock&&u.goal==goal;
        key(panel,Keyboard.KEY_X);click(panel,507,686);
        assert b.withdrawal.plan.smoke;
        click(panel,330,650);
        var mission=b.support.missions.get(0);
        assert mission!=null&&mission.task==SMOKE&&mission.ship.hull.member()==fixture.ff.member;
        assert b.support.availableSupplies()==stock-2&&fixture.supplies==stock&&b.support.fuelUsed==0;
        for(int i=0;i<SMOKE.delay;i++)b.step();
        assert mission.launched&&b.support.screened(b,u,b.w-1,1);
        key(panel,Keyboard.KEY_S);key(panel,Keyboard.KEY_R);key(panel,Keyboard.KEY_B);
        assert !panel.support.open&&!panel.planning&&fixture.supplies==stock-2&&fixture.supplyDebits==1;
        RaidBattleTest.complete(b);
        assert b.withdrawal.recovered==1&&b.landed==1;
    }
    public static void main(String[] args){
        for(int type:new int[]{0,2}){
            crossing(type,false);
            crossing(type,true);
        }
        support();
        System.out.println("Extraction previews, fire lane detours, support commitment and locked orders passed.");
    }
}
