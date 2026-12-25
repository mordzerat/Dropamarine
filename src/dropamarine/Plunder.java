package dropamarine;

import java.util.Map;
import java.util.Random;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.listeners.GroundRaidObjectivesListener.RaidResultData;
import com.fs.starfarer.api.campaign.listeners.ListenerUtil;
import com.fs.starfarer.api.impl.campaign.graid.CommodityGroundRaidObjectivePluginImpl;
import com.fs.starfarer.api.impl.campaign.ids.Commodities;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.MarketCMD;
import com.fs.starfarer.api.util.Misc;

/** Resolve just the spoils of a won assault. Combat, reputation and unrest have already been settled. */
final class Plunder {
    static final String[] PRIORITY={"Balanced","Supplies","Food","Heavy armaments"};
    private static final String[] GOODS={Commodities.SUPPLIES,Commodities.FOOD,Commodities.HAND_WEAPONS};

    static void apply(MarketAPI market,InteractionDialogAPI dialog,CargoAPI cargo,int casualties,int priority){
        var raid=new MarketCMD.TempData();
        raid.raidType=MarketCMD.RaidType.VALUABLE;
        raid.raidMult=1f;
        raid.marinesLost=casualties;
        raid.raidLoot=Global.getFactory().createCargo(true);
        // A victory earns one full raid budget. Allocate the priority share first,
        // then divide all remaining tokens among objectives that actually have stock.
        int tokens=MarketCMD.MAX_MARINE_TOKENS;
        for(int i=0;i<GOODS.length;i++){
            if(market.getCommodityData(GOODS[i]).getAvailable()<=0)continue;
            var target=new CommodityGroundRaidObjectivePluginImpl(market,GOODS[i]);
            if(target.getQuantity(1)<=0)continue;
            if(i+1==priority){
                target.setMarinesAssigned(tokens/2);
                tokens-=target.getMarinesAssigned();
            }
            raid.objectives.add(target);
        }
        var random=new Random();
        var text=dialog==null?null:dialog.getTextPanel();
        int remaining=raid.objectives.size();
        for(var target:raid.objectives){
            int share=(tokens+remaining-1)/remaining;
            target.setMarinesAssigned(target.getMarinesAssigned()+share);
            tokens-=share;remaining--;
            raid.xpGained+=target.performRaid(raid.raidLoot,random,1f,text);
        }
        market.reapplyIndustries();
        Misc.setFlagWithReason(market.getMemoryWithoutUpdate(),MemFlags.RECENTLY_RAIDED,Factions.PLAYER,true,30f);
        Misc.setRaidedTimestamp(market);
        MarketCMD.applyDefenderIncreaseFromRaid(market);
        raid.raidLoot.sort();
        raid.raidLoot.updateSpaceUsed();
        if(raid.xpGained>0)Global.getSector().getPlayerStats().addXP(raid.xpGained,text);
        // The personnel tracker reconciles marine experience from this event.
        // Cargo casualties were already removed once at invasion settlement.
        var result=new RaidResultData();
        result.market=market;
        result.entity=market.getPrimaryEntity();
        result.objectives=raid.objectives;
        result.type=raid.raidType;
        result.raidEffectiveness=raid.raidMult;
        result.xpGained=raid.xpGained;
        result.marinesTokens=MarketCMD.MAX_MARINE_TOKENS;
        result.marinesTokensInReserve=tokens;
        result.marinesLost=raid.marinesLost;
        var plugin=dialog==null?null:dialog.getPlugin();
        var memory=plugin==null?null:plugin.getMemoryMap();
        ListenerUtil.reportRaidObjectivesAchieved(result,dialog,memory==null?Map.of():memory);
        ListenerUtil.reportRaidForValuablesFinishedBeforeCargoShown(dialog,market,raid,raid.raidLoot);
        cargo.addAll(raid.raidLoot);
        Global.getSector().getCampaignUI().addMessage("Recovered "+(int)raid.raidLoot.getCommodityQuantity(GOODS[0])
            +" supplies, "+(int)raid.raidLoot.getCommodityQuantity(GOODS[1])+" food and "
            +(int)raid.raidLoot.getCommodityQuantity(GOODS[2])+" heavy armaments.");
    }
}
