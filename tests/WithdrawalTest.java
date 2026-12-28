package dropamarine;

import java.util.List;
import org.lwjgl.input.Keyboard;
import static dropamarine.Battle.*;
import static dropamarine.PanelTest.*;

/** Exercise the confirmation and locked return trip through the panel and simulation. */
public class WithdrawalTest {
    static void sortie(boolean raid){
        Battle b=new Battle(new World("Exit",4,61,0,7,List.of(
            new Site("population","HQ",0,false),new Site("spaceport","Port",0,false))),
            200,100,20,new int[]{1,0,0,0,0},1);
        if(raid){
            b.raid=new Raid(2,false);
            b.raid.add(1,"Supplies");
            b.bases.get(1).owner=0;
            b.bases.get(1).capture=-1;
            b.raid.check(1,b.bases.get(1));
        }
        TacticalPanel p=new TacticalPanel(b,null);
        p.pos=frame();
        p.manifest[0]=2;p.manifest[2]=1;p.manifest[4]=1;
        key(p,Keyboard.KEY_RETURN);
        assert b.started&&b.active[1]==1&&b.landed==7;
        Unit inside=b.units[0],outside=b.units[1],tank=b.units[2],mech=b.units[3],guard=b.units[4];
        Base port=b.bases.get(1);
        FloorPlan room=b.building(b.slot(port.x,port.y));
        int window=room.windows[0],approach=b.approach(port);
        MotionTest.place(inside,window%b.w+.5f,window/b.w+.5f,0);
        MotionTest.place(outside,approach%b.w+.5f,approach/b.w+.5f,0);
        int lane=10;
        while(lane<b.h-10&&(!b.wide[b.slot(27,lane)]||!b.wide[b.slot(27,lane+6)]
            ||!b.foot[b.slot(31,lane)]||!b.sight(27.5f,lane+.5f,31.5f,lane+.5f)))lane++;
        assert lane<b.h-10;
        MotionTest.place(tank,27.5f,lane+.5f,0);
        MotionTest.place(mech,27.5f,lane+6.5f,0);
        b.command.manual(guard);
        MotionTest.place(guard,31.5f,lane+.5f,(float)Math.PI);
        guard.assign(b.cell(guard.x,guard.y),HOLD,-1,false);guard.delay=0;
        p.order(port.x,port.y,-1,false,false);
        p.order(b.w-5,b.h/2f,-1,true,true);
        p.press(Keyboard.KEY_3,true,false);
        assert inside.garrison==room&&outside.breach!=null&&!inside.queue.isEmpty();
        for(Unit u:List.of(tank,mech)){
            b.lock(u,guard.x,guard.y,4,null);
            u.burst=u.burst2=2;u.beat=u.beat2=1;u.delay=u.delay2=0;
        }
        int trigger=raid?Keyboard.KEY_X:Keyboard.KEY_ESCAPE;
        key(p,trigger);key(p,Keyboard.KEY_ESCAPE);
        assert !p.extracting()&&inside.garrison==room&&mech.burst==2&&p.selected()==4;
        key(p,trigger);key(p,Keyboard.KEY_RETURN);
        Withdrawal w=b.withdrawal;
        assert w.active&&!p.ask&&!p.planning&&b.state==RUNNING&&w.recovered==0;
        int deadline=w.remaining;
        for(int key:new int[]{Keyboard.KEY_3,Keyboard.KEY_G,Keyboard.KEY_H,Keyboard.KEY_A,
            Keyboard.KEY_R,Keyboard.KEY_ESCAPE,Keyboard.KEY_X,Keyboard.KEY_RETURN})key(p,key);
        p.press(Keyboard.KEY_A,true,false);
        click(p,275,601);click(p,600,640);click(p,600,320);
        p.mx=800;p.my=310;p.click(true,false,false);
        assert !p.ask&&!p.planning&&!p.attack&&!p.done&&p.selected()==0;
        assert b.deploy(0,0,1)==0&&w.remaining==deadline;
        boolean exitedBuilding=false;
        for(int i=0;i<deadline&&b.state==RUNNING;i++){
            for(Unit u:b.units)if(u!=null&&u.team==0&&u.hp>0){
                assert u.order==MOVE&&u.goal%b.w==PAD&&u.group==0&&!u.selected;
                assert u.manual==-1&&u.target==-1&&u.garrison==null&&u.breach==null;
                assert u.burst==0&&u.burst2==0&&(u.queue==null||u.queue.isEmpty());
            }
            b.step();
            if(b.building(b.cell(inside.x,inside.y))==null&&inside.x>ZONE)exitedBuilding=true;
            assert w.left(b)+w.recovered+personnel(b.loss[0])==b.landed;
        }
        assert exitedBuilding:"Infantry did not leave the building";
        assert guard.rounds>0&&guard.hp==HP[0]:"Shots "+guard.rounds+", hp "+guard.hp+", type "+guard.type;
        for(Unit u:List.of(inside,outside,tank,mech)){
            assert Withdrawal.atPad(b,u)&&u.rounds==0:NAME[u.type]+" did not reach the ship without firing";
        }
        assert b.state==(raid?WON:RETREAT)&&b.active[0]==0&&b.used[0]==0;
        assert w.recovered==7&&w.stranded==0&&w.remaining==0;
    }
    static void boarding(int ships){
        var b=new Battle(new World("Pickup",4,61,0,7,List.of(new Site("population","HQ",0,false))),
            600,600,60,new int[MAX],ships);
        b.deploy(0,0,4);
        var edge=b.units[0];
        MotionTest.place(edge,ZONE-1,7,0);
        for(int j=0;j<PADS;j++)MotionTest.place(b.units[j+1],PAD,b.padY(j),0);
        int preview=b.withdrawal.window(b);
        if(ships==1)assert preview>30*HZ:"Include the journey along the west edge";
        b.withdrawal.begin(b);b.step();
        assert b.withdrawal.remaining==preview-1;
        assert b.withdrawal.recovered==ships&&b.withdrawal.left(b)==4-ships;
        assert b.units[0]==edge:"The edge of the map is not a ship";
        for(int j=0;j<PADS;j++){
            boolean occupied=ships==3||(ships==1?j==1:j!=1);
            assert (b.units[j+1]==null)==occupied:"Empty pad boarded a unit";
        }
        RaidBattleTest.complete(b);
        assert b.withdrawal.recovered==4&&Withdrawal.atPad(b,edge);
    }
    static void packedPad(){
        var b=new Battle(new World("Convoy",4,61,0,7,List.of(new Site("population","HQ",0,false))),
            1200,600,120,new int[MAX],1);
        int tanks=b.deploy(0,2,15);
        int troops=b.deploy(0,0,b.capacity(0,0));
        assert tanks==15&&troops>=250;
        // Approach the occupied center pad in a dense column along the taxiway.
        for(int i=0;i<tanks;i++)MotionTest.place(b.units[i],4+3*(i%5),4+4*(i/5),0);
        for(int i=0;i<troops;i++)MotionTest.place(b.units[tanks+i],3.5f+i%18,16.5f+i/18,0);
        b.withdrawal.begin(b);
        RaidBattleTest.complete(b);
        assert b.withdrawal.recovered==b.landed&&b.withdrawal.stranded==0:b.withdrawal.stranded;
    }
    static void locate(){
        Battle b=RaidBattleTest.field(false,0);
        var p=new TacticalPanel(b,null);
        p.pos=frame();p.manifest[0]=2;p.deploy();
        MotionTest.place(b.units[0],ZONE+1,b.padY(1),0);
        Unit rear=b.units[1];
        MotionTest.place(rear,PAD,b.padY(0),0);
        p.extract();
        key(p,Keyboard.KEY_L);
        assert p.gx==rear.x&&p.gy==rear.y:"Locate troops on an empty pad";
    }
    static void losses(){
        Battle b=MotionTest.field();
        b.deploy(0,0,2);b.deploy(0,2,1);b.deploy(1,0,1);
        // A vehicle stranded on the taxiway still costs its crew and equipment.
        MotionTest.place(b.units[2],PAD,(b.padY(0)+b.padY(1))/2,0);
        b.withdrawal.begin(b);
        b.hit(b.units[1],5000);
        b.withdrawal.remaining=1;
        b.step();
        assert b.state==RETREAT&&b.withdrawal.recovered==1&&b.withdrawal.stranded==3;
        assert b.kills[1]==1&&personnel(b.loss[0])==4&&Invasion.cost(b.loss[0],GUNS)==GUNS[2];
        assert b.active[0]==0&&b.used[0]==0&&b.withdrawal.left(b)==0;
    }
    static void defenses(){
        Battle b=new Battle(new World("Battery",4,61,0,7,List.of(
            new Site("grounddefenses","Ground defense",3,false))),30,30,30,new int[MAX]);
        for(FloorPlan plan:List.copyOf(b.plans))b.collapse(plan);
        java.util.Arrays.fill(b.blocks,0);b.features.clear();b.clearances();
        Base base=b.bases.get(0);
        b.deploy(0,0,1);
        Unit u=b.units[0];
        MotionTest.place(u,base.x-5.5f,base.y+.5f,0);
        b.withdrawal.begin(b);
        b.step();
        assert base.capture==1&&base.flash>0&&u.hp<HP[0]:"Defenders must still fire at retreating troops";
    }
    static void dismissed(){
        Battle b=MotionTest.field();
        TacticalPanel p=new TacticalPanel(b,null);
        p.pos=frame();p.manifest[0]=2;p.deploy();
        MotionTest.place(b.units[0],46.5f,47.5f,0);
        key(p,Keyboard.KEY_ESCAPE);key(p,Keyboard.KEY_RETURN);
        int before=b.tick;
        p.new Window().reportDismissed(0);
        assert p.done&&b.tick>before&&b.state==RETREAT&&b.withdrawal.recovered==2;
    }
    public static void main(String[] args){
        sortie(false);sortie(true);losses();defenses();dismissed();
        for(int ships=1;ships<=PADS;ships++)boarding(ships);
        packedPad();locate();
        System.out.println("Invasion and raid withdrawal, locked orders, ceasefire, boarding and losses passed.");
    }
}
