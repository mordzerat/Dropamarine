package dropamarine;

import com.fs.starfarer.api.*;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.campaign.econ.*;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.MarketCMD;

public final class DropamarinePlugin extends BaseModPlugin {
    static final String OPTION="dropamarine_land";
    static final String AUTO_RAID="dropamarine_auto_raid";
    // Keep Nexerelin types out of the standalone campaign classes.
    record Landing(String reason,Object pending,int men,int arms){
        Landing(String reason){this(reason,null,0,0);}
    }
    @Override public void onApplicationLoad(){
        Global.getLogger(DropamarinePlugin.class).info("Dropamarine loaded");
    }
    @Override public void onGameLoad(boolean newGame){
        Global.getSector().addTransientScript(new LandingOption());
    }
    static boolean nex(){return Global.getSettings().getModManager().isModEnabled("nexerelin");}
    private static boolean foreignMarket(MarketAPI m){
        return m!=null&&m.isInEconomy()&&!m.isPlanetConditionMarketOnly()&&!m.isHidden()&&m.getSize()>=3
            &&!m.isPlayerOwned()&&!m.getFaction().isPlayerFaction();
    }
    static boolean colony(MarketAPI m){
        return foreignMarket(m)&&m.getPlanetEntity()!=null&&!m.getPlanetEntity().isGasGiant();
    }
    private static boolean raidMarket(MarketAPI m){
        if(!foreignMarket(m))return false;
        // Independent station markets have no planet. A station attached to a
        // planetary market continues to use that market's surface and defenses.
        var planet=m.getPlanetEntity();
        return planet!=null?!planet.isGasGiant():m.getPrimaryEntity()!=null;
    }
    static String block(MarketAPI m){return landing(m).reason();}
    static Landing landing(MarketAPI m){
        if(!colony(m))return new Landing("No eligible colony.");
        var s=Global.getSector();
        boolean hasNex=nex();
        if(!hasNex&&!m.getFaction().isHostileTo(s.getPlayerFaction()))return new Landing("Hostile relations required.");
        if(!(m.getMemoryWithoutUpdate().get("$MarketCMD_temp") instanceof MarketCMD.TempData t))
            return new Landing("Open military options to assess the orbital defenses.");
        // MarketCMD and Nex_MarketCMD already evaluate operational stations and
        // fleets willing to fight. A nearby scout may be unable to oppose a landing.
        if(!t.canBombard)return new Landing("Defeat the orbital station or intercepting fleet first.");
        // Starting the Nex invasion itself sets the raid cooldown and clears canRaid.
        boolean cooldown=s.getMemoryWithoutUpdate().getExpire("$raid_cooldown")>0;
        if(hasNex&&!t.canRaid&&!cooldown)return new Landing("Resolve the remaining orbital defenses before landing.");
        Landing plan=hasNex?NexBridge.inspect(m):new Landing(null);
        if(plan.reason()!=null)return plan;
        if(cooldown&&plan.pending()==null)return new Landing("Wait for the raid cooldown.");
        String reason=fleetBlock(s.getPlayerFleet(),plan.men());
        return reason==null?plan:new Landing(reason);
    }
    private static String fleetBlock(CampaignFleetAPI fleet,int reserved){
        var cargo=fleet.getCargo();
        if(cargo.getMarines()+reserved<1)return "Bring marines in your fleet to land troops.";
        if(cargo.getCommodityQuantity("food")<1)return "Bring food in your fleet. Each unit feeds ten marines.";
        if(fleet.getFleetData().getMembersListCopy().stream().noneMatch(Dropship::eligible))
            return "Bring an active ship in your own fleet to land troops.";
        return null;
    }
    private static MarketCMD.TempData raidData(MarketAPI m){
        if(m==null||!(m.getMemoryWithoutUpdate().get("$MarketCMD_temp") instanceof MarketCMD.TempData t)
                ||t.nonMarket||t.raidType!=MarketCMD.RaidType.VALUABLE&&t.raidType!=MarketCMD.RaidType.DISRUPT)return null;
        return t;
    }
    static String raidBlock(MarketAPI m){
        return raidBlock(m,raidData(m));
    }
    public static boolean handlesRaid(InteractionDialogAPI dialog){
        if(dialog==null||dialog.getInteractionTarget()==null)return false;
        var m=dialog.getInteractionTarget().getMarket();
        return raidData(m)!=null&&raidMarket(m);
    }
    public static MarketCMD raidResolver(){
        return nex()?NexBridge.Raid.resolver():new MarketCMD();
    }
    private static String raidBlock(MarketAPI m,MarketCMD.TempData t){
        if(!raidMarket(m))return "No eligible raid target.";
        if(t==null||t.objectives==null||t.objectives.isEmpty())return "Select raid objectives first.";
        for(var target:t.objectives){
            if(target==null||target.getMarinesAssigned()<Math.max(1,target.getMarinesRequired()))
                return "Assign enough marines to each selected raid objective.";
        }
        var sector=Global.getSector();
        if(sector.getMemoryWithoutUpdate().getExpire("$raid_cooldown")>0)return "Wait for the raid cooldown.";
        // Quick raids can go ahead under a live station. Invasion eligibility does not apply.
        if(!t.canRaid)return "Enemy fleets are preventing a raid.";
        if(nex()&&NexBridge.ongoing(m))return "A Nexerelin ground battle is already underway here.";
        return fleetBlock(sector.getPlayerFleet(),0);
    }
    private static void offerRaid(OptionPanelAPI options,MarketAPI m){
        // Keep the native first slot and its hostility confirmation. Rebuilding
        // this list would lose the story-point delegate and the Escape shortcut.
        String reason=raidBlock(m);
        options.setOptionText("Launch raid (Dropamarine)",MarketCMD.RAID_CONFIRM);
        options.setTooltip(MarketCMD.RAID_CONFIRM,reason==null?
            "Command the landing, secure your selected objectives and extract.":reason);
        if(reason!=null)options.setEnabled(MarketCMD.RAID_CONFIRM,false);
        options.addOption("Auto-resolve raid",AUTO_RAID,"Use the standard raid outcome without a tactical battle.");
        if(!m.getFaction().isNeutralFaction()&&!m.getFaction().isHostileTo(Global.getSector().getPlayerFaction())
                &&Global.getSector().getPlayerFleet().isTransponderOn())
            options.addOptionConfirmation(AUTO_RAID,
                "Your transponder is on. Raiding "+m.getName()+" will start open hostilities. Auto-resolve the raid?",
                "Auto-resolve","Cancel");
    }
    static String confirmation(MarketAPI m,Landing plan){
        if(plan.pending()!=null)
            return "Deploying will cancel your uncommitted Nexerelin attack and return its troops to your fleet for this invasion. Backing out before deployment keeps the Nexerelin battle. Continue?";
        if(!m.getFaction().isHostileTo(Global.getSector().getPlayerFaction()))
            return "Landing troops on "+m.getName()+" will make its faction hostile. Plan the invasion?";
        return null;
    }
    static final class LandingOption implements EveryFrameScript {
        private final FleetReadout fleets=new FleetReadout();
        public boolean isDone(){return false;}
        public boolean runWhilePaused(){return true;}
        public void advance(float amount){
            var ui=Global.getSector().getCampaignUI();
            if(ui==null||!ui.isShowingDialog())return;
            var d=ui.getCurrentInteractionDialog();
            if(d instanceof com.fs.starfarer.api.ui.UIPanelAPI panel)fleets.update(panel);
            if(d==null||d.getInteractionTarget()==null)return;
            var o=d.getOptionPanel();
            if(o==null)return;
            // Both native target pickers store their selected plugins before offering Launch raid.
            if(o.hasOption(MarketCMD.RAID_CONFIRM)){
                if(!o.hasOption(AUTO_RAID)&&handlesRaid(d))offerRaid(o,d.getInteractionTarget().getMarket());
                return;
            }
            // Both vanilla and Nexerelin offer bombardment on the military options screen.
            if(!o.hasOption("mktBombard")||o.hasOption(OPTION))return;
            MarketAPI m=d.getInteractionTarget().getMarket();
            if(m==null||m.getPlanetEntity()==null||m.isPlayerOwned()||m.getFaction().isPlayerFaction())return;
            Landing plan=landing(m);
            String label=plan.pending()!=null?"Switch invasion to Dropamarine":
                nex()?"Invade "+m.getName()+" (Dropamarine)":"Launch ground invasion";
            if(o.hasOption("nex_mktInvade"))o.setOptionText("Invade "+m.getName()+" (Nexerelin)","nex_mktInvade");
            if(o.hasOption("nex_mktInvadeOpenIntel"))o.setOptionText("Open ground battle (Nexerelin)","nex_mktInvadeOpenIntel");
            o.addOption(label,OPTION,plan.reason()==null?"Deploy troops from your fleet. Losses are permanent.":plan.reason());
            if(plan.reason()!=null)o.setEnabled(OPTION,false);
            else{
                String warning=confirmation(m,plan);
                if(warning!=null)o.addOptionConfirmation(OPTION,warning,"Continue","Cancel");
            }
        }
    }
    public static void launch(InteractionDialogAPI d){
        var m=d.getInteractionTarget().getMarket();
        var plan=landing(m);
        if(plan.reason()!=null){d.getTextPanel().addPara(plan.reason());return;}
        show(d,new Invasion(m,d,plan));
    }
    public static void launchRaid(InteractionDialogAPI d){
        var m=d.getInteractionTarget().getMarket();
        var t=raidData(m);
        String reason=raidBlock(m,t);
        if(reason!=null){d.getTextPanel().addPara(reason);return;}
        show(d,new Invasion(m,d,new Landing(null),t));
    }
    private static void show(InteractionDialogAPI d,Invasion invasion){
        if(invasion.ships.isEmpty()){
            d.getTextPanel().addPara("No active fleet ship has a usable hull sprite for this landing.");
            return;
        }
        var settings=Global.getSettings();
        float scale=Math.min((settings.getScreenWidth()-64)/1200f,(settings.getScreenHeight()-64)/720f);
        TacticalPanel panel=new TacticalPanel(invasion);
        // showCustomDialog binds Space, Enter and Escape to its own buttons, which ended battles mid-fight.
        d.showCustomVisualDialog(1200*scale,720*scale,panel.new Window());
    }
}
