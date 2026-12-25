package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;

/** Repeatable battles for movement, rendering and input tests only. */
final class Scenarios {
    static final String[] NAMES={"Red Mesa","Frostline","Cinder Works","Verdant Gap"};
    static final int[] BIOME={1,4,3,6};
    static final int[][] ARMY={{680,60,8,3,1},{210,72,24,9,3},{470,140,13,16,5},{1800,0,0,0,0}};
    static final int[][] START={{100,30,10,4,1},{20,10,14,6,3},{60,25,7,5,3},{400,0,0,0,0}};
    static Battle battle(int index,int variant){
        List<Site> sites=new ArrayList<>();
        sites.add(new Site("population","Headquarters",0,false));
        sites.add(new Site("spaceport","Spaceport",0,false));
        sites.add(new Site("grounddefenses","Ground defenses",2,false));
        if(index==1)sites.add(new Site("fuelprod","Fuel depot",0,false));
        if(index==2){
            sites.add(new Site("heavybatteries","Batteries",3,false));
            sites.add(new Site("highcommand","Command post",3,false));
        }
        if(index!=3){
            sites.add(new Site("mining","Mining",0,false));
            sites.add(new Site("heavyindustry","Heavy industry",0,false));
            sites.add(new Site("militarybase","Military base",2,false));
        }else sites.add(new Site("farming","Hydroponics",0,false));
        int size=index==2?7:index==3?4:5;
        return new Battle(new World(NAMES[index],size,827+index*311+variant*19,BIOME[index],8,sites),
            1800,index==3?0:780,180,ARMY[index]);
    }
    /** HUD regression for a cleared raid, including crew aboard vehicles. */
    static TacticalPanel securedRaid(){
        var world=new World("Donn",4,61,4,4,List.of(new Site("population","Headquarters",0,false),
            new Site("spaceport","Spaceport",0,false),new Site("mining","Mining",0,false),
            new Site("IndEvo_ScrapYard","Salvage Yards",0,false)));
        Battle b=new Battle(world,647,356,513,new int[]{120,0,0,0,0});
        Raid r=b.raid=new Raid(b.bases.size(),false);
        r.add(3,"Ship Equipment");
        TacticalPanel p=new TacticalPanel(b,null);
        p.manifest[0]=58;p.manifest[2]=11;p.manifest[3]=8;p.manifest[4]=6;
        p.deploy();
        for(Unit u:b.units)if(u!=null&&(u.team==1||u.id<=12))b.hit(u,5000);
        Base site=b.bases.get(3);
        p.order(site.x,site.y,-1,false,false);
        for(int i=0;i<120*HZ&&r.done()==0;i++)b.step();
        assert r.done()==1&&b.state==RUNNING&&b.withdrawal.left(b)==99;
        p.paused=false;p.advance(.1f);p.clock+=10;
        p.mx=p.my=0;
        return p;
    }
    static TacticalPanel panel(int index,int seed){
        TacticalPanel p=new TacticalPanel(battle(index,seed),null);
        Arrays.fill(p.manifest,0);
        for(int i=0;i<MAX;i++)p.change(i,START[index][i]);
        if(index==3)p.manifest[0]=p.b.capacity(0,0);
        p.noticeTime=0;
        return p;
    }
}
