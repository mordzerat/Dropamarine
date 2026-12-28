package dropamarine;

import java.util.*;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.impl.campaign.graid.GroundRaidObjectivePlugin;
import com.fs.starfarer.api.impl.campaign.rulecmd.DropamarineLaunch;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.MarketCMD;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.Nex_MarketCMD;
import com.fs.starfarer.api.util.Misc;
import exerelin.campaign.InvasionRound;
import exerelin.campaign.intel.groundbattle.GroundBattleIntel;
import static dropamarine.DropamarinePlugin.*;

/** The native picker owns the objective instances until the player commits a wave. */
public class RaidEntryTest extends CampaignTest {
    final Set<Object> options=new LinkedHashSet<>();
    final LandingOption hook=new LandingOption();
    final List<Object> nativeChoices=List.of(MarketCMD.RAID_CONFIRM,MarketCMD.RAID_CONFIRM_STORY,MarketCMD.RAID_NEVER_MIND);
    boolean disabled,warning,renamed;
    int assigned=2;
    TacticalPanel preview;

    GroundRaidObjectivePlugin objective(){
        return mock(GroundRaidObjectivePlugin.class,(n,a)->switch(n){
            case "getNameOverride" -> "Recover the shipment";
            case "getSource" -> pop;
            case "getMarinesAssigned" -> assigned;
            case "getMarinesRequired" -> 2;
            default -> fail(n);
        });
    }
    void menu(){
        var panel=mock(OptionPanelAPI.class,(n,a)->switch(n){
            case "hasOption" -> options.contains(a[0]);
            case "setOptionText" -> {
                assert !renamed&&a[0].equals("Launch raid (Dropamarine)")&&a[1].equals(MarketCMD.RAID_CONFIRM);
                renamed=true;yield null;
            }
            case "setTooltip" -> {assert a[0].equals(MarketCMD.RAID_CONFIRM);yield null;}
            case "addOption" -> {
                assert a[0].equals("Auto-resolve raid")&&a[1].equals(AUTO_RAID)&&options.add(a[1]):"duplicate or misplaced option";
                yield null;
            }
            case "setEnabled" -> {assert a[0].equals(MarketCMD.RAID_CONFIRM);disabled=!(boolean)a[1];yield null;}
            case "addOptionConfirmation" -> {
                assert a[0].equals(AUTO_RAID)&&!warning&&a[1].toString().contains("transponder");
                warning=true;yield null;
            }
            default -> fail(n);
        });
        var entity=mock(SectorEntityToken.class,(n,a)->n.equals("getMarket")?market:fail(n));
        current=mock(InteractionDialogAPI.class,(n,a)->switch(n){
            case "getInteractionTarget" -> entity;
            case "getOptionPanel" -> panel;
            case "showCustomVisualDialog" -> {
                assert preview==null;
                preview=(TacticalPanel)((TacticalPanel.Window)a[2]).getCustomPanelPlugin();
                yield null;
            }
            default -> fail(n);
        });
    }
    void confirm(){
        options.clear();options.addAll(nativeChoices);
        disabled=warning=renamed=false;
        hook.advance(0);hook.advance(0);
        assert List.copyOf(options).subList(0,3).equals(nativeChoices)&&!options.contains(OPTION);
        assert renamed==!temp.nonMarket&&options.contains(AUTO_RAID)==renamed;
        assert new DropamarineLaunch().execute("dm_raid",current,Misc.tokenize("handlesRaid"),Map.of())==renamed;
    }
    void check(boolean enabled,boolean station){
        stationMarket=station;
        nexEnabled=enabled;
        setup();menu();
        assert raidResolver().getClass()==(enabled?Nex_MarketCMD.class:MarketCMD.class);
        if(station)assert !colony(market)&&landing(market).reason()!=null;
        hostile=false;
        temp.canRaid=true;temp.canBombard=false;
        temp.raidType=enabled?MarketCMD.RaidType.DISRUPT:MarketCMD.RaidType.VALUABLE;
        temp.raidMult=.6f;
        var chosen=objective();
        temp.objectives.add(chosen);
        var list=temp.objectives;
        for(String id:List.of("marketConsiderHostile","mktRaid","mktRaidValuable","mktRaidDisrupt",
                MarketCMD.RAID_CONFIRM_CONTINUE,MarketCMD.RAID_RESULT)){
            options.clear();options.add(id);hook.advance(0);
            assert options.equals(Set.of(id));
        }
        temp.nonMarket=true;confirm();assert List.copyOf(options).equals(nativeChoices);
        temp.nonMarket=false;
        list.clear();confirm();assert disabled&&warning;
        list.add(chosen);
        if(enabled){
            InvasionRound.permitted=false; // A protected colony can still allow native raids.
            var battle=new GroundBattleIntel();
            GroundBattleIntel.ongoing=battle;
            confirm();
            assert disabled&&warning&&battle.cancellations==0&&GroundBattleIntel.ongoing==battle;
            GroundBattleIntel.ongoing=null;
        }
        for(int count:new int[]{0,1}){
            assigned=count;confirm();assert disabled&&warning;
        }
        assigned=2;
        temp.canRaid=false;assert raidBlock(market)!=null;temp.canRaid=true;
        expires.put("$raid_cooldown",.5f);assert raidBlock(market)!=null;expires.clear();
        food=0;assert raidBlock(market)!=null;food=7;
        marines=0;assert raidBlock(market)!=null;marines=100;
        var ship=ships.remove(0);assert raidBlock(market)!=null;ships.add(ship);
        hostile=true;confirm();assert !disabled&&!warning;hostile=false;
        transponder=false;confirm();assert options.contains(AUTO_RAID)&&!disabled&&!warning;
        transponder=true;confirm();assert !disabled&&warning&&raidBlock(market)==null;
        assert new DropamarineLaunch().execute("dm_raid",current,Misc.tokenize("raid"),Map.of());
        assert preview.planning&&!preview.b.started&&preview.b.raid!=null;
        assert preview.b.world.station()==station;
        assert preview.session.planetName.equals(station?orbital.getName():planet.getName());
        if(station)assert preview.b.features.stream().noneMatch(Battle.Feature::rocks);
        assert preview.b.raid.sabotage==(temp.raidType==MarketCMD.RaidType.DISRUPT);
        assert preview.b.raid.total()==1&&preview.b.raid.objectiveName(0).equals(chosen.getNameOverride());
        assert preview.session.market==market&&preview.session.plan.pending()==null;
        // Stale selections and a replaced native temp object must never launch the old plan.
        list.set(0,objective());assert !preview.session.commitLanding();list.set(0,chosen);
        data.put("$MarketCMD_temp",new MarketCMD.TempData());assert !preview.session.commitLanding();
        data.put("$MarketCMD_temp",temp);assert preview.session.commitLanding();
        preview.leave();
        assert preview.done&&!preview.b.started&&options.containsAll(nativeChoices);
        assert temp.objectives==list&&list.size()==1&&list.get(0)==chosen&&chosen.getMarinesAssigned()==2;
        assert temp.raidLoot==null&&raidReports==0&&reputationHits==0&&!hostile;
        assert marines==100&&guns==30&&food==7&&mem.getExpire("$raid_cooldown")==0;
        if(enabled)InvasionRound.permitted=true;
    }
    public static void main(String[] args){
        init();
        for(boolean nex:new boolean[]{false,true})for(boolean station:new boolean[]{false,true})
            new RaidEntryTest().check(nex,station);
        System.out.println("Vanilla and Nex planet and station quick raids, first option, native selection identity and preview cancellation passed.");
    }
}
