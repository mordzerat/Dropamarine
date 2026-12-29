package dropamarine;

import java.util.*;
import dropamarine.Battle.Base;
import dropamarine.Battle.Unit;
import static dropamarine.Command.Phase.*;
import static dropamarine.CommandTest.plan;

public class CommanderTest {
    static void deterministic(){
        Battle b=BattleTest.make(4,17,120);
        Battle control=BattleTest.make(4,17,120);
        var profiles=EnumSet.noneOf(Commander.class);
        for(int i=0;i<100;i++){
            String id="modded_"+i;
            b.command.configure(id);
            Commander c=b.command.commander;
            profiles.add(c);
            b.command.configure(id);
            assert c==b.command.commander;
            assert !c.title.isBlank()&&!c.description.isBlank();
        }
        assert profiles.size()==Commander.values().length;
        assert b.rng.nextLong()==control.rng.nextLong():"Commander consumed combat RNG";
    }
    static void response(Commander commander){
        Battle b=BattleTest.make(4,17,120);
        b.command.commander=commander;
        assert b.deploy(1,0,80)==80;
        plan(b,1);
        var ready=b.command.squads.stream().filter(s->s.reserve).toList();
        assert ready.size()==2;
        for(var s:ready)assert s.phase==HOLD&&s.site==commander.rally(b);
        Base north=b.bases.get(1),south=b.bases.get(2);
        for(Base a:List.of(north,south)){a.owner=-1;a.capture=0;}
        plan(b,15);
        assert ready.stream().allMatch(s->s.phase==ASSAULT);
        assert ready.stream().anyMatch(s->s.site==north)&&ready.stream().anyMatch(s->s.site==south);
        Base first=ready.get(0).site;
        plan(b,30);
        assert ready.get(0).site==first:"Reserves changed fronts without new contact";
        north.owner=1;north.capture=1;
        plan(b,45);
        assert ready.stream().allMatch(s->s.site==south&&s.phase==ASSAULT);
        var broken=ready.get(0);
        broken.suppression=1;
        plan(b,60);
        assert broken.phase==FALL_BACK&&broken.relief==null&&b.command.suppressed(broken.leader());
        assert ready.get(1).phase==ASSAULT&&ready.get(1).site==south;
        assert b.active[1]==80&&b.reserve[1][0]==40&&b.used[1]==80;
    }
    static void reaction(){
        for(Commander commander:Commander.values()){
            Battle b=BattleTest.make(4,17,120);
            b.command.commander=commander;
            Base a=b.bases.stream().min(Comparator.comparingInt(site->site.x)).orElseThrow();
            assert b.deploy(0,0,4)==4;
            for(Unit u:b.units)if(u!=null)MotionTest.place(u,a.x,a.y,0);
            assert b.deploy(1,0,80)==80;
            plan(b,1);
            boolean responds=b.command.squads.stream().anyMatch(s->s.reserve&&s.phase==ASSAULT&&s.site==a);
            assert responds==(commander==Commander.AGGRESSIVE||commander==Commander.MOBILE):commander;
        }
    }
    static void mobile(){
        Battle b=new Battle(BattleTest.make(4,17,100).world,100,0,100,new int[]{72,0,3,0,0});
        b.command.commander=Commander.MOBILE;
        assert b.deploy(1,2,3)==3;
        assert b.deploy(1,0,72)==72;
        plan(b,1);
        assert b.command.squads.stream().anyMatch(s->s.reserve&&s.armor);
    }
    static void watch(){
        Battle past=BattleTest.make(4,17,120);
        past.bases.get(1).damage=100;
        Battle b=BattleTest.make(4,17,120);
        b.history.load(b,"pirates",past.history.record(past,"pirates"));
        assert b.deploy(1,0,80)==80;
        b.command.deployGarrison();
        var s=b.command.squads.stream().filter(g->g.site==b.bases.get(1)&&g.post!=null).findFirst().orElseThrow();
        for(Unit u:s.members)assert u.garrison==s.post&&b.building(b.cell(u.x,u.y))==s.post;
        assert !s.reserve&&b.active[1]==80&&b.used[1]==80&&b.reserve[1][0]==40;
    }
    public static void main(String[] args){
        deterministic();
        for(Commander c:Commander.values())response(c);
        reaction();mobile();watch();
        System.out.println("Command doctrines, simultaneous attacks, armored reserves and returning guards passed.");
    }
}
