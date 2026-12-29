package dropamarine;

import com.fs.starfarer.api.*;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShipTypeHints;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.*;
import java.lang.reflect.Proxy;
import java.util.*;
import org.lwjgl.input.Keyboard;
import static dropamarine.Battle.*;
import static dropamarine.FleetSupport.Task.*;
import static dropamarine.PanelTest.*;
import static dropamarine.MotionTest.place;

/** Real fleet interfaces with a repeatable raid map and a mixed player fleet. */
public class FleetSupportTest extends CampaignTest {
    final DropshipTest.Ship cv=new DropshipTest.Ship("Aquila","Heron"),
        ca=new DropshipTest.Ship("Zenith","Eagle"),dd=new DropshipTest.Ship("Vigil","Hammerhead"),
        ff=new DropshipTest.Ship("Wisp","Wolf"),tr=new DropshipTest.Ship("Resolute","Valkyrie",ShipTypeHints.TRANSPORT);
    void fleet(){
        setup();ships.clear();temp.canBombard=true;supplies=100;
        cv.carrier=true;cv.size=HullSize.CRUISER;cv.wings=List.of("broadsword");
        ca.size=HullSize.CRUISER;ff.size=HullSize.FRIGATE;tr.civilian=true;
        ships.addAll(List.of(dd.member,ff.member,tr.member,ca.member,cv.member,dd.member));
        var settings=Global.getSettings();
        Global.setSettings((SettingsAPI)Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[]{SettingsAPI.class},(p,m,a)->{
                if(!m.getName().equals("getFighterWingSpec"))return m.invoke(settings,a);
                var name=(String)a[0];
                var fighter=new DropshipTest.Ship("1",name);
                return mock(FighterWingSpecAPI.class,(n,args)->switch(n){
                    case "getRole" -> name.equals("dagger")?WingRole.BOMBER:WingRole.FIGHTER;
                    case "getNumFighters" -> 3;
                    case "getWingName" -> name;
                    case "getVariant" -> mock(ShipVariantAPI.class,(key,x)->key.equals("getHullSpec")?fighter.spec:fail(key));
                    default -> fail(n);
                });
            }));
    }
    Battle raid(){
        var b=RaidBattleTest.field(true,0);
        b.support.load(Global.getSector().getPlayerFleet(),market);
        return b;
    }
    Battle deployed(){
        Battle b=raid();
        b.deploy(0,0,1);place(b.units[0],10,30,0);b.indexUnits();
        return b;
    }
    void roster(){
        var f=new Invasion(market,null).battle.support;
        assert f.ships.size()==5;
        assert f.source(FIRE,0).hull.member()==ca.member;
        assert f.source(AIR,0).hull.member()==cv.member;
        assert f.source(JAM,0).hull.member()==dd.member;
        assert f.source(SMOKE,0).hull.member()==ff.member;
        assert f.source(DROP,0).hull.member()==tr.member;
        assert f.source(AIR,0).fighter==DropshipTest.sprites.get("broadsword.png");
        cv.wings=List.of();ca.civilian=true;dd.unready=true;ff.mothballed=true;tr.ally=true;
        f=raid().support;
        assert f.source(AIR,0)==null&&f.source(JAM,0)==null&&f.source(SMOKE,0)==null&&f.source(DROP,0)==null;
        assert f.source(FIRE,0).hull.member()==cv.member;
        cv.builtIn=List.of("dagger");ca.civilian=dd.unready=ff.mothballed=tr.ally=false;
        assert raid().support.source(AIR,0).bomber;
        ca.unready=true;
        Battle b=deployed();f=b.support;
        assert f.call(b,AIR,14,30,0)==null;
        b.tick=20*HZ;f.step(b);
        assert f.call(b,FIRE,14,30,0).equals("Ready in 15s");
        b.tick=AIR.cooldown;
        assert f.call(b,FIRE,14,30,0)==null;
        ca.unready=false;
        cv.builtIn=List.of();cv.wings=List.of("broadsword");
    }
    void contestedDrop(){
        Battle b=deployed();
        var f=b.support;
        place(b.units[0],30,30,0);
        b.reserve[1][0]=1;b.deploy(1,0,1);
        int x=36,y=30;
        while(x<53&&f.target(b,DROP,x,y)!=null)x++;
        assert x<53;
        Unit enemy=b.units[1];place(enemy,x+2,y,0);
        assert f.call(b,DROP,x,y,0)!=null&&f.missions.isEmpty();
        place(enemy,x+10,y,0);
        assert f.call(b,DROP,x,y,0)==null;
        place(enemy,x+2,y,0);b.tick=DROP.delay;f.step(b);
        assert f.missions.isEmpty()&&b.landed==1&&b.used[0]==1&&f.missions.isEmpty();
        place(enemy,x+10,y,0);
        assert f.call(b,DROP,x,y,0)==null;
        b.tick+=DROP.delay;f.step(b);
        assert b.landed==9&&b.waveUnits==1;
        for(int i=2;i<10;i++)assert dist(b.units[i].x,b.units[i].y,x,y)<sq(4);
    }
    void preserveCarrier(){
        Collections.swap(ships,ships.indexOf(ca.member),ships.indexOf(cv.member));
        Battle b=deployed();var f=b.support;
        assert f.call(b,FIRE,14,30,0)==null&&f.missions.get(0).ship.hull.member()==ca.member;
        assert f.call(b,AIR,14,30,0)==null&&f.missions.get(1).ship.hull.member()==cv.member;
        assert f.source(FIRE,b.tick).hull.member()==cv.member;
        b.tick=FIRE.cooldown;
        assert f.source(FIRE,b.tick).hull.member()==ca.member;
        Collections.swap(ships,ships.indexOf(ca.member),ships.indexOf(cv.member));
    }
    void jammerTargets(){
        var b=deployed();var f=b.support;
        b.reserve[1][0]=1;b.deploy(1,0,1);place(b.units[1],15,30,0);
        var post=new Base(new Site("post","Tower",1,false),16,30,1,1,1,1);
        b.bases.set(1,post);
        post.owner=0;
        assert f.call(b,JAM,15,30,0)!=null&&f.missions.isEmpty()&&f.source(JAM,0).ready==0;
        post.owner=1;post.hp=0;
        assert f.call(b,JAM,15,30,0)!=null;
        post.hp=post.max;
        assert f.call(b,JAM,15,30,0)==null;
        post.owner=0;
        b.tick=JAM.delay;f.step(b);
        assert f.missions.isEmpty()&&post.jammedUntil==0&&supplyDebits==0;
        b.reserve[1][2]=1;b.deploy(1,2,1);var tank=b.units[2];place(tank,15,30,0);
        assert f.call(b,JAM,15,30,0)==null;
        place(tank,28,30,0);b.tick+=JAM.delay;f.step(b);
        assert f.missions.isEmpty()&&supplyDebits==0&&f.source(JAM,b.tick).ready==b.tick&&tank.jammedUntil==0;
        assert f.call(b,JAM,20,30,0)==null;
    }
    void droneJammer(){
        supplies=6;supplyDebits=0;
        Battle b=deployed();var f=b.support;
        b.reserve[1][0]=8;
        assert b.deploy(1,0,8)==8;
        Unit pilot=b.units[8];
        place(pilot,18,30,0);
        pilot.begin(b.cell(18,30),HOLD,-1);
        pilot.delay=pilot.delay2=999;
        Unit tank=PropTest.unit(b,0,2,10,30);
        assert FleetSupport.jammable(b,pilot)&&!FleetSupport.jammable(b,b.units[1]);
        assert f.call(b,JAM,18,30,0)==null;
        b.tick=12;
        ArmorDroneTest.run(b,JAM.delay-13,pilot);
        assert tank.droneReady>b.tick&&supplies==6;
        pilot.burst=2;
        b.tick++;f.step(b);
        assert pilot.drone.jammedUntil==b.tick+5*HZ&&tank.droneReady==b.tick;
        assert pilot.jammedUntil==0&&pilot.burst==2&&pilot.drone.charges==3;
        assert !FleetSupport.jammable(b,pilot)&&supplies==3&&supplyDebits==1;
        pilot.burst=0;
        ArmorDroneTest.run(b,5*HZ-1,pilot);
        assert tank.hp==HP[2]&&pilot.drone.charges==3;
        ArmorDroneTest.run(b,2*HZ,pilot);
        assert tank.hp==HP[2]-26&&pilot.drone.charges==2;
        pilot.drone.charges=0;
        assert f.target(b,JAM,18,30)!=null:"empty drone offered as a target";
    }
    void strikeCosts(){
        for(var task:List.of(AIR,FIRE)){
            int price=task==AIR?10:25;
            fuel=price-.1f;fuelDebits=0;
            Battle b=deployed();var f=b.support;
            assert f.call(b,task,14,30,0)!=null&&f.missions.isEmpty()&&fuelDebits==0;
            fuel=price;assert f.call(b,task,14,30,0)==null;
            fuel=0;b.tick=task.delay;f.step(b);
            assert f.missions.isEmpty()&&f.fuelUsed==0&&fuelDebits==0;
            fuel=price;
            assert f.call(b,task,14,30,0)==null;
            var ship=f.missions.get(0).ship.hull.member();int index=ships.indexOf(ship);
            ships.remove(index);b.tick+=task.delay;f.step(b);ships.add(index,ship);
            assert f.missions.isEmpty()&&fuel==price&&fuelDebits==0;
            assert f.call(b,task,14,30,0)==null;
            b.withdrawal.begin(b);RaidBattleTest.complete(b);
            assert fuelDebits==0&&fuel==price;
            b=deployed();f=b.support;fuel=price+.5f;
            assert f.call(b,task,14,30,0)==null;
            b.tick=task.delay-1;f.step(b);assert fuel==price+.5f;
            b.tick++;f.step(b);f.step(b);
            assert f.fuelUsed==price&&fuelDebits==1&&fuel==.5f;
            if(task==AIR){
                for(int i=0;i<HZ;i++){b.tick++;f.step(b);}
                assert f.missions.get(0).fired==7&&fuelDebits==1;
            }
            b.withdrawal.begin(b);RaidBattleTest.complete(b);
            assert fuelDebits==1&&fuel==.5f;
        }
        cv.wings=List.of("dagger");fuel=10;fuelDebits=0;
        var b=deployed();var f=b.support;
        assert f.call(b,AIR,14,30,0)==null;
        for(int i=0;i<AIR.delay+HZ;i++)b.step();
        assert f.missions.get(0).fired==3&&fuel==0&&fuelDebits==1;
        cv.wings=List.of("broadsword");fuel=300;fuelDebits=0;
    }
    void clearance(){
        var b=deployed();var f=b.support;
        Object saved=data.remove("$MarketCMD_temp");
        assert f.call(b,FIRE,14,30,0)!=null&&f.missions.isEmpty();
        data.put("$MarketCMD_temp","other plugin");
        assert f.call(b,FIRE,14,30,0)!=null&&f.missions.isEmpty();
        data.put("$MarketCMD_temp",saved);
        var site=b.bases.get(1);place(b.units[0],site.x-14,site.y,0);
        assert f.call(b,FIRE,site.x,site.y,0)==null;
        temp.canBombard=false;b.tick=FIRE.delay;f.step(b);
        assert f.missions.isEmpty()&&site.damage==0&&fuelDebits==0;
        assert f.call(b,AIR,site.x,site.y,0)==null;
        temp.canBombard=true;
    }
    void settleStrikes(){
        fuel=35.5f;fuelDebits=0;supplies=5;supplyDebits=0;
        var session=new Invasion(market,null);
        var b=session.battle;
        b.deploy(0,0,8);
        var spotter=b.units[0];
        for(var task:List.of(FIRE,AIR,SMOKE)){
            assert b.support.call(b,task,spotter.x,spotter.y,0)==null;
        }
        for(int i=0;i<FIRE.delay;i++)b.step();
        assert fuelDebits==2&&b.support.fuelUsed==35&&fuel==.5f;
        b.withdrawal.begin(b);RaidBattleTest.complete(b);
        session.settle(4,0);session.settle(4,0);
        assert fuelDebits==2&&fuel==.5f&&guns==30&&food==6&&supplies==3&&supplyDebits==1;
    }
    void drop(){
        Battle b=deployed();
        var f=b.support;
        assert f.call(b,DROP,-5,30,0)!=null&&f.missions.isEmpty();
        assert f.call(b,DROP,b.w-8,30,0)!=null&&f.missions.isEmpty();
        assert f.call(b,DROP,14,36,0)==null;
        assert f.missions.size()==1&&b.landed==1&&b.used[0]==1;
        assert f.call(b,SMOKE,14,36,0)==null;
        for(int i=1;i<DROP.delay;i++)b.step();
        assert b.active[0]==1;
        b.step();
        assert b.landed==9&&b.used[0]==9&&b.active[0]==9&&b.eaten==1&&b.waveUnits==1;
        Set<Integer> positions=new HashSet<>();
        for(int i=1;i<9;i++){
            Unit u=b.units[i];
            assert u.type==0&&dist(14,36,u.x,u.y)<sq(4)&&positions.add(b.cell(u.x,u.y));
        }
        var baseline=deployed();
        baseline.deploy(0,0,2);b.deploy(0,0,2);
        assert b.units[9].x==baseline.units[1].x&&b.units[9].y==baseline.units[1].y;
        assert b.eaten==2&&b.waveUnits==3&&f.fuelUsed==6&&f.suppliesUsed==4;
        b.hit(b.units[1],999);b.withdrawal.begin(b);
        assert f.call(b,DROP,14,36,0)!=null;
        RaidBattleTest.complete(b);
        assert b.withdrawal.recovered==10&&personnel(b.loss[0])==1;
        // A regular wave can consume the last free capacity while the transport flies.
        b=deployed();f=b.support;
        assert f.call(b,DROP,14,36,0)==null;
        b.deploy(0,0,b.capacity(0,0));
        int landed=b.landed;
        b.tick=DROP.delay;f.step(b);
        assert b.landed==landed&&f.missions.isEmpty()&&f.source(DROP,b.tick).ready==b.tick;
        b=deployed();f=b.support;
        assert f.call(b,DROP,14,36,0)==null;
        b.withdrawal.begin(b);b.step();
        assert b.landed==1&&f.missions.isEmpty();
        b=deployed();f=b.support;
        assert f.call(b,DROP,14,36,0)==null;
        ships.remove(tr.member);
        b.tick=DROP.delay;f.step(b);
        assert b.landed==1&&f.missions.isEmpty();
        ships.add(tr.member);
    }
    void effects(){
        Battle b=deployed();
        var f=b.support;
        var r=new Weapon.Round();r.team=1;r.w=Weapon.ALL[0];r.x=21;r.y=30;
        Unit u=b.units[0];
        assert f.call(b,SMOKE,10,30,0)==null&&b.exposure(u,r.x,r.y,r.w)==1;
        b.tick=SMOKE.delay;f.step(b);
        assert b.exposure(u,r.x,r.y,r.w)==.7f&&b.exposure(u,13,30,r.w)==1;
        b.wound(u,r,40,1);assert u.hp==HP[0]-(int)((40-ARM[0])*.7f):u.hp;
        int health=u.hp;
        assert b.exposure(u,r.x,r.y,Weapon.ALL[4])==1;
        assert b.exposure(u,r.x,r.y,Weapon.ALL[6])==1;
        b.tick+=9*HZ;f.step(b);
        assert f.missions.isEmpty();
        b.reserve[1][2]=2;b.deploy(1,2,2);
        var gun=b.units[1];place(gun,15,30,0);gun.burst=3;
        b.tick=20*HZ;
        assert f.call(b,JAM,14,30,0)==null;
        b.tick+=JAM.delay;f.step(b);
        assert gun.jammedUntil==b.tick+5*HZ&&gun.burst==0&&b.units[2].jammedUntil==0;
        assert f.call(b,AIR,14,30,0)==null;
        assert f.call(b,AIR,14,30,0)!=null;
        assert f.source(FIRE,b.tick).hull.member()==ca.member;
        b.indexUnits();
        for(int i=0;i<3*HZ;i++){b.tick++;f.step(b);}
        assert gun.hp<HP[2]&&gun.hp>HP[2]/2&&u.hp==health;
        assert f.call(b,FIRE,14,30,0)==null;
    }
    void turret(){
        Battle b=deployed();
        var post=new Base(new Site("defense","Turret",1,false),20,30,1,1,1,1);
        b.bases.set(1,post);
        Unit u=b.units[0];
        assert b.support.call(b,SMOKE,10,30,0)==null;
        b.tick=SMOKE.delay;b.support.step(b);
        b.objectives();
        assert u.hp==HP[0]-(int)((18-ARM[0])*.7f):u.hp;
        b.soft[b.cell(u.x+1,u.y)]=1;
        assert b.exposure(u,post.x,post.y,null)==COVER;
        b.tick=20*HZ;
        assert b.support.call(b,JAM,post.x,post.y,0)==null;
        b.tick+=JAM.delay;b.support.step(b);
        int hp=u.hp;b.objectives();assert u.hp==hp;
        b.tick+=5*HZ;b.support.step(b);b.objectives();assert u.hp<hp;
    }
    void bombard(){
        ca.size=HullSize.CAPITAL_SHIP;
        Battle b=deployed();
        var f=b.support;var site=b.bases.get(1);
        assert f.call(b,FIRE,site.x,site.y,0)!=null;
        place(b.units[0],site.x-14,site.y,0);
        for(int call=1;call<=3;call++){
            assert f.call(b,FIRE,site.x,site.y,0)==null;
            b.tick+=FIRE.delay-1;f.step(b);
            assert site.damage==185*(call-1);
            b.tick++;f.step(b);f.step(b);
            assert site.damage==185*call&&site.owner==1&&!b.raid.secured(1);
            assert f.fuelUsed==25*call;
            b.tick+=FIRE.cooldown;
        }
        assert f.call(b,FIRE,site.x,site.y,0)==null;
        ca.size=HullSize.CRUISER;
    }
    TacticalPanel panel(){
        var p=new TacticalPanel(raid(),null);p.pos=frame();
        key(p,Keyboard.KEY_B);assert !p.support.open;
        Arrays.fill(p.manifest,0);p.change(0,12);p.deploy();
        return p;
    }
    void controls(String root)throws Exception{
        TacticalPanel p=panel();
        click(p,908,640);assert p.support.open;
        var view=canvas(new String[]{root});
        p.paint(view);
        javax.imageio.ImageIO.write(view.screen,"png",new java.io.File(root,"build/fleet-support.png"));
        key(p,Keyboard.KEY_D);assert p.support.selected==DROP;
        key(p,Keyboard.KEY_ESCAPE);assert !p.ask&&!p.support.open&&p.b.support.missions.isEmpty();
        key(p,Keyboard.KEY_B);key(p,Keyboard.KEY_R);assert p.planning&&!p.support.open;
        key(p,Keyboard.KEY_R);key(p,Keyboard.KEY_B);click(p,261,607);
        assert p.support.selected==AIR;
        int x=Math.round(p.sx(11)),y=Math.round(p.sy(p.b.padY(1)));
        send(p,(n,a)->switch(n){
            case "getX" -> x;case "getY" -> 720-y;
            case "isMouseEvent","isLMBDownEvent" -> true;
            default -> null;
        });
        assert p.support.aiming;
        send(p,(n,a)->switch(n){
            case "getX" -> x;case "getY" -> 720-y-20;
            case "isMouseEvent","isLMBUpEvent","isMouseUpEvent" -> true;
            default -> null;
        });
        assert !p.support.open&&p.b.support.missions.get(0).dy>.99f;
        p.advance(.1f);assert p.b.tick==0;
        key(p,Keyboard.KEY_B);key(p,Keyboard.KEY_X);assert p.ask&&!p.support.open;
        key(p,Keyboard.KEY_RETURN);key(p,Keyboard.KEY_B);assert p.extracting()&&!p.support.open;
    }
    public static void main(String[] args){
        init();
        var test=new FleetSupportTest();
        test.fleet();test.roster();test.preserveCarrier();test.jammerTargets();
        test.strikeCosts();test.clearance();test.drop();test.contestedDrop();assert test.fuelDebits==2;
        test.effects();test.turret();test.bombard();
        try{test.controls(args[0]);}catch(Exception e){throw new AssertionError(e);}
        test.settleStrikes();test.droneJammer();
        System.out.println("Ship selection, strike costs, orbital permissions, jamming, drops, pad independence and controls passed.");
    }
}
