package dropamarine;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShipTypeHints;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.MarketCMD;
import com.fs.starfarer.api.loading.WingRole;
import java.util.*;
import static dropamarine.Battle.*;

/** A small, shared allowance for the entire operation, independent of waves. */
final class FleetSupport {
    static final int CALLS=3, INTERVAL=20*HZ, REARM=45*HZ, SQUAD=8;
    enum Task {
        AIR("Air strike","CV","Carrier with a fitted wing",2,30,10),
        FIRE("Orbital fire","CA+","Cruiser or capital warship",4,90,25),
        JAM("Jam defenses","DD","Destroyer",10,30,0),
        SMOKE("Smoke screen","FF","Frigate",8,30,0),
        DROP("Airdrop","Transport","Troop transport",3,90,0);
        final String title,code,requires;
        final int radius,delay,fuel;
        Task(String title,String code,String requires,int radius,int delay,int fuel){
            this.title=title;this.code=code;this.requires=requires;this.radius=radius;this.delay=delay;
            this.fuel=fuel;
        }
    }
    static final Task[] TASKS=Task.values();
    static final class Ship {
        final Dropship hull;
        final int index;
        final EnumSet<Task> roles=EnumSet.noneOf(Task.class);
        int ready,fighters;
        boolean bomber,capital;
        String wing;
        SpriteAPI fighter;
        Ship(Dropship hull,int index){this.hull=hull;this.index=index;}
        void loadWing(FleetMemberAPI member){
            var variant=member.getVariant();
            var ids=new LinkedHashSet<String>();
            var fitted=variant==null?null:variant.getFittedWings();
            var builtIn=member.getHullSpec().getBuiltInWings();
            if(fitted!=null)ids.addAll(fitted);
            if(builtIn!=null)ids.addAll(builtIn);
            for(String id:ids){
                if(id==null||id.isBlank())continue;
                com.fs.starfarer.api.loading.FighterWingSpecAPI spec;
                try{spec=Global.getSettings().getFighterWingSpec(id);}
                catch(RuntimeException ex){
                    Global.getLogger(FleetSupport.class).warn("Unavailable fighter wing "+id,ex);
                    continue;
                }
                if(spec==null||spec.getNumFighters()<1||spec.getRole()==WingRole.SUPPORT)continue;
                var plane=spec.getVariant();
                if(plane==null||plane.getHullSpec()==null)continue;
                var sprite=Dropship.image(plane.getHullSpec().getSpriteName());
                if(sprite==null)continue;
                fighter=sprite;fighters=Math.min(3,spec.getNumFighters());
                wing=spec.getWingName();
                if(wing==null||wing.isBlank())wing=id;
                bomber=spec.getRole()==WingRole.BOMBER;
                roles.add(Task.AIR);
                if(bomber)break;
            }
        }
    }
    final List<Ship> ships=new ArrayList<>();
    int remaining=CALLS,next,fuelUsed;
    Mission mission;
    private CampaignFleetAPI fleet;
    private MarketAPI market;

