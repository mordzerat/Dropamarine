package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;

/** Exercise patrols, ambushes and returning raiders together on a generated city.
 * No combatant is repositioned and no objective is awarded by this test. */
public class TacticsTest {
    record Result(int flanks,int ambushShots,int interceptShots,int shotsOnExit){}
    static Result sortie(int seed){
        World world=Scenarios.battle(0,seed).world;
        var b=new Battle(world,300,240,30,new int[]{120,16,2,0,0},1);
        b.raid=new Raid(b.bases.size(),true);
        b.raid.add(1,"Disrupt port");
        var p=new TacticalPanel(b,null);
        Arrays.fill(p.manifest,0);
        p.change(0,60);p.change(1,24);p.change(2,10);
        p.deploy();p.advanceOrder();
        assert b.started;
        var flanking=new HashSet<Integer>();
        var ambushes=new HashSet<Integer>();
        var blocking=new HashSet<Integer>();
        int guards=0,ambushFire=0,interceptFire=0,returnFire=0,exit=-1;
        for(var s:b.command.squads)if(s.ambush!=null)guards++;
        for(int i=0;i<200*HZ&&b.state==RUNNING;i++){
            b.step();
            if(!b.withdrawal.active&&(b.raid.done()>0||b.tick==120*HZ)){
                exit=b.tick;
                p.extract();
            }
            for(var s:b.command.squads){
                if(s.flank!=null&&s.leader().via==s.flank.via())flanking.add(s.id);
                if(s.team!=1)continue;
                if(s.ambush!=null&&!s.ambush.quiet)ambushes.add(s.id);
                if(s.phase==Command.Phase.INTERCEPT&&s.members.stream().anyMatch(u->u.order!=HOLD))
                    blocking.add(s.id);
                for(Unit u:s.members){
                    if(u.fired!=b.tick)continue;
                    assert s.ambush==null||!s.ambush.quiet;
                    if(s.ambush!=null)ambushFire++;
                    if(s.phase==Command.Phase.INTERCEPT){
                        interceptFire++;
                        if(b.withdrawal.active)returnFire++;
                    }
                }
            }
            p.watch();
        }
        System.out.printf("City %d: %d flanking squads, %d watches, %d sprung (%d shots), "+
            "%d intercepting (%d shots, %d on exit), X at %ds, %d returned, %d lost, result %d.%n",
            seed,flanking.size(),guards,ambushes.size(),ambushFire,blocking.size(),interceptFire,
            returnFire,exit/HZ,b.withdrawal.recovered,personnel(b.loss[0]),b.state);
        assert b.active[1]+Arrays.stream(b.reserve[1]).sum()+Arrays.stream(b.loss[1]).sum()==138;
        assert b.withdrawal.recovered+personnel(b.loss[0])==b.landed;
        assert b.state==WON&&b.raid.done()==1&&b.withdrawal.recovered>0;
        return new Result(flanking.size(),ambushFire,interceptFire,returnFire);
    }
    public static void main(String[] args){
        int flanks=0,ambush=0,intercept=0,exit=0;
        for(int seed=0;seed<4;seed++){
            var result=sortie(seed);
            flanks+=result.flanks;ambush+=result.ambushShots;
            intercept+=result.interceptShots;exit+=result.shotsOnExit;
        }
        // Not every city needs a detour or a successful interception.
        assert flanks>0&&ambush>0&&intercept>0&&exit>0;
    }
}
