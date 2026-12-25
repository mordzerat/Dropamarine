package dropamarine;

import java.util.ArrayList;
import java.util.List;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.RepLevel;
import com.fs.starfarer.api.impl.PlayerFleetPersonnelTracker;
import com.fs.starfarer.api.impl.campaign.CoreReputationPlugin.CustomRepImpact;
import com.fs.starfarer.api.impl.campaign.CoreReputationPlugin.RepActionEnvelope;
import com.fs.starfarer.api.impl.campaign.CoreReputationPlugin.RepActions;
import com.fs.starfarer.api.impl.campaign.graid.GroundRaidObjectivePlugin;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.MarketCMD;
import com.fs.starfarer.api.util.Misc;

/** Return a fought tactical raid to the same campaign dialog and native result rules. */
final class RaidResolution extends MarketCMD {
    private RaidResolution(InteractionDialogAPI dialog){
        // MarketCMD.init retrieves the live $MarketCMD_temp, including NexTempData.
        super(dialog.getInteractionTarget());
        this.dialog=dialog;
        text=dialog.getTextPanel();
        options=dialog.getOptionPanel();
    }

    static void resolve(InteractionDialogAPI dialog,List<GroundRaidObjectivePlugin> completed,int losses){
        new RaidResolution(dialog).finish(completed,losses);
    }

    private void finish(List<GroundRaidObjectivePlugin> completed,int losses){
        // The committed force determines the alarm and unrest, even on a failed extraction.
        int assigned=temp.objectives.stream().mapToInt(GroundRaidObjectivePlugin::getMarinesAssigned).sum();
        temp.secret=false;
        temp.marinesLost=losses;
        temp.objectives=new ArrayList<>(completed);
        temp.xpGained=0;
        temp.raidLoot=null;
        temp.contText=null;
        Misc.increaseMarketHostileTimeout(market,HOSTILE_ACTIONS_TIMEOUT_DAYS);
        addMilitaryResponse();
        setRaidCooldown(getRaidCooldownMax());
        Misc.setFlagWithReason(market.getMemoryWithoutUpdate(),MemFlags.RECENTLY_RAIDED,Factions.PLAYER,true,30f);
        Misc.setRaidedTimestamp(market);
        applyDefenderIncreaseFromRaid(market);
        if(DropamarinePlugin.nex())NexBridge.raidUnrest(market,temp.attackerStr,assigned);
        else applyRaidStabiltyPenalty(market,"Recently raided",assigned*RE_PER_MARINE_TOKEN);

        // The tactical route is the regular raid, not the story-point covert option.
        if(!faction.isNeutralFaction()){
            var impact=new CustomRepImpact();
            impact.delta=-.01f*market.getSize();
            if(playerFleet.isTransponderOn()&&!faction.isHostileTo(Factions.PLAYER))
                impact.ensureAtBest=RepLevel.HOSTILE;
            Global.getSector().adjustPlayerReputation(
                new RepActionEnvelope(RepActions.CUSTOM,impact,null,text,true,true),faction.getId());
        }

        options.clearOptions();
        if(completed.isEmpty()){
            // No raid success listener will run. Reconcile the actual cargo losses here.
            PlayerFleetPersonnelTracker.getInstance().update();
            text.addPara("The raiding force secured no objectives.");
            options.addOption("Continue",RAID_RESULT);
            return;
        }
        // Keep the actual chosen plugins and their original marine allocations. This
        // handles industry disruption, mission actions and special items as well as cargo.
        temp.raidLoot=performRaid(getRandom(),temp.raidMult);
        market.reapplyIndustries();
        temp.raidLoot.sort();
        temp.raidLoot.updateSpaceUsed();
        if(temp.xpGained>0)Global.getSector().getPlayerStats().addXP(temp.xpGained,text);
        // The next rule executes raidConfirmContinue exactly once. It handles credits,
        // marine XP, objective listeners, PostGroundRaid and the spoils picker.
        options.addOption("Continue",RAID_CONFIRM_CONTINUE);
    }
}
