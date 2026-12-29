package dropamarine;

import java.util.*;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.campaign.econ.*;
import com.fs.starfarer.api.impl.PlayerFleetPersonnelTracker;
import com.fs.starfarer.api.impl.campaign.CoreReputationPlugin;
import com.fs.starfarer.api.impl.campaign.econ.RecentUnrest;
import com.fs.starfarer.api.impl.campaign.graid.GroundRaidObjectivePlugin;
import com.fs.starfarer.api.impl.campaign.ids.Commodities;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.MarketCMD;
import com.fs.starfarer.api.impl.campaign.submarkets.StoragePlugin;
import static dropamarine.Battle.*;
import static dropamarine.DropamarinePlugin.nex;

final class Invasion {
    final MarketAPI market;
    final String planetName;
    final InteractionDialogAPI dialog;
    final CargoAPI cargo;
    final FactionAPI old;
    final Battle battle;
    final List<Dropship> ships;
    final List<FactionAPI> recipients=new ArrayList<>();
    final FactionAPI original;
    final SectorAPI sector=Global.getSector();
    final int[] maximum;
    final DropamarinePlugin.Landing plan;
    private final MarketCMD.TempData raidData;
    private final List<GroundRaidObjectivePlugin> targets;
    private boolean settled;
    static final String PREFIX="$dropamarine_";
    static final String[] ACTION={"Annex","Transfer","Liberate","Plunder","Leave"};
    static int biome(MarketAPI m){
        var planet=m.getPlanetEntity();
        if(planet==null)return STATION;
        String id=planet.getTypeId().toLowerCase(Locale.ROOT);
        if(m.hasCondition("extreme_heat")||id.contains("lava"))return 3;
        if(m.hasCondition("extreme_cold")||id.contains("frozen"))return 4;
        if(m.hasCondition("toxic_atmosphere"))return 5;
        if(m.hasCondition("water_surface")||id.contains("water"))return 7;
        if(id.contains("jungle")||m.hasCondition("jungle"))return 6;
        if(id.contains("desert")||m.hasCondition("hot"))return 1;
        if(m.hasCondition("no_atmosphere")||id.contains("barren"))return 2;
        return 0;
    }
    Invasion(MarketAPI m,InteractionDialogAPI dialog){
        this(m,dialog,new DropamarinePlugin.Landing(null));
    }
    Invasion(MarketAPI m,InteractionDialogAPI dialog,DropamarinePlugin.Landing plan){
        this(m,dialog,plan,null);
    }
    Invasion(MarketAPI m,InteractionDialogAPI dialog,DropamarinePlugin.Landing plan,MarketCMD.TempData raidData){
        this.plan=plan;
        this.raidData=raidData;
        targets=raidData==null?List.of():List.copyOf(raidData.objectives);
        this.dialog=dialog;market=m;old=m.getFaction();cargo=sector.getPlayerFleet().getCargo();
        ships=Dropship.assign(sector.getPlayerFleet());
        var planet=m.getPlanetEntity();
        String name=planet==null?m.getName():planet.getName();
        planetName=name==null||name.isBlank()?m.getName():name;
        var mem=m.getMemoryWithoutUpdate();
        String originalId=nex()?NexBridge.original(m):null;
        FactionAPI first=originalId==null?null:sector.getFaction(originalId);
        if(first==null&&mem.contains(PREFIX+"owner"))first=sector.getFaction(mem.getString(PREFIX+"owner"));
        original=first;
        if(raidData==null)for(MarketAPI other:sector.getEconomy().getMarketsCopy()){
            FactionAPI f=other.getFaction();
            if(f!=old&&!f.isNeutralFaction()&&!f.isPlayerFaction()&&!f.isHostileTo(sector.getPlayerFaction())
                    &&!other.isHidden()&&!recipients.contains(f))recipients.add(f);
        }
        recipients.sort(Comparator.comparing(FactionAPI::getDisplayName));
        List<Site> sites=new ArrayList<>();
        int military=0,production=0;
        for(Industry ind:m.getIndustries()){
            String id=ind.getId();
            if(ind.getSpec().hasTag("station")||ind.getSpec().hasTag("battlestation")||
                ind.getSpec().hasTag("starfortress")||ind.isBuilding())continue;
            int defense=switch(id){
                case "heavybatteries","highcommand" -> 3;
                case "grounddefenses","militarybase" -> 2;
                case "patrolhq" -> 1;
                default -> 0;
            };
            if(ind.isFunctional()){
                military+=switch(id){case "highcommand"->3;case "militarybase"->2;case "patrolhq"->1;default->0;};
                production+=switch(id){case "orbitalworks"->2;case "heavyindustry"->1;default->0;};
            }
            Site site=new Site(id,id.equals("population")?"Headquarters":ind.getCurrentName(),defense,!ind.isFunctional());
            if(id.equals("population"))sites.add(0,site);else sites.add(site);
        }
        if(sites.isEmpty()||!sites.get(0).id().equals("population"))sites.add(0,new Site("","Headquarters",0,false));
        Garrison roster=nex()?NexBridge.garrison(m,plan,originalId):Garrison.standalone(m);
        maximum=roster.troops(military,production);
        int[] troops=maximum.clone();
        // Nex's estimate already includes recent losses and recovery.
        if(!nex())for(int i=0;i<MAX;i++){
            String key=PREFIX+"loss"+i;
            if(mem.contains(key))troops[i]=Math.max(0,troops[i]-Math.round(mem.getInt(key)*Math.max(0,Math.min(1,mem.getExpire(key)/60f))));
        }
        int militia=maximum[0]==0?0:Math.round(roster.militia()*(troops[0]/(float)maximum[0]));
        battle=new Battle(new World(m.getName(),m.getSize(),m.getId().hashCode(),biome(m),m.getStabilityValue(),sites),
            cargo.getMarines()+plan.men(),(int)cargo.getCommodityQuantity(Commodities.HAND_WEAPONS)+plan.arms(),
            (int)cargo.getCommodityQuantity(Commodities.FOOD),troops,ships.size(),militia,roster.militiaStrength());
        battle.history.load(battle,old.getId(),mem.get(DefenseMemory.KEY));
        battle.command.configure(old.getId());
        battle.support.load(sector.getPlayerFleet(),m);
        if(raidData!=null){
            battle.raid=new Raid(battle.bases.size(),raidData.raidType==MarketCMD.RaidType.DISRUPT);
            for(var target:targets){
                String label=target.getNameOverride();
                if(label==null||label.isBlank())label=target.getName();
                if(label==null||label.isBlank())label=target.getId();
                battle.raid.add(raidSite(target.getSource()),label==null?"Raid objective":label);
            }
        }
        // Vanilla raid bonuses affect the deployment contest, never cargo or headcount.
        var fleet=sector.getPlayerFleet();
        int deployable=(int)Math.min(battle.men,battle.food*10L);
        float support=Math.min(deployable,Misc.getFleetwideTotalMod(fleet,Stats.FLEET_GROUND_SUPPORT,0));
        var operations=fleet.getStats().getDynamic().getMod(Stats.PLANETARY_OPERATIONS_MOD);
        battle.operationsBonus=Math.round(operations.computeEffective(deployable+support))-deployable;
        if(MarketCMD.getDefenderIncreaseRaw(m)>0)battle.preparedness=Math.round(MarketCMD.getDefenderIncreaseValue(m));
        battle.updateShare();
    }
    private int raidSite(Industry source){
        // A plugin without a local source is handled at HQ. Use the port for
        // off-map industries such as orbital stations when the colony has one.
        if(source==null)return 0;
        int port=0;
        for(int i=0;i<battle.bases.size();i++){
            String id=battle.bases.get(i).site.id();
            if(id.equals(source.getId()))return i;
            if(id.equals("spaceport")||id.equals("megaport"))port=i;
        }
        return port;
    }
    boolean shipsPresent(){
        var fleet=sector.getPlayerFleet().getFleetData().getMembersListCopy();
        for(var ship:ships)if(!fleet.contains(ship.member())||!Dropship.eligible(ship.member()))return false;
        return !ships.isEmpty();
    }
    boolean commitLanding(){
        if(market.getFaction()!=old)return false;
        if(raidData!=null)return market.getMemoryWithoutUpdate().get("$MarketCMD_temp")==raidData
            &&targets.equals(raidData.objectives)&&DropamarinePlugin.raidBlock(market)==null;
        if(plan.pending()!=null){
            // The native invasion already applied its hostility and reputation costs.
            if(!NexBridge.release(market,plan))return false;
            return cargo.getMarines()>=battle.men&&cargo.getCommodityQuantity(Commodities.HAND_WEAPONS)>=battle.guns;
        }
        if(nex()&&!NexBridge.allowed(market))return false;
        // Use the campaign's reputation pipeline so commissions and diplomacy see the attack.
        var impact=new CoreReputationPlugin.CustomRepImpact();
        impact.delta=-.01f*market.getSize();
        impact.ensureAtBest=RepLevel.HOSTILE;
        sector.adjustPlayerReputation(new CoreReputationPlugin.RepActionEnvelope(
            CoreReputationPlugin.RepActions.CUSTOM,impact),old.getId());
        Misc.increaseMarketHostileTimeout(market,MarketCMD.HOSTILE_ACTIONS_TIMEOUT_DAYS);
        if(nex())Misc.setFlagWithReason(market.getMemoryWithoutUpdate(),"$nex_recentlyInvaded",Factions.PLAYER,true,60f);
        return true;
    }
    boolean canLiberate(){return original!=null&&original!=old&&!original.isNeutralFaction()&&!original.isPlayerFaction();}
    static int cost(int[] losses,int[] price){
        int total=0;for(int i=0;i<MAX;i++)total+=losses[i]*price[i];return total;
    }
    void recordExperience(){
        // Cargo has already lost its casualties. Reconcile the vanilla marine pool once.
        var tracker=PlayerFleetPersonnelTracker.getInstance();
        tracker.update();
        Battle b=battle;
        int lost=personnel(b.loss[0]),survivors=b.landed-lost;
        if(survivors<=0||lost+personnel(b.loss[1])==0)return;
        // Match Nex's survivor cap. Failed landings earn only a fraction of the size bonus.
        float progress=b.state==WON?1f:personnel(b.loss[1])/(float)Math.max(1,b.defenders);
        float xp=Math.min(survivors*.5f,Math.scalb(3f,market.getSize())*progress+.15f*lost);
        if(xp<=0)return;
        var marines=tracker.getMarineData();
        var rank=marines.getRank();
        marines.addXP(xp);
        tracker.update();
        sector.getPlayerStats().addXP(Math.round(xp*1000));
        if(marines.getRank()!=rank)sector.getCampaignUI().addMessage("Marine experience increased to "+marines.getRank().name+".");
    }
    void settle(int action,int recipient){
        settle(action,recipient,0);
    }
    void settle(int action,int recipient,int priority){
        if(settled)return;
        settled=true;
        Battle b=battle;
        if(!b.started)return;
        if(b.state!=WON||action<0||action>=ACTION.length||market.getFaction()!=old||
                action==1&&(recipient<0||recipient>=recipients.size())||action==2&&!canLiberate())action=4;
        // Support fuel and supplies were spent at launch, before any recovered loot.
        cargo.removeMarines(cost(b.loss[0],MEN));
        cargo.removeCommodity(Commodities.HAND_WEAPONS,cost(b.loss[0],GUNS));
        cargo.removeCommodity(Commodities.FOOD,b.eaten);
        var mem=market.getMemoryWithoutUpdate();
        if(!nex())for(int i=0;i<MAX;i++){
            // Repeated landings without casualties must not restart recovery.
            if(b.loss[1][i]==0)continue;
            int casualties=maximum[i]-b.reserve[1][i];
            for(Unit u:b.units)if(u!=null&&u.team==1&&u.hp>0&&u.type==i)casualties--;
            if(casualties>0)mem.set(PREFIX+"loss"+i,casualties,60f);
        }
        // Tactical raids share cargo and local garrison losses with invasions.
        // Only the selected native raid plugins may change industries or grant rewards.
        if(raidData!=null){
            if(nex())NexBridge.settleGarrison(market,b,false);
            var recovered=new ArrayList<GroundRaidObjectivePlugin>();
            if(b.state==WON&&b.withdrawal.recovered>0)
                for(int i=0;i<targets.size();i++)if(b.raid.completed(i))recovered.add(targets.get(i));
            remember();
            RaidResolution.resolve(dialog,recovered,personnel(b.loss[0]));
            return;
        }
        if(!mem.contains(PREFIX+"owner"))mem.set(PREFIX+"owner",original==null?old.getId():original.getId());
        for(Base base:b.bases){
            Industry ind=market.getIndustry(base.site.id());
            if(ind!=null&&base.disruption()>0&&ind.canBeDisrupted())
                ind.setDisrupted(Math.max(ind.getDisruptedDays(),base.disruption()),true);
        }
        int unrest=1+(b.bases.get(0).damage>0?1:0)+(action==3?2:0);
        RecentUnrest.get(market).add(unrest,"Ground invasion");
        sector.getMemoryWithoutUpdate().set("$raid_cooldown",true,Global.getSettings().getFloat("raidCooldownDays"));
        FactionAPI to=switch(action){
            case 0 -> sector.getPlayerFaction();
            case 1 -> recipients.get(recipient);
            case 2 -> original;
            default -> null;
        };
        if(action==3)Plunder.apply(market,dialog,cargo,personnel(b.loss[0]),priority);
        else recordExperience();
        if(to!=null&&market.getFaction()==old){
            if(!nex())transfer(to);
            else if(!NexBridge.transfer(market,to)){
                action=4;
                sector.getCampaignUI().addMessage("Nexerelin could not transfer "+market.getName()+". Troops withdrawn.");
            }
        }
        if(nex()&&(market.getFaction()==old||market.getFaction()==to))
            NexBridge.settleGarrison(market,b,to!=null&&market.getFaction()==to);
        remember();
        sector.getCampaignUI().addMessage(market.getName()+" | "+ACTION[action]+" | Lost "+cost(b.loss[0],MEN)
            +" marines and "+cost(b.loss[0],GUNS)+" heavy armaments. Used "+b.eaten+" food, "+b.support.fuelUsed
            +" fuel and "+b.support.suppliesUsed+" supplies.");
    }
    private void remember(){
        var mem=market.getMemoryWithoutUpdate();
        if(market.getFaction()!=old){mem.unset(DefenseMemory.KEY);return;}
        String report=battle.history.record(battle,old.getId());
        if(report!=null)mem.set(DefenseMemory.KEY,report,60f);
    }
    void transfer(FactionAPI to){
        // A damaged station can have a separate base fleet while it repairs.
        var station=Misc.getStationFleet(market);
        var base=Misc.getStationBaseFleet(market);
        if(station!=null)station.setFaction(to.getId(),true);
        if(base!=null&&base!=station)base.setFaction(to.getId(),true);
        for(var sub:market.getSubmarketsCopy()){
            if(sub.getFaction()!=old||sub.getPlugin()!=null&&sub.getPlugin().isBlackMarket())continue;
            sub.setFaction(to);
        }
        var outgoing=market.getAdmin();
        boolean replace=to.isPlayerFaction()||outgoing!=null&&outgoing.getFaction()==old;
        // setAdmin removes the old administrator from the market and its comm
        // directory. Keep existing contacts and mission characters reachable.
        boolean resident=replace&&outgoing!=null&&!outgoing.isDefault()&&!outgoing.isPlayer()&&!outgoing.isAICore()
            &&market.getPeopleCopy().contains(outgoing);
        var entry=resident?market.getCommDirectory().getEntryForPerson(outgoing):null;
        boolean hidden=entry!=null&&entry.isHidden();
        market.setFactionId(to.getId());
        market.setPlayerOwned(to.isPlayerFaction());
        market.getPrimaryEntity().setFaction(to.getId());
        for(var token:market.getConnectedEntities())if(token.getFaction()==old)token.setFaction(to.getId());
        if(replace)market.setAdmin(to.isPlayerFaction()?sector.getPlayerPerson():null);
        if(resident&&!market.getPeopleCopy().contains(outgoing))market.addPerson(outgoing);
        if(entry!=null&&market.getCommDirectory().getEntryForPerson(outgoing)==null){
            market.getCommDirectory().addPerson(outgoing);
            market.getCommDirectory().getEntryForPerson(outgoing).setHidden(hidden);
        }
        if(to.isPlayerFaction()){
            for(String id:new String[]{Submarkets.GENERIC_MILITARY,Submarkets.SUBMARKET_BLACK,Submarkets.SUBMARKET_OPEN})
                if(market.hasSubmarket(id))market.removeSubmarket(id);
            for(String id:new String[]{Submarkets.SUBMARKET_STORAGE,Submarkets.LOCAL_RESOURCES})
                if(!market.hasSubmarket(id))market.addSubmarket(id);
            if(Misc.getStorage(market) instanceof StoragePlugin storage)storage.setPlayerPaidToUnlock(true);
        }
        var mem=market.getMemoryWithoutUpdate();
        mem.unset(MemFlags.MEMORY_KEY_PLAYER_HOSTILE_ACTIVITY_NEAR_MARKET);
        mem.set("$tradeMode","OPEN",0f);
        market.reapplyConditions();market.reapplyIndustries();
    }
}
