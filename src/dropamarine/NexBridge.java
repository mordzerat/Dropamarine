package dropamarine;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.PlayerFleetPersonnelTracker;
import com.fs.starfarer.api.impl.campaign.econ.RecentUnrest;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.Commodities;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.MarketCMD;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.Nex_MarketCMD;
import dropamarine.DropamarinePlugin.Landing;
import exerelin.campaign.AllianceManager;
import exerelin.campaign.InvasionRound;
import exerelin.campaign.PlayerFactionStore;
import exerelin.campaign.intel.groundbattle.GBConstants;
import exerelin.campaign.intel.groundbattle.GBUtils;
import exerelin.campaign.intel.groundbattle.GroundBattleIntel;
import exerelin.campaign.intel.groundbattle.GroundUnitDef;
import exerelin.utilities.NexUtilsMarket;

// Loaded only when Nexerelin is enabled. Never start a parallel Nex ground battle.
final class NexBridge {
    // Verifying the return type loads Nex_MarketCMD. Keep that dependency out
    // of the bridge until a player with Nex enabled selects auto-resolve.
    static final class Raid {
        static MarketCMD resolver(){return new Nex_MarketCMD();}
    }
    /** Nex scales raid unrest by force, assigned tokens and existing unrest.
     * Keep the live raid data instead of initializing a second Nex_MarketCMD. */
    static void raidUnrest(MarketAPI market,float force,int tokens){
        int size=market.getSize();
        if(force<Math.min(Math.scalb(10f,size),Math.pow(10,size-1)))return;
        int penalty=(tokens>=8?3:tokens>=6?2:tokens>=3?1:0)-RecentUnrest.getPenalty(market)/5;
        if(penalty>0)RecentUnrest.get(market).add(penalty,"Recently raided");
    }
    private static boolean unavailable;
    private static void disable(LinkageError error){
        unavailable=true;
        Global.getLogger(NexBridge.class).error("Incompatible Nexerelin API. Dropamarine invasions disabled.",error);
    }
    static boolean ongoing(MarketAPI m){
        if(unavailable)return true;
        try{
            return GroundBattleIntel.getOngoing(m)!=null;
        }catch(LinkageError error){
            disable(error);return true;
        }
    }
    static boolean allowed(MarketAPI m){
        if(unavailable)return false;
        try{
            return GroundBattleIntel.getOngoing(m)==null&&InvasionRound.canInvade(m.getPrimaryEntity());
        }catch(LinkageError error){
            disable(error);return false;
        }
    }
    /** Nex reserves cargo as soon as its invasion is opened, before anyone lands.
     * Preview those units without touching the campaign. Only a first deployment
     * can release them, through Nex's own cancellation and disband logic. */
    static Landing inspect(MarketAPI m){
        String incompatible="Nexerelin's ground battle API is unavailable. Check the mod versions.";
        if(unavailable)return new Landing(incompatible);
        try{
            if(!InvasionRound.canInvade(m.getPrimaryEntity()))
                return new Landing("Nexerelin protects this colony from invasion.");
            var battle=GroundBattleIntel.getOngoing(m);
            if(battle==null)return new Landing(null);
            if(!battle.isPlayerInitiated()||!Boolean.TRUE.equals(battle.isPlayerAttacker()))
                return new Landing("Another force is fighting here. Open the Nexerelin ground battle or wait for it to end.");
            if(battle.isNoTransfer()||m.getMemoryWithoutUpdate().getBoolean("$nex_gbNoAttackerDefeat"))
                return new Landing("Nexerelin requires this battle to be resolved in its ground battle screen.");
            if(battle.getTurnNum()!=1||battle.hasAnyDeployedUnits(true)||
                    !battle.getSide(true).getLossesV2().isEmpty()||!battle.getSide(false).getLossesV2().isEmpty())
                return new Landing("Your Nexerelin battle is underway. Finish it or withdraw in Open ground battle, then return here.");
            int men=0,arms=0;
            for(var unit:battle.getSide(true).getUnits()){
                if(!unit.isPlayer())
                    return new Landing("Allied troops have joined. Resolve this attack in Open ground battle.");
                men+=unit.getMarines();
                arms+=unit.getEquipmentMap().getOrDefault(Commodities.HAND_WEAPONS,0);
            }
            return new Landing(null,battle,men,arms);
        }catch(LinkageError error){
            disable(error);return new Landing(incompatible);
        }
    }
    static Garrison garrison(MarketAPI m,Landing plan,String original){
        var militia=GroundUnitDef.getUnitDef(GroundUnitDef.MILITIA);
        var marine=GroundUnitDef.getUnitDef(GroundUnitDef.MARINE);
        float strength=militia.strength/marine.strength;
        if(plan.pending() instanceof GroundBattleIntel battle){
            // Nex has already grouped the troops, rounded unit sizes and applied defections.
            int irregulars=0,regulars=0,arms=0;
            for(var unit:battle.getSide(false).getUnits()){
                if(GroundUnitDef.MILITIA.equals(unit.getUnitDef().id))irregulars+=unit.getPersonnelCount();
                else regulars+=unit.getPersonnelCount();
                arms+=unit.getEquipmentMap().getOrDefault(Commodities.HAND_WEAPONS,0);
            }
            return new Garrison(irregulars,regulars,arms,strength);
        }
        // Use the same preview as the native invasion dialog. Starting it would reserve cargo.
        var tracker=PlayerFleetPersonnelTracker.getInstance();
        var planet=m.getPrimaryEntity();
        var existing=tracker.getDroppedOffAt(Commodities.MARINES,planet,null,false);
        var preview=Nex_MarketCMD.prepIntel(m);
        // Nex allocates a personnel record in its preview constructor. Discard only
        // an empty one we just created, preserving any real stored marines and XP.
        if(existing==null){
            var created=tracker.getDroppedOffAt(Commodities.MARINES,planet,null,false);
            if(created!=null&&created.data.num==0&&created.data.xp==0)tracker.getDroppedOff().remove(created);
        }
        float[] counts=GBUtils.estimateDefenderCounts(preview,true);
        float local=counts[0];
        if(original!=null&&AllianceManager.areFactionsAllied(preview.getSide(true).getFaction().getId(),original))
            local*=1-GBConstants.LIBERATION_REBEL_MULT;
        var heavy=GroundUnitDef.getUnitDef(GroundUnitDef.HEAVY);
        int crews=Math.round(counts[2]);
        return new Garrison(Math.round(local)*militia.personnel.mult,
            Math.round(counts[1])*marine.personnel.mult+crews*heavy.personnel.mult,
            crews*heavy.equipment.mult,strength);
    }
    static void settleGarrison(MarketAPI m,Battle battle,boolean conquered){
        int start=battle.defenders,lost=Battle.personnel(battle.loss[1]);
        if(conquered){
            // Nex gives the incoming owner a quarter-strength garrison.
            GBUtils.setGarrisonDamageMemory(m,.75f);
            m.getMemoryWithoutUpdate().unset(GBConstants.MEMKEY_INVASION_FAIL_STREAK);
        }else if(start>0&&lost>0){
            float damage=GBUtils.getGarrisonDamageMemory(m);
            GBUtils.setGarrisonDamageMemory(m,Math.min(1,damage+(1-damage)*lost/start));
        }
        if(battle.raid==null&&battle.state==Battle.LOST)
            NexUtilsMarket.incrementInvasionFailStreak(m,PlayerFactionStore.getPlayerFaction(),true);
    }
    static boolean release(MarketAPI m,Landing expected){
        try{
            var now=inspect(m);
            if(now.reason()!=null||expected.pending()==null||!expected.equals(now))return false;
            var battle=(GroundBattleIntel)expected.pending();
            // Ending an untouched battle can recalculate damage from rounded unit sizes.
            float damage=GBUtils.getGarrisonDamageMemory(m);
            if(!battle.checkForAttackerDefeat(false))return false;
            if(GBUtils.getGarrisonDamageMemory(m)!=damage)GBUtils.setGarrisonDamageMemory(m,damage);
            return allowed(m);
        }catch(LinkageError error){
            disable(error);return false;
        }
    }
    static String original(MarketAPI m){
        if(unavailable)return null;
        try{
            return NexUtilsMarket.getOriginalOwner(m);
        }catch(LinkageError error){
            disable(error);return null;
        }
    }
    static boolean transfer(MarketAPI m,FactionAPI to){
        if(!allowed(m))return false;
        try{
            InvasionRound.conquerMarket(m,to,true);
        }catch(LinkageError error){
            // Nex may have begun changing campaign state. Never repeat the
            // transfer through the standalone ownership path.
            disable(error);return false;
        }
        if(m.getFaction()!=to)return false;
        // Match the post-conquest cleanup in Nex's GroundBattleIntel.
        var mem=m.getMemoryWithoutUpdate();
        mem.unset(MemFlags.MEMORY_KEY_PLAYER_HOSTILE_ACTIVITY_NEAR_MARKET);
        mem.set("$tradeMode","OPEN",0f);
        return true;
    }
}
