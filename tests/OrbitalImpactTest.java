package dropamarine;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import static dropamarine.Battle.*;
import static dropamarine.FleetSupport.Task.FIRE;
import static dropamarine.MotionTest.place;

/** Resolve real fleet orders against exposed, sheltered and moving defenders. */
public class OrbitalImpactTest {
    static final float X=19.5f,Y=30.5f;
    static Unit defender(Battle b,int type,float dx,float dy){
        int slot=b.count();
        b.reserve[1][type]++;
        assert b.deploy(1,type,1)==1;
        Unit u=b.units[slot];
        place(u,X+dx,Y+dy,0);
        u.assign(b.cell(u.x,u.y),HOLD,-1,false);
        return u;
    }
    static void profile(FleetSupportTest fixture,boolean capital){
        fixture.ca.size=capital?HullSize.CAPITAL_SHIP:HullSize.CRUISER;
        Battle b=fixture.deployed();
        var f=b.support;
        Unit spotter=b.units[0];place(spotter,X,Y,0);
        float ring=(capital?Weapon.HEAVY_ORBITAL:Weapon.ORBITAL).lethalRadius();
        assert ring>2&&ring<FIRE.radius;
        Unit center=defender(b,0,0,0),inner=defender(b,0,ring-.03f,0);
        Unit outer=defender(b,0,ring+.03f,0);
        Unit fringe=defender(b,0,3.7f,0),outside=defender(b,0,4.1f,0);
        Unit tank=defender(b,2,0,.2f),behind=defender(b,0,-2,0);
        b.blocks[b.cell(X-1,Y)]=-1;
        assert !b.sight(X,Y,behind.x,behind.y);
        b.indexUnits();
        assert f.call(b,FIRE,X,Y,0)==null;
        b.tick=FIRE.delay-1;f.step(b);
        assert center.hp==HP[0]&&b.kills[0]==0&&f.fuelUsed==0;
        b.tick++;f.step(b);
        assert center.hp<=0&&inner.hp<=0:"Direct hit failed to kill exposed marines";
        assert outer.hp>0&&outer.hp<fringe.hp:"Lethality disagrees with the targeting ring";
        assert fringe.hp>0&&fringe.hp<HP[0]&&outside.hp==HP[0];
        assert behind.hp>0&&spotter.hp==HP[0]&&b.kills[1]==0;
        assert tank.hp<HP[2]&&tank.hp>HP[2]/2;
        assert b.kills[0]==2&&b.loss[1][0]==2&&b.active[1]==5;
        int hp=tank.hp;
        f.step(b);
        assert f.fuelUsed==FIRE.fuel&&tank.hp==hp;
        System.out.printf("%s impact: exposed 2/2 killed, fringe %d HP, sheltered %d HP, tank %d HP%n",
            capital?"Capital":"Cruiser",fringe.hp,behind.hp,tank.hp);
    }
    static void overlap(FleetSupportTest fixture){
        Battle b=fixture.deployed();
        var f=b.support;
        for(int i=0;i<8;i++)defender(b,0,i%4*.5f,i/4*.5f);
        b.indexUnits();
        assert f.call(b,FIRE,X,Y,0)==null;
        assert f.call(b,FIRE,X,Y,0)==null;
        b.tick=FIRE.delay;f.step(b);
        assert b.kills[0]==8&&b.loss[1][0]==8&&b.active[1]==0&&b.used[1]==0;
        assert b.command.messages.stream().filter(s->s.contains("Orbital fire")&&s.contains("8 kills")).count()==1;
        assert f.fuelUsed==2*FIRE.fuel;
    }
    static void crowd(FleetSupportTest fixture,boolean marching){
        Battle b=fixture.deployed();
        place(b.units[0],X-11,Y,0);
        b.reserve[1][0]=25;
        b.step(); // Let the garrison form its squads and assign initial posts.
        assert b.active[1]==25;
        for(int i=0;i<25;i++){
            Unit u=b.units[1+i];
            place(u,X+(i%5-2)*.55f,Y+(i/5-2)*.55f,0);
            u.assign(b.cell(u.x+(marching?14:0),u.y),marching?MOVE:HOLD,-1,false);
        }
        // Lead the moving column. Leave all three seconds of evasion and
        // terrain checks active, with the spotter outside rifle range.
        assert b.support.call(b,FIRE,X+(marching?7:0),Y,0)==null;
        for(int i=1;i<FIRE.delay;i++)b.step();
        assert b.active[1]==25&&b.shots==0;
        int evading=0;
        for(Unit u:b.units)if(u!=null&&u.team==1&&u.evade>=0)evading++;
        b.step();
        int killed=b.loss[1][0];
        System.out.printf("%s: %d/25 evading at impact, %d killed, %d escaped%n",
            marching?"Column":"Crowd",evading,killed,b.active[1]);
        assert evading>0&&killed>0&&killed<25;
        assert b.shots==0&&b.active[1]+killed==25&&b.kills[0]==killed;
    }
    public static void main(String[] args){
        CampaignTest.init();
        var fixture=new FleetSupportTest();
        fixture.fleet();
        profile(fixture,true);
        profile(fixture,false);
        overlap(fixture);
        crowd(fixture,false);
        crowd(fixture,true);
    }
}
