package dropamarine;

import java.util.*;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.impl.campaign.graid.GroundRaidObjectivePlugin;
import com.fs.starfarer.api.impl.campaign.rulecmd.DropamarineLaunch;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.MarketCMD;
import exerelin.campaign.InvasionRound;
import exerelin.campaign.intel.groundbattle.GroundBattleIntel;
import static dropamarine.DropamarinePlugin.*;

/** The native picker owns the objective instances until the player commits a wave. */
public class RaidEntryTest extends CampaignTest {
    final Set<Object> options=new LinkedHashSet<>();
    final LandingOption hook=new LandingOption();
    final Set<Object> nativeChoices=Set.of(MarketCMD.RAID_CONFIRM,MarketCMD.RAID_CONFIRM_STORY,MarketCMD.RAID_NEVER_MIND);
    boolean disabled,warning;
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
            case "addOption" -> {
                assert a[1].equals(RAID_OPTION)&&options.add(a[1]):"duplicate or misplaced option";
                yield null;
            }
            case "setEnabled" -> {assert a[0].equals(RAID_OPTION);disabled=!(boolean)a[1];yield null;}
            case "addOptionConfirmation" -> {
                assert a[0].equals(RAID_OPTION)&&!warning&&a[1].toString().contains("transponder");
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
        disabled=warning=false;
        hook.advance(0);hook.advance(0);
        assert options.containsAll(nativeChoices)&&!options.contains(OPTION);
    }
    void check(boolean enabled){
        nexEnabled=enabled;
        setup();menu();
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
        temp.nonMarket=true;confirm();assert options.equals(nativeChoices);
        temp.nonMarket=false;
        list.clear();confirm();assert disabled&&!warning;
        list.add(chosen);
        if(enabled){
            InvasionRound.permitted=false; // A protected colony can still allow native raids.
            var battle=new GroundBattleIntel();
            GroundBattleIntel.ongoing=battle;
            confirm();
            assert disabled&&!warning&&battle.cancellations==0&&GroundBattleIntel.ongoing==battle;
            GroundBattleIntel.ongoing=null;
        }
        for(int count:new int[]{0,1}){
            assigned=count;confirm();assert disabled&&!warning;
        }
        assigned=2;
        temp.canRaid=false;assert raidBlock(market)!=null;temp.canRaid=true;
        expires.put("$raid_cooldown",.5f);assert raidBlock(market)!=null;expires.clear();
        food=0;assert raidBlock(market)!=null;food=7;
        marines=0;assert raidBlock(market)!=null;marines=100;
        var ship=ships.remove(0);assert raidBlock(market)!=null;ships.add(ship);
        hostile=true;confirm();assert !disabled&&!warning;hostile=false;
        transponder=false;confirm();assert options.contains(RAID_OPTION)&&!disabled&&!warning;
        transponder=true;confirm();assert !disabled&&warning&&raidBlock(market)==null;
        assert new DropamarineLaunch().execute("dm_raid",current,com.fs.starfarer.api.util.Misc.tokenize("raid"),Map.of());
        assert preview.planning&&!preview.b.started&&preview.b.raid!=null;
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
        new RaidEntryTest().check(false);
        new RaidEntryTest().check(true);
        System.out.println("Vanilla and Nex raid confirmation, quick raids, native selection identity and preview cancellation passed.");
    }
}
