package dropamarine;

import java.util.List;
import static dropamarine.Battle.*;

/** Tactics only. No market, scripted end result, or second battle is required. */
public class RaidBattleTest {
    static Battle field(boolean sabotage,int defenders){
        var world=new World("Landing",4,61,0,7,List.of(
            new Site("population","HQ",0,false),new Site("spaceport","Port",0,false),
            new Site("mining","Mine",0,false)));
        var b=new Battle(world,240,400,25,new int[]{defenders,0,0,0,0},1);
        b.raid=new Raid(b.bases.size(),sabotage);
        b.raid.add(1,sabotage?"Disable port":"Supplies");
        return b;
    }
    static void complete(Battle b){
        int end=b.tick+b.withdrawal.remaining;
        while(b.state==RUNNING&&b.tick<end)b.step();
        assert b.state!=RUNNING&&b.withdrawal.remaining==0;
        assert b.active[0]==0&&b.used[0]==0&&b.withdrawal.left(b)==0;
        assert b.withdrawal.recovered+personnel(b.loss[0])==b.landed;
    }
    static void grouped(){
        Battle b=field(false,0);
        Raid r=b.raid;
        r.add(0,"Cache");r.add(1,"Fuel");
        assert r.target(1)&&!r.target(2)&&r.total()==3&&r.done()==0;
        assert r.name(1).contains("Supplies")&&r.name(1).contains("Fuel");
        assert r.site(2)==1&&r.objectiveName(2).equals("Fuel");
        b.deploy(0,0,12);
        Base port=b.bases.get(1);
        int approach=b.approach(port);
        for(Unit u:b.units)if(u!=null)MotionTest.place(u,approach%b.w+.5f,port.y,0);
        b.tick=90*HZ;
        for(int i=0;i<10;i++)b.objectives();
        assert b.bleeding==-1&&b.morale[0]==100&&port.owner==0;
        assert r.done()==2&&r.completed(0)&&!r.completed(1)&&r.completed(2);
        port.owner=1;port.capture=1;
        b.objectives();
        assert r.secured(1);
        b.morale[1]=0;b.step();
        assert b.state==RUNNING;
        b.withdrawal.begin(b);
        b.bases.get(0).owner=0;b.bases.get(0).capture=-1;
        b.objectives();
        assert !r.completed(1):"Awards must lock when the player calls extraction";
        complete(b);
        assert b.state==WON&&r.done()==2&&b.withdrawal.recovered==12;
    }
    static void roundTrip(boolean sabotage){
        Battle b=field(sabotage,0);
        Raid r=b.raid;
        if(sabotage)b.deploy(0,2,4);
        else b.deploy(0,0,16);
        for(Unit u:b.units)if(u!=null)u.selected=true;
        b.command.advance();
        for(Command.Squad squad:b.command.squads)assert squad.site==b.bases.get(1);
        for(int i=0;i<120*HZ&&!r.secured(1);i++)b.step();
        Base target=b.bases.get(1);
        assert b.state==RUNNING&&r.secured(1):target.capture;
        if(sabotage)assert target.damage>=target.max*.5f&&target.owner!=0;
        else assert target.owner==0;
        assert b.bases.get(0).owner==1&&b.bases.get(2).owner==1;
        b.withdrawal.begin(b);
        b.command.advance();
        assert b.command.squads.isEmpty()&&b.withdrawal.left(b)==b.landed;
        assert b.deploy(0,0,2)==0&&power(b.armorPlan())==0;
        int deadline=b.withdrawal.remaining;
        b.step();
        assert b.state==RUNNING&&b.withdrawal.remaining==deadline-1&&b.withdrawal.left(b)>0;
        b.withdrawal.begin(b);
        assert b.withdrawal.remaining==deadline-1;
        complete(b);
        assert b.state==WON&&b.withdrawal.recovered==b.landed&&b.withdrawal.stranded==0:b.withdrawal.stranded;
    }
    static void casualties(){
        Battle b=field(false,100);
        b.deploy(0,0,2);b.deploy(0,2,1);b.deploy(1,0,1);
        Base port=b.bases.get(1);
        port.owner=0;port.capture=-1;b.objectives();
        b.hit(b.units[1],5000);
        MotionTest.place(b.units[2],b.w/2f,b.h*.5f,0);
        b.withdrawal.begin(b);b.step();
        assert b.withdrawal.recovered==1&&b.withdrawal.left(b)==3&&b.loss[0][0]==1;
        assert b.active[1]==1&&b.reserve[1][0]==99:"defenders stay but reserves stop";
        b.withdrawal.remaining=1;b.step();
        assert b.state==WON&&b.withdrawal.stranded==3&&b.loss[0][2]==1;
        assert b.kills[1]==1&&b.withdrawal.left(b)==0;
        Battle failed=field(false,0);
        failed.deploy(0,0,1);
        failed.bases.get(1).owner=0;failed.bases.get(1).capture=-1;
        failed.objectives();failed.withdrawal.begin(failed);
        failed.hit(failed.units[0],5000);
        complete(failed);
        assert failed.raid.done()==1&&failed.state==LOST;
    }
    static void emptyHanded(){
        Battle b=field(false,0);
        b.withdrawal.begin(b);assert !b.withdrawal.active;
        b.deploy(0,3,1);
        Base port=b.bases.get(1);
        port.hp=0;port.damage=port.max;
        b.objectives();b.step();
        assert b.state==RUNNING&&b.raid.done()==0:"destruction alone cannot earn loot";
        b.withdrawal.begin(b);complete(b);
        assert b.state==RETREAT&&b.withdrawal.recovered==1;
    }
    static void underFire(){
        Battle b=field(false,12);
        b.deploy(0,0,2);b.deploy(1,0,4);
        var port=b.bases.get(1);
        port.owner=0;port.capture=-1;
        b.objectives();
        var rear=b.units[1];
        MotionTest.place(rear,32.5f,b.h/2f,0);
        rear.hp=1;
        for(int i=2;i<6;i++){
            Unit guard=b.units[i];
            MotionTest.place(guard,36.5f,b.h/2f+i-3,(float)Math.PI);
            guard.delay=0;
        }
        b.withdrawal.begin(b);
        complete(b);
        assert b.shots>0&&b.kills[1]==1&&b.loss[0][0]==1;
        assert b.state==WON&&b.withdrawal.recovered==1&&b.withdrawal.stranded==0;
    }
    public static void main(String[] args){
        grouped();roundTrip(false);roundTrip(true);casualties();emptyHanded();underFire();
        System.out.println("Raid target priority, sabotage, shared objectives, partial extraction, timeouts and casualties passed.");
    }
}
