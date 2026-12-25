package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;
import static dropamarine.Command.Phase.INTERCEPT;
import static dropamarine.Command.Phase.FALL_BACK;

/** Actual return movement, crossfire and pursuit on deterministic raid maps. */
public class InterceptionTest {
    static Battle field(int ships,int guards){
        Battle b=new Battle(new World("Exit",5,9,0,10,List.of(new Site("population","HQ",0,false))),
            100,0,10,new int[]{guards,0,0,0,0},ships);
        for(FloorPlan f:List.copyOf(b.plans))b.collapse(f);
        Arrays.fill(b.blocks,0);b.features.clear();b.clearances();
        b.raid=new Raid(1,false);b.raid.add(0,"Shipment");
        return b;
    }
    static void initialPatrol(){
        Battle b=RaidBattleTest.field(false,96);
        b.deploy(0,0,16);b.reinforce();
        var squads=b.command.squads;
        assert b.active[1]==96&&b.reserve[1][0]==0;
        assert squads.stream().anyMatch(s->s.post!=null&&s.site==b.bases.get(1));
        assert squads.stream().filter(s->s.phase==INTERCEPT).count()==1;
        var patrol=squads.stream().filter(s->s.phase==INTERCEPT).findFirst().orElseThrow();
        assert patrol.post==null&&patrol.ambush==null&&patrol.reserve;
        for(Unit u:patrol.members)assert u.x>ZONE+u.arm.range&&b.foot[b.cell(u.x,u.y)]&&u.order==HOLD;
        b.step();assert b.command.arrows.stream().noneMatch(a->a.team()==1);
        var a=b.bases.get(1);
        a.owner=0;a.capture=-1;
        b.objectives();
        for(int i=0;i<16;i++){
            Unit u=b.units[i];
            MotionTest.place(u,a.x-a.w-2.5f,a.y+i%3+.5f,0);
        }
        CommandTest.plan(b,15);
        assert !b.withdrawal.active&&b.raid.done()==1;
        assert b.command.alerts.stream().anyMatch(alert->alert.message().contains("cut off"));
        assert patrol.phase==INTERCEPT&&patrol.dest%b.w<a.x;
        int assigned=patrol.dest;
        CommandTest.plan(b,30);
        assert patrol.dest==assigned&&b.command.alerts.stream().filter(alert->alert.message().contains("cut off")).count()==1;
        patrol.suppression=1;
        CommandTest.plan(b,45);
        assert patrol.phase==FALL_BACK:"An interception must not override a broken squad";
    }
    static void intercept(){
        Battle b=field(1,8);
        assert Terrain.place(b,69,60,3,8);
        b.clearances();
        b.deploy(0,0,1);b.deploy(1,0,8);
        Unit raider=b.units[0];
        MotionTest.place(raider,106.5f,60.5f,(float)Math.PI);
        for(int i=1;i<=8;i++)MotionTest.place(b.units[i],51.5f+i%4,45.5f+i/4,0);
        b.withdrawal.begin(b);b.step();
        Command.Squad s=b.command.squads.get(0);
        assert s.phase==INTERCEPT&&s.dest%b.w<raider.x&&s.dest%b.w>ZONE;
        assert b.command.alerts.stream().anyMatch(a->a.message().contains("cut off"));
        assert b.command.arrows.size()==1;
        for(int i=0;i<45*HZ&&b.state==RUNNING;i++){
            b.step();
            for(Unit u:s.members){
                assert u.x>=ZONE&&b.foot[b.cell(u.x,u.y)];
                assert dist(u.px,u.py,u.x,u.y)<sq(.2f):"Interceptor teleported";
            }
        }
        assert b.shots>0&&b.state==LOST&&b.loss[0][0]==1&&b.withdrawal.stranded==0;
        assert b.command.alerts.stream().filter(a->a.message().contains("cut off")).count()==1;
    }
    static void pursuit(){
        Battle b=field(1,8);
        b.deploy(0,0,1);b.deploy(1,0,8);
        MotionTest.place(b.units[0],90.5f,60.5f,(float)Math.PI);
        for(int i=1;i<=8;i++)MotionTest.place(b.units[i],105.5f+i%4,59.5f+i/4,(float)Math.PI);
        b.withdrawal.begin(b);b.step();
        assert b.command.alerts.stream().anyMatch(a->a.message().contains("rear guard"));
        var s=b.command.squads.get(0);
        assert s.phase==INTERCEPT&&s.dest%b.w<90;
        for(int i=0;i<3*HZ;i++)b.step();
        assert s.dest%b.w<85:"failed to update pursuit of moving column";
        RaidBattleTest.complete(b);
        assert b.withdrawal.recovered==1:"a trailing patrol cannot catch every raid";
    }
    static void split(){
        Battle b=field(2,16);
        b.deploy(0,0,2);b.deploy(1,0,16);
        for(int i=0;i<2;i++){
            float y=b.padY(b.padForShip(i));
            MotionTest.place(b.units[i],106.5f,y,(float)Math.PI);
            for(int j=0;j<8;j++)MotionTest.place(b.units[2+8*i+j],55.5f+j%4,y+(i==0?13:-13)+j/4,0);
        }
        b.withdrawal.begin(b);b.step();
        assert b.command.arrows.size()==2;
        var first=b.command.arrows.get(0);var second=b.command.arrows.get(1);
        assert Math.abs(first.ty()-second.ty())>50:"both squads followed the same landing ship";
    }
    public static void main(String[] args){
        initialPatrol();intercept();pursuit();split();
        System.out.println("Raid patrol, covered interception, rear pursuit, suppression and split extraction passed.");
    }
}
