package dropamarine;

import java.util.HashSet;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShipTypeHints;
import org.lwjgl.input.Keyboard;
import static dropamarine.Battle.*;
import static dropamarine.FleetSupport.Task.*;
import static dropamarine.PanelTest.*;
import static dropamarine.MotionTest.place;

/** Real order input plus fixed-tick support runs with stationary spotters. */
public class SupportSalvoTest extends FleetSupportTest {
    private static void until(Battle b,int end){
        while(b.tick<end){b.tick++;b.support.step(b);}
    }
    private void cruisers(){
        ships.clear();
        for(int i=0;i<10;i++){
            var ship=new DropshipTest.Ship("Eagle "+i,"Eagle");
            ship.size=HullSize.CRUISER;
            ships.add(ship.member);
        }
        ships.add(ships.get(0)); // A duplicate member must not yield an extra shot.
        var p=panel();
        Battle b=p.b;
        var f=b.support;
        fuel=11*FIRE.fuel;
        key(p,Keyboard.KEY_B);key(p,Keyboard.KEY_O);
        var used=new HashSet<String>();
        for(int i=0;i<10;i++){
            assert p.paused&&p.support.selected==FIRE;
            int x=Math.round(p.sx(11+i)),y=Math.round(p.sy(b.padY(1)));
            send(p,(n,a)->switch(n){
                case "getX" -> x;
                case "getY" -> 720-y;
                case "isMouseEvent","isLMBDownEvent","isShiftDown" -> true;
                default -> null;
            });
            assert f.missions.size()==i+1&&f.count(FIRE,b.tick)==9-i;
            assert used.add(f.missions.get(i).ship.hull.member().getId());
            assert f.availableFuel()==(10-i)*FIRE.fuel;
        }
        p.advance(.1f);
        assert !p.support.open&&b.tick==0&&fuelDebits==0;
        assert f.call(b,FIRE,14,b.padY(1),0)!=null;
        until(b,FIRE.delay-1);
        assert fuelDebits==0;
        until(b,FIRE.delay);f.step(b);
        assert fuelDebits==10&&fuel==FIRE.fuel&&f.fuelUsed==10*FIRE.fuel;
        assert f.missions.stream().allMatch(m->m.launched);
        until(b,FIRE.cooldown-1);
        assert f.missions.isEmpty()&&f.count(FIRE,b.tick)==0;
        until(b,FIRE.cooldown);
        assert f.count(FIRE,b.tick)==10;
        assert f.call(b,FIRE,14,b.padY(1),0)==null;
        assert f.count(FIRE,b.tick)==9&&f.availableFuel()==0;
        assert f.call(b,FIRE,14,b.padY(1),0)!=null;
        until(b,b.tick+FIRE.delay);
        assert fuel==0&&fuelDebits==11;
    }
    private void mixed(){
        Battle b=deployed();
        var f=b.support;
        b.reserve[1][2]=1;b.deploy(1,2,1);
        var tank=b.units[1];place(tank,24,30,0);b.indexUnits();
        fuel=FIRE.fuel+AIR.fuel+DROP.fuel;
        supplies=SMOKE.supplies+JAM.supplies+DROP.supplies;
        assert f.call(b,FIRE,20,30,0)==null;
        assert f.count(FIRE,0)==1&&f.count(AIR,0)==1;
        assert f.call(b,AIR,24,30,0)==null;
        assert f.count(FIRE,0)==0&&f.count(AIR,0)==0;
        assert f.call(b,SMOKE,10,30,0)==null;
        assert f.call(b,JAM,24,30,0)==null;
        assert f.call(b,DROP,14,36,0)==null;
        assert f.availableFuel()==0&&f.availableSupplies()==0&&f.missions.size()==5;
        assert fuelDebits==0&&supplyDebits==0;
        until(b,HZ);
        assert tank.jammedUntil>b.tick&&f.screened(b,b.units[0],30,30);
        assert fuelDebits==1&&supplyDebits==2&&b.landed==1;
        assert f.availableFuel()==0&&f.availableSupplies()==0;
        until(b,2*HZ);
        assert f.missions.stream().anyMatch(m->m.task==AIR&&m.fired==7);
        until(b,3*HZ);
        assert b.landed==9&&b.used[0]==9&&b.waveUnits==1;
        assert fuelDebits==3&&supplyDebits==3&&fuel==0&&supplies==0;
        assert f.fuelUsed==FIRE.fuel+AIR.fuel+DROP.fuel;
        assert f.suppliesUsed==SMOKE.supplies+JAM.supplies+DROP.supplies;
        until(b,AIR.cooldown);
        assert f.count(AIR,b.tick)==1&&f.count(FIRE,b.tick)==1;
        assert f.source(FIRE,b.tick).hull.member()==cv.member;
        until(b,FIRE.cooldown);
        assert f.count(FIRE,b.tick)==2;
    }
    private void delayedDrops(){
        ships.add(new DropshipTest.Ship("Second","Valkyrie",ShipTypeHints.TRANSPORT).member);
        var b=deployed();var f=b.support;
        fuel=2*DROP.fuel;supplies=DROP.supplies;
        assert f.call(b,DROP,14,36,0)==null;
        assert f.call(b,DROP,14,36,0)!=null&&f.count(DROP,b.tick)==1;
        assert f.call(b,SMOKE,10,30,0)!=null;
        supplies=0; // Cargo changed before touchdown. Do not charge the fuel portion.
        until(b,DROP.delay);
        assert fuelDebits==0&&supplyDebits==0&&f.count(DROP,b.tick)==2;
        assert b.landed==1&&f.availableFuel()==2*DROP.fuel;
        supplies=2*DROP.supplies;
        assert f.call(b,DROP,14,36,0)==null&&f.call(b,DROP,14,36,0)==null;
        until(b,b.tick+DROP.delay);
        assert b.landed==17&&b.waveUnits==1&&fuel==0&&supplies==0;
        var positions=new HashSet<Integer>();
        for(int i=1;i<17;i++)assert positions.add(b.cell(b.units[i].x,b.units[i].y));
    }
    private void screens(){
        var second=new DropshipTest.Ship("Wolf 2","Wolf");
        second.size=HullSize.FRIGATE;ships.add(second.member);
        var b=deployed();var f=b.support;
        b.deploy(0,0,1);place(b.units[1],26,30,0);
        assert f.call(b,SMOKE,10,30,0)==null;
        until(b,2*HZ);
        assert f.call(b,SMOKE,26,30,0)==null;
        until(b,2*HZ+SMOKE.delay);
        assert supplyDebits==2&&f.screened(b,b.units[0],45,30)&&f.screened(b,b.units[1],45,30);
        until(b,SMOKE.delay+9*HZ);
        assert !f.screened(b,b.units[0],45,30)&&f.screened(b,b.units[1],45,30);
        until(b,SMOKE.cooldown);
        assert f.count(SMOKE,b.tick)==1&&f.source(SMOKE,b.tick).hull.member()==ff.member;
        until(b,SMOKE.cooldown+2*HZ);
        assert f.count(SMOKE,b.tick)==2;
    }
    private void withdrawal(){
        var b=deployed();var f=b.support;
        place(b.units[0],28,30,0);
        fuel=100;supplies=10;
        assert f.call(b,FIRE,24,30,0)==null&&f.call(b,AIR,24,30,0)==null;
        assert f.call(b,DROP,14,36,0)==null&&f.call(b,SMOKE,28,30,0)==null;
        b.withdrawal.begin(b);
        until(b,SMOKE.delay);
        assert f.missions.size()==1&&f.missions.get(0).task==SMOKE;
        assert fuelDebits==0&&f.availableFuel()==100&&supplyDebits==1;
        assert f.availableSupplies()==10-SMOKE.supplies&&b.landed==1;
        assert f.call(b,FIRE,24,30,0)!=null;
        RaidBattleTest.complete(b);
        assert b.withdrawal.recovered==1&&fuelDebits==0&&supplyDebits==1;
    }
    private static SupportSalvoTest fixture(){
        init();
        var t=new SupportSalvoTest();
        t.fleet();
        return t;
    }
    public static void main(String[] args){
        fixture().cruisers();
        fixture().mixed();
        fixture().delayedDrops();
        fixture().screens();
        fixture().withdrawal();
        System.out.println("Ten paused cruiser orders, hull rearm, simultaneous support, cargo reservations and withdrawal passed.");
    }
}
