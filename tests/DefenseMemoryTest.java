package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;

public class DefenseMemoryTest {
    static Battle sortie(int seed,String report,boolean raid){
        Battle b=Scenarios.battle(0,seed);
        if(raid){
            b.raid=new Raid(b.bases.size(),false);
            b.raid.add(1,"Supplies");
        }
        b.history.load(b,"pirates",report);
        new TacticalPanel(b,null);
        assert b.deploy(0,0,16)==16;
        b.reinforce();
        return b;
    }
    static Set<Integer> posts(Battle b){
        Set<Integer> set=new TreeSet<>();
        for(var s:b.command.squads)if(s.ambush!=null)set.add(s.ambush.blind);
        return set;
    }
    static int patrol(Battle b){
        for(var s:b.command.squads)if(s.phase==Command.Phase.INTERCEPT)return s.dest;
        return -1;
    }
    static void replay(int seed){
        Battle a=sortie(seed,null,true);
        assert !a.history.active()&&a.history.record(a,"pirates")==null;
        a.bases.get(1).damage=150;
        a.tick=15;
        for(Unit u:a.units)if(u!=null&&u.team==0)MotionTest.place(u,ZONE+7,60,0);
        a.history.observe(a);
        String report=a.history.record(a,"pirates");
        assert report!=null;
        Battle b=sortie(seed,report,true);
        assert b.history.active()&&b.history.priority(b,b.bases.get(1));
        assert a.command.commander==b.command.commander&&b.share==a.share;
        assert a.defenders==b.defenders&&Arrays.equals(a.used,b.used)&&Arrays.deepEquals(a.reserve,b.reserve);
        assert Arrays.equals(a.blocks,b.blocks);
        for(Base site:b.bases)assert b.wide[b.approach(site)]&&b.foot[b.approach(site)];
        assert !posts(a).isEmpty()&&!posts(b).isEmpty()&&!posts(a).equals(posts(b));
        assert patrol(a)>=0&&patrol(b)>=0&&patrol(a)!=patrol(b);
        assert b.scenery.props.stream().anyMatch(p->p.kind==Scenery.BAGS&&p.x>=ZONE+20&&
            p.x<ZONE+40&&Math.abs(p.y-60)<10&&p.cells.length==3&&a.soft[p.cells[0]]==0&&b.soft[p.cells[0]]==1);
        Battle assault=sortie(seed,report,false);
        assert assault.command.squads.stream().anyMatch(s->s.armor&&s.leader().x<assault.w-13);
        assert assault.command.squads.stream().anyMatch(s->s.post!=null&&s.site==assault.bases.get(1));
        var memory=new DefenseMemory();
        memory.load(b,"hegemony",report);
        memory.load(b,"pirates",report+":broken");
        memory.load(b,"pirates",new Object());
        memory.load(Scenarios.battle(0,seed+1),"pirates",report);
        assert !memory.active();
    }
    public static void main(String[] args){
        for(int seed=0;seed<4;seed++)replay(seed);
        System.out.println("Return attacks keep the map and forces, shift guards, ambushes and patrols, and protect a previous approach.");
    }
}
