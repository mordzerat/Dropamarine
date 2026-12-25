package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;

public class BattleTest {
    static Battle make(int size,int seed,int men){
        List<Site> sites=new ArrayList<>();
        for(int i=0;i<size*2;i++)sites.add(new Site("i"+i,"Base "+i,0,false));
        return new Battle(new World("Test",size,seed,0,10,sites),men,0,men,new int[]{men,0,0,0,0});
    }
    static void armyStrength(){
        World world=make(3,1,1).world;
        assert new Battle(world,100,1000,0,new int[MAX]).strength()==0;
        assert new Battle(world,100,1000,1,new int[MAX]).strength()==5*DP[4];
        assert new Battle(world,2,20,1,new int[MAX]).strength()==DP[4];
        assert new Battle(world,2,5,1,new int[MAX]).strength()==2*DP[1];
        assert new Battle(world,3,5,1,new int[MAX]).strength()==DP[2];
        assert new Battle(world,10,27,1,new int[MAX]).strength()==DP[4]+DP[2]+2*DP[1]+3*DP[0];
    }
    static void armorPlanning(){
        World world=make(3,2,1).world;
        Battle b=new Battle(world,200,1000,20,new int[MAX]);
        b.share=450;
        int[] balanced={0,0,15,10,5};
        assert Arrays.equals(b.armorPlan(),balanced);
        assert Arrays.equals(b.armorPlan(),balanced)&&b.count()==0&&b.landed==0&&b.committed==0;
        b.used[0]=430;
        assert Arrays.equals(b.armorPlan(),new int[]{0,0,2,0,0}):"Two tanks fit where a mech would waste DP";
        b.used[0]=0;b.active[1]=CAP-2;
        assert Arrays.equals(b.armorPlan(),new int[]{0,0,0,0,2});
        b.active[1]=CAP;
        assert power(b.armorPlan())==0;
        Battle wave=new Battle(world,100,1000,1,new int[MAX]);
        assert wave.deploy(0,0,9)==9&&wave.eaten==1;
        assert Arrays.equals(wave.armorPlan(),new int[]{0,0,0,1,0}):"Already paid for the tenth person";
        assert wave.deploy(0,3,1)==1&&power(wave.armorPlan())==0;
        Battle gear=new Battle(world,100,25,10,new int[MAX]);
        assert gear.deploy(0,4,1)==1;
        assert Arrays.equals(gear.armorPlan(),new int[]{0,0,1,0,0});
        assert power(new Battle(world,1,5,1,new int[MAX]).armorPlan())==0;
        assert power(new Battle(world,50,500,5,new int[MAX],0).armorPlan())==0;
    }
    static void layout(int i){
        Battle sample=make(3+i%7,i,2000);
        Theater theater=new Theater(sample);
        for(Theater.Road road:theater.roads)assert sample.blocks[sample.cell(road.x(),road.y())]>=0;
        assert sample.bases.size()==sample.world.sites().size();
        Battle.Field route=sample.new Field(sample.slot(5,sample.h/2),true);
        for(Base site:sample.bases)assert route.d[sample.approach(site)]>=0;
        for(District.Block block:theater.district.blocks){
            int q=sample.slot(block.x(),block.y());
            assert sample.building(q)!=null&&!sample.wide[q];
        }
        InteriorTest.layout(sample);
    }
    public static void main(String[] args){
        armyStrength();
        armorPlanning();
        // Layouts are independent, so check them side by side.
        java.util.stream.IntStream.range(0,160).parallel().forEach(BattleTest::layout);
        Battle b=make(5,1,1000);
        assert b.deploy(0,0,1)==1;
        assert b.deploy(0,0,9)==9&&b.eaten==1;
        b.deploy(0,0,5000);b.reinforce();
        assert b.count()==CAP&&b.capacity(0,0)==0;
        int before=b.share;
        b.bases.get(0).owner=0;b.updateShare();
        assert b.share>before && b.count()==CAP;
        b.hit(b.units[999],10000);b.reinforce();assert b.count()<=CAP;
        Battle siege=make(4,2,100);
        siege.deploy(0,0,20);
        Base target=siege.bases.get(0);
        for(Unit u:siege.units)if(u!=null){
            u.x=target.x-target.w-1;u.y=target.y;
            u.assign(siege.approach(target),FOCUS,CAP,false);
        }
        for(int i=0;i<120;i++){siege.index();for(Unit u:siege.units)if(u!=null)siege.act(u);}
        assert target.disruption()==180 && siege.blocks[siege.slot(target.x,target.y)]==0;
        for(int i=0;i<6;i++)siege.objectives();
        assert target.owner==0 && siege.morale[1]<100;
        Battle skirmish=make(3,2,1);
        skirmish.deploy(0,0,1);skirmish.reinforce();
        skirmish.units[0].x=skirmish.units[1].x-1;
        skirmish.units[0].y=skirmish.units[1].y;
        skirmish.units[1].hp=1;
        for(int i=0;i<90;i++)skirmish.step();
        assert skirmish.state==WON && skirmish.kills[0]==1 && skirmish.reserve[1][0]==0;
        Battle lane=make(5,9,1000);
        lane.deploy(0,0,1);
        Unit a=lane.units[0];int end=lane.slot(lane.w-3,lane.h/2);
        a.assign(end,MOVE,-1,false);
        for(int i=0;i<2000;i++){lane.index();lane.move(a,a.order==MOVE);assert lane.open(lane.cell(a.x,a.y),false);}
        assert lane.cell(a.x,a.y)==end : "blocked route";
        System.out.println("Layout, food rounding, deployment cap, capture and traversal passed.");
        for(int round=0;round<3;round++){
            Battle sim=make(6,11,3000);
            sim.deploy(0,0,sim.share);sim.reinforce();
            for(Unit u:sim.units){
                if(round!=1)u.x=sim.w/2f+(u.team==0?-1:1)*(1+u.id%5);
                int q=sim.nearest(sim.cell(u.x,u.y),false);
                u.x=q%sim.w+.5f;u.y=q/sim.w+.5f;
                if(u.team==0)u.assign(sim.slot(sim.w-6,sim.h/2),ATTACK_MOVE,-1,false);
            }
            long[] samples=new long[900];
            for(int i=0;i<samples.length;i++){
                long begin=System.nanoTime();
                for(int step=0;step<1+i%2;step++){
                    // Sustain the full 1000-unit load independently of casualties and the capture state.
                    sim.tick++;sim.index();sim.command.step();
                    if(sim.tick%15==0)sim.objectives();
                    for(Unit u:sim.units){u.hp=100000;sim.act(u);}
                }
                samples[i]=System.nanoTime()-begin;
            }
            Arrays.sort(samples);
            System.out.printf("3x, 1000 units, %d shots; simulation-only ms/frame mean %.2f p95 %.2f p99 %.2f max %.2f%n",
                sim.shots,Arrays.stream(samples).average().getAsDouble()/1e6,samples[855]/1e6,samples[891]/1e6,samples[899]/1e6);
        }
    }
}