    // The pad roster is only a subset of the fleet. A dual-role ship has one
    // readiness clock even when it can answer two different orders.
    void load(CampaignFleetAPI fleet,MarketAPI market){
        this.fleet=fleet;this.market=market;
        Set<String> seen=new HashSet<>();
        for(var member:fleet.getFleetData().getMembersListCopy()){
            if(!Dropship.eligible(member)||!seen.add(member.getId()))continue;
            var variant=member.getVariant();
            var hints=member.getHullSpec().getHints();
            boolean transport=hints.contains(ShipTypeHints.TRANSPORT)||variant!=null&&
                (variant.hasHullMod(HullMods.GROUND_SUPPORT)||variant.hasHullMod(HullMods.ADVANCED_GROUND_SUPPORT));
            boolean ready=member.canBeDeployedForCombat();
            if(!transport&&(!ready||member.isCivilian()&&!member.isCarrier()))continue;
            var hull=Dropship.from(member);
            if(hull==null)continue;
            var ship=new Ship(hull,ships.size());
            if(transport)ship.roles.add(Task.DROP);
            if(ready&&member.isCarrier())ship.loadWing(member);
            if(ready&&!member.isCivilian()&&!hints.contains(ShipTypeHints.TRANSPORT)){
                ship.capital=member.isCapital();
                if(ship.capital||member.isCruiser())ship.roles.add(Task.FIRE);
                else if(!member.isCarrier()){
                    if(member.isDestroyer())ship.roles.add(Task.JAM);
                    else if(member.isFrigate())ship.roles.add(Task.SMOKE);
                }
            }
            if(!ship.roles.isEmpty())ships.add(ship);
        }
    }
    Ship source(Task task,int tick){
        Ship best=null;
        for(var s:ships)if(s.roles.contains(task)&&(best==null||prefer(s,best,task,tick)))best=s;
        return best;
    }
    // Earliest available ship first. Keep other orders available during rearm,
    // particularly air strikes when a dedicated cruiser can fire instead.
    private static boolean prefer(Ship s,Ship best,Task task,int tick){
        int ready=Math.max(tick,s.ready),other=Math.max(tick,best.ready);
        if(ready!=other)return ready<other;
        if(s.roles.size()!=best.roles.size())return s.roles.size()<best.roles.size();
        if(s.roles.contains(Task.AIR)!=best.roles.contains(Task.AIR))return !s.roles.contains(Task.AIR);
        return task==Task.FIRE&&s.capital&&!best.capital||task==Task.AIR&&s.bomber&&!best.bomber;
    }
    private boolean present(Ship ship,Task task){
        var m=ship.hull.member();
        return fleet.getFleetData().getMembersListCopy().contains(m)&&Dropship.eligible(m)
            &&(task==Task.DROP||m.canBeDeployedForCombat());
    }
    static int seconds(int ticks){return (ticks+HZ-1)/HZ;}
    int availableFuel(){
        return fleet==null?0:Math.max(0,(int)fleet.getCargo().getFuel());
    }
    // Quick raids can be legal while the campaign still denies bombardment.
    // Read the current verdict, including subclasses supplied by other mods.
    private String strikeBlock(Task task){
        if(task==Task.FIRE){
            var memory=market==null?null:market.getMemoryWithoutUpdate();
            if(memory==null||!(memory.get("$MarketCMD_temp") instanceof MarketCMD.TempData t)||t.nonMarket)
                return "Orbital clearance unavailable";
            if(!t.canBombard)return "Orbital defenses block bombardment";
        }
        return task.fuel>0&&availableFuel()<task.fuel?"Need "+task.fuel+" fuel":null;
    }
    String blocked(Battle b,Task task,Ship ship){
        if(ship==null)return "Requires "+task.requires.toLowerCase(Locale.ROOT);
        if(!b.started||b.active[0]==0||b.state!=RUNNING||b.withdrawal.active)return "No active landing force";
        if(remaining==0)return "No calls left";
        int wait=Math.max(next,ship.ready)-b.tick;
        if(wait>0)return "Ready in "+seconds(wait)+"s";
        if(task==Task.DROP&&b.capacity(0,0)<SQUAD)return "Need 8 marines, food and 8 DP";
        return strikeBlock(task);
    }
    /** Only ground troops can mark offensive targets. A drop may also use a
     * secure perimeter, so the transport can reinforce an exposed flank. */
    String target(Battle b,Task task,float x,float y){
        return target(b,task,x,y,null);
    }
    private String target(Battle b,Task task,float x,float y,int[] cells){
        if(!(x>=0&&y>=0&&x<b.w&&y<b.h))return "Choose a point on the battlefield";
        boolean drop=task==Task.DROP,near=false;
        for(var u:b.units)if(u!=null&&u.hp>0){
            float d=dist(u.x,u.y,x,y);
            if(u.team==0&&d<=sq(drop?26:22))near=true;
            if(drop&&u.team==1&&d<sq(6))return "Hostiles too close to the drop zone";
        }
        if(drop){
            for(var base:b.bases)if(base.owner==0&&!base.contested&&dist(base.x,base.y,x,y)<=sq(18))near=true;
            if(!near)return "Drop near your troops or a secured site";
            if(landing(b,x,y,cells)<SQUAD)return "Choose clear ground for 8 marines";
        }else if(!near)return "Move a friendly unit within 22 cells";
        if(task==Task.JAM&&!jam(b,x,y,0))return "No enemy vehicles or active turrets in range";
        return null;
    }
    static boolean jammable(Unit u,int tick){
        return u!=null&&u.team==1&&u.hp>0&&u.type>=2&&u.jammedUntil<=tick;
    }
    static boolean jammable(Base a,int tick){
        return a.owner==1&&a.hp>0&&a.site.defense()>0&&!a.site.damaged()&&a.jammedUntil<=tick;
    }
    static boolean inPulse(float x,float y,float tx,float ty){
        return dist(x,y,tx,ty)<=sq(Task.JAM.radius);
    }
    // With no expiry this is a read-only query for the first valid target.
    private static boolean jam(Battle b,float x,float y,int until){
        boolean hit=false;
        for(var u:b.units)if(jammable(u,b.tick)&&inPulse(x,y,u.x,u.y)){
            if(until==0)return true;
            u.jammedUntil=until;u.burst=u.burst2=0;hit=true;
        }
        for(var a:b.bases)if(jammable(a,b.tick)&&inPulse(x,y,a.x,a.y)){
            if(until==0)return true;
            a.jammedUntil=until;hit=true;
        }
        return hit;
    }
    private int landing(Battle b,float x,float y,int[] result){
        int cx=(int)x,cy=(int)y;
        if(!b.wide[b.cell(x,y)]||!b.foot[b.cell(x,y)])return 0;
        int n=0;
        for(int ring=1;ring<=2;ring++)for(int j=-ring;j<=ring;j++)for(int i=-ring;i<=ring;i++){
            if(Math.max(Math.abs(i),Math.abs(j))!=ring)continue;
            int px=cx+i,py=cy+j;
            if(px<1||py<1||px>=b.w-1||py>=b.h-1)continue;
            int p=b.slot(px,py);
            if(!b.foot[p]||b.blocks[p]!=0)continue;
            boolean occupied=false;
            for(var u:b.units)if(u!=null&&u.hp>0&&dist(px+.5f,py+.5f,u.x,u.y)<sq(RADIUS[u.type]+.3f)){
                occupied=true;break;
            }
            if(occupied)continue;
            if(result!=null)result[n]=p;
            if(++n==SQUAD)return n;
        }
        return n;
    }
    static final class Mission {
        final Task task;
        final Ship ship;
        final float x,y,dx,dy;
        final int due;
        boolean launched;
        int fired;
        Mission(Task task,Ship ship,float x,float y,float angle,int tick){
            this.task=task;this.ship=ship;this.x=x;this.y=y;
            dx=(float)Math.cos(angle);dy=(float)Math.sin(angle);due=tick+task.delay;
        }
        int duration(){return switch(task){
            case SMOKE -> 9*HZ;
            case JAM -> 5*HZ;
            case AIR -> 2*HZ;
            case FIRE,DROP -> HZ;
        };}
    }
    String call(Battle b,Task task,float x,float y,float angle){
        var ship=source(task,b.tick);
        String reason=blocked(b,task,ship);
        if(reason==null)reason=target(b,task,x,y);
        if(reason!=null)return reason;
        if(!present(ship,task))return "Support ship unavailable";
        mission=new Mission(task,ship,x,y,angle,b.tick);
        ship.ready=b.tick+REARM;next=b.tick+INTERVAL;remaining--;
        return null;
    }
    boolean screened(Battle b,Unit u,float fx,float fy){
        return mission!=null&&mission.task==Task.SMOKE&&b.tick>=mission.due&&u.team==0&&u.type<2
            &&b.tick<mission.due+mission.duration()&&dist(u.x,u.y,mission.x,mission.y)<=sq(Task.SMOKE.radius)
            &&dist(fx,fy,mission.x,mission.y)>sq(Task.SMOKE.radius);
    }
    void step(Battle b){
        var m=mission;
        if(m==null)return;
        int age=b.tick-m.due;
        if(age>=m.duration()||b.withdrawal.active&&(age<=0||m.task==Task.AIR)){
            mission=null;return;
        }
        if(age<0)return;
        if(age==0){
            if(m.launched)return;
            if(!present(m.ship,m.task)){abort(b,"Support ship unavailable");return;}
            // Pay once per run, after the delay. Never spend future raid loot
            // or touch campaign fuel for a rejected or cancelled order.
            if(m.task.fuel>0){
                String reason=strikeBlock(m.task);
                if(reason!=null){abort(b,reason);return;}
                fleet.getCargo().removeFuel(m.task.fuel);
                fuelUsed+=m.task.fuel;
            }
            m.launched=true;
        }
        if(!m.launched)return;
        if(m.task==Task.AIR){
            int gap=m.ship.bomber?9:4,count=m.ship.bomber?3:7;
            if(m.fired<count&&age==m.fired*gap){
                float d=(m.fired++-(count-1)*.5f)*(m.ship.bomber?5:2.8f);
                impact(b,m,m.x+m.dx*d,m.y+m.dy*d,m.ship.bomber?Weapon.BOMB:Weapon.STRAFE);
            }
            return;
        }
        if(age!=0)return;
        switch(m.task){
            case FIRE -> impact(b,m,m.x,m.y,m.ship.capital?Weapon.HEAVY_ORBITAL:Weapon.ORBITAL);
            case JAM -> {
                if(!jam(b,m.x,m.y,b.tick+m.duration()))abort(b,"No targets left in the pulse");
            }
            case DROP -> {
                int[] cells=new int[SQUAD];
                if(b.capacity(0,0)<SQUAD||target(b,m.task,m.x,m.y,cells)!=null){
                    abort(b,"Drop zone blocked or reserves unavailable");return;
                }
                b.airdrop(cells);
                b.indexUnits();
                b.command.message("8 marines landed");
            }
            default -> {}
        }
    }
    private void abort(Battle b,String reason){
        mission.ship.ready=next=b.tick;
        remaining++;mission=null;
        b.command.message(reason+". Call refunded.");
    }
    private void impact(Battle b,Mission m,float x,float y,Weapon w){
        if(x<0||y<0||x>=b.w||y>=b.h)return;
        var r=new Weapon.Round();
        r.w=w;r.team=0;r.type=3;r.x=x-m.dx*4;r.y=y-m.dy*4;r.ex=x;r.ey=y;
        r.blast=m.task==Task.FIRE;
        if(r.blast)for(var a:b.bases)if(a.owner!=0&&Math.abs(a.x-x)<a.w&&Math.abs(a.y-y)<a.h){r.base=a;break;}
        b.strike(r);
        b.noise(w.id,x,y);
        if(b.scenery!=null)b.scenery.flare(x,y,w.splash*.72f);
    }
}
