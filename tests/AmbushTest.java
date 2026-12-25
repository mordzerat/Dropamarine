package dropamarine;

import static dropamarine.Battle.*;
import dropamarine.Command.Squad;

/** Exercise real defensive deployments and autonomous fire control. */
public class AmbushTest {
    static Battle city(int seed){
        Battle b=Scenarios.battle(seed%4,seed/4);
        new Theater(b);
        b.deploy(0,0,1);b.reinforce();
        b.index();
        return b;
    }
    static Squad screen(Battle b){
        return b.command.squads.stream().filter(s->s.ambush!=null).findFirst().orElseThrow();
    }
    static void layouts(){
        int watches=0,ridges=0;
        for(int seed=0;seed<8;seed++){
            Battle b=city(seed);
            int count=0,foot=0;
            for(Squad s:b.command.squads)if(s.team==1){
                if(!s.armor)foot++;
                if(s.ambush==null)continue;
                count++;
                assert s.ambush.quiet&&!s.reserve&&s.post==null&&!s.armor;
                int q=s.ambush.blind,p=s.ambush.crossing;
                float x=q%b.w+.5f,y=q/b.w+.5f,tx=p%b.w+.5f,ty=p/b.w+.5f;
                assert b.wide[p]&&b.foot[p]&&tx>ZONE+7;
                assert b.covered(x,y,tx,ty)&&b.sight(x,y,tx,ty);
                float r=(float)Math.sqrt(dist(x,y,tx,ty));
                if(Terrain.shoulder(b,x,y,(tx-x)/r,(ty-y)/r))ridges++;
                for(Unit u:s.members){
                    assert b.foot[b.cell(u.x,u.y)]&&b.inside[b.cell(u.x,u.y)]==null;
                    assert b.sight(u.x,u.y,tx,ty)&&dist(u.x,u.y,tx,ty)<=sq(u.arm.range);
                    for(Unit v:s.members)if(v!=u)assert dist(u.x,u.y,v.x,v.y)>=1;
                }
            }
            assert count<=Math.min(4,(foot+2)/5);
            watches+=count;
        }
        assert watches>=8&&ridges>0:"screen count "+watches+", ridge blinds "+ridges;
        System.out.println("Covered crossings "+watches+", ridge blinds "+ridges);
    }
    static void release(){
        Battle b=city(0);Squad s=screen(b);
        Ambush a=s.ambush;
        Unit scout=b.units[0];
        int point=a.crossing;
        float tx=point%b.w+.5f,ty=point/b.w+.5f;
        // Leave a visible scout at the edge of range without entering the crossing.
        boolean seen=false;
        search:for(int j=-9;j<=9;j++)candidate:for(int i=-9;i<=9;i++){
            float x=tx+i,y=ty+j;
            if(!b.foot[b.cell(x,y)]||dist(x,y,tx,ty)<9)continue;
            for(Unit u:s.members)if(dist(u.x,u.y,x,y)<=9)continue candidate;
            for(Unit u:s.members)if(dist(u.x,u.y,x,y)<=sq(u.arm.range)&&b.sight(u.x,u.y,x,y)){
                MotionTest.place(scout,x,y,0);seen=true;break search;
            }
        }
        assert seen;
        scout.delay=300;
        for(Unit u:s.members)u.delay=0;
        b.index();assert a.watch(b,s)&&a.quiet;
        for(int n=0;n<15;n++){
            b.tick++;b.index();
            for(Unit u:s.members){b.act(u);assert u.fired<0;}
        }
        MotionTest.place(scout,tx,ty,0);
        b.index();assert a.watch(b,s)&&!a.quiet;
        for(Unit u:s.members){assert u.target==0;b.act(u);}
        assert s.members.stream().filter(u->u.fired>=0).count()>=2;
        assert b.command.alerts.size()==1;
        b.tick+=7*HZ;
        assert !a.watch(b,s);
    }
    static void march(){
        Battle b=Scenarios.battle(0,0);new Theater(b);
        b.deploy(0,0,32);b.reinforce();
        Base near=b.bases.stream().min(java.util.Comparator.comparingInt(a->a.x)).orElseThrow();
        for(Unit u:b.units)if(u!=null&&u.team==0)u.assign(b.approach(near),MOVE,-1,false);
        for(int i=0;i<35*HZ&&b.state==RUNNING&&b.command.alerts.isEmpty();i++)b.step();
        assert b.command.alerts.stream().anyMatch(a->a.message().startsWith("Ambush")):"unguarded approach";
        for(int i=0;i<HZ&&b.state==RUNNING;i++)b.step();
        assert b.loss[0][0]>0;
    }
    static void breakContact(){
        Battle b=city(0);Squad s=screen(b);
        b.hit(s.leader(),8);
        assert s.ambush.watch(b,s)&&!s.ambush.quiet;
        b=city(0);s=screen(b);
        b.tick+=66*HZ;
        assert !s.ambush.watch(b,s);
        b=city(0);s=screen(b);
        b.raid=new Raid(b.bases.size(),false);
        b.raid.add(0,"Search");
        b.withdrawal.begin(b);
        assert !s.ambush.watch(b,s);
    }
    public static void main(String[] args){
        layouts();release();breakContact();march();
        System.out.println("Covered ambush deployment, fire discipline, coordinated volley and disengagement passed.");
    }
}
