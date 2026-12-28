package dropamarine;

import java.lang.reflect.Proxy;
import java.util.*;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.campaign.econ.Industry;
import com.fs.starfarer.api.impl.PlayerFleetPersonnelTracker;
import com.fs.starfarer.api.impl.campaign.CoreReputationPlugin.*;
import com.fs.starfarer.api.impl.campaign.graid.*;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.rulecmd.DropamarineLaunch;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.MarketCMD;
import com.fs.starfarer.api.loading.IndustrySpecAPI;
import com.fs.starfarer.api.util.Misc;

/** Native raid settlement, stopping at the option that hands control back to campaign rules. */
public class RaidResolutionTest extends CampaignTest {
    final List<Object> options=new ArrayList<>(List.of(MarketCMD.RAID_CONFIRM));
    int performed,disruptions;
    TacticalPanel preview;
    void prepare(boolean identified){
        setup();
        hostile=false;transponder=identified;
        temp.raidType=MarketCMD.RaidType.VALUABLE;
        temp.raidMult=.6f;temp.attackerStr=300;
        var sector=Global.getSector();
        Global.setSector((SectorAPI)Proxy.newProxyInstance(getClass().getClassLoader(),new Class<?>[]{SectorAPI.class},
            (p,m,a)->{
                if(!m.getName().equals("adjustPlayerReputation"))return m.invoke(sector,a);
                var envelope=(RepActionEnvelope)a[0];
                var impact=(CustomRepImpact)envelope.param;
                assert envelope.action==RepActions.CUSTOM&&a[1].equals(enemy.getId());
                assert impact.delta==-.01f*market.getSize()&&impact.ensureAtBest==(identified?RepLevel.HOSTILE:null);
                reputationHits++;return null;
            }));
        var target=mock(SectorEntityToken.class,(n,a)->switch(n){
            case "getMarket" -> market;
            case "getMemoryWithoutUpdate" -> mem;
            case "getFaction" -> enemy;
            default -> fail(n);
        });
        var panel=mock(OptionPanelAPI.class,(n,a)->switch(n){
            case "clearOptions" -> {options.clear();yield null;}
            case "addOption" -> {options.add(a[1]);yield null;}
            default -> fail(n);
        });
        var text=mock(TextPanelAPI.class,(n,a)->n.equals("addPara")?null:fail(n));
        current=mock(InteractionDialogAPI.class,(n,a)->switch(n){
            case "getInteractionTarget" -> target;
            case "getOptionPanel" -> panel;
            case "getTextPanel" -> text;
            case "getVisualPanel" -> mock(VisualPanelAPI.class,(k,b)->k.equals("showImagePortion")?null:fail(k));
            case "showCustomVisualDialog" -> {
                assert preview==null;
                preview=(TacticalPanel)((TacticalPanel.Window)a[2]).getCustomPanelPlugin();
                yield null;
            }
            default -> fail(n);
        });
        orbit.add(mock(CampaignFleetAPI.class,(n,a)->switch(n){
            case "getFaction" -> enemy;
            case "getMemoryWithoutUpdate" -> mem;
            default -> fail(n);
        }));
    }
    TacticalPanel launch(){
        var command=new DropamarineLaunch();
        assert command.execute("dm_raid",current,Misc.tokenize("handlesRaid"),Map.of());
        assert command.execute("dm_raid",current,Misc.tokenize("raid"),Map.of());
        assert preview.planning&&temp.raidLoot==null&&reputationHits==0;
        return preview;
    }
    // This test runs with no Nexerelin classes on the classpath.
    void stationChoice(boolean automatic){
        stationMarket=true;
        prepare(true);
        temp.canRaid=true;temp.canBombard=false;temp.raidMult=.36f;
        var fuel=new CommodityGroundRaidObjectivePluginImpl(market,"fuel"){
            @Override public boolean withContinueBeforeResult(){return true;}
        };
        fuel.setSource(pop);
        fuel.setMarinesAssigned(4);
        temp.objectives=List.of(fuel);
        if(!automatic){
            assert launch().b.world.station()&&marines==100;
            return;
        }
        assert new DropamarineLaunch().execute("dm_auto_raid",current,Misc.tokenize("autoRaid"),Map.of("local",mem));
        assert preview==null&&reputationHits==1&&spoils.get("fuel")>0&&marines==100-temp.marinesLost;
        assert options.equals(List.of(MarketCMD.RAID_CONFIRM_CONTINUE));
    }
    GroundRaidObjectivePlugin mission(boolean secured){
        return mock(GroundRaidObjectivePlugin.class,(n,a)->switch(n){
            case "getMarinesAssigned" -> 3;
            case "performRaid" -> {
                assert secured&&a[0]==loot&&a[3]==current.getTextPanel();
                performed++;yield 730;
            }
            default -> fail(n);
        });
    }
    void resolve(List<GroundRaidObjectivePlugin> completed){
        // Invasion has already removed three casualties before delegating to RaidResolution.
        marines-=3;
        RaidResolution.resolve(current,completed,3);
        assert data.get("$MarketCMD_temp")==temp&&temp.marinesLost==3;
        assert temp.objectives.equals(completed)&&!temp.secret;
        assert marines==97&&lootTransfers==0&&raidReports==0&&objectiveReports==0;
        assert !annex&&reputationHits==1&&mem.getExpire("$raid_cooldown")>0;
        assert mem.getExpire(MarketCMD.DEFENDER_INCREASE_KEY)>0;
        assert mem.getExpire(MemFlags.MEMORY_KEY_PLAYER_HOSTILE_ACTIVITY_NEAR_MARKET)==60f;
        assert mem.getBoolean(MemFlags.MEMORY_KEY_MAKE_HOSTILE_WHILE_TOFF);
        assert mem.getBoolean(MemFlags.RECENTLY_RAIDED)&&data.get(Misc.LAST_RAIDED_AT).equals(1234L);
        assert !mem.contains("$nex_recentlyInvaded");
        assert options.equals(List.of(completed.isEmpty()?MarketCMD.RAID_RESULT:MarketCMD.RAID_CONFIRM_CONTINUE));
        assert playerXP==temp.xpGained;
    }
    void raid(boolean partial){
        prepare(!partial);
        var quest=mission(true);
        var goods=new CommodityGroundRaidObjectivePluginImpl(market,"supplies");
        goods.setMarinesAssigned(3);
        temp.objectives=List.of(quest,goods);
        resolve(partial?List.of(quest):temp.objectives);
        assert temp.objectives.get(0)==quest&&performed==1&&temp.raidLoot==loot;
        assert unrest.getPenalty()==2;
        if(partial){
            assert playerXP==730&&spoils.isEmpty()&&stocks.isEmpty();
        }else{
            assert temp.objectives.get(1)==goods&&goods.getMarinesAssigned()==3;
            assert playerXP>730&&spoils.get("supplies")>0&&stocks.get("supplies").getModifiedValue()<4;
        }
        temp.objectives.clear(); // MarketCMD.clearTemp must be able to clear the result.
    }
    void failed(){
        prepare(false);
        temp.objectives=List.of(mission(false));
        temp.raidLoot=loot;temp.xpGained=99;
        resolve(List.of());
        assert performed==0&&temp.raidLoot==null&&playerXP==0;
        assert PlayerFleetPersonnelTracker.getInstance().getMarineData().num==marines;
    }
    void sabotage(){
        prepare(true);
        temp.raidType=MarketCMD.RaidType.DISRUPT;
        var target=mock(Industry.class,(n,a)->switch(n){
            case "getId","getCurrentName" -> "spaceport";
            case "getSpec" -> mock(IndustrySpecAPI.class,(k,b)->k.equals("getDisruptDanger")?MarketCMD.RaidDangerLevel.LOW:fail(k));
            case "getDisruptedDays" -> days;
            case "setDisrupted" -> {disruptions++;days=(float)a[0];yield null;}
            default -> fail(n);
        });
        var sabotage=new DisruptIndustryRaidObjectivePluginImpl(market,target);
        sabotage.setMarinesAssigned(3);
        temp.objectives=List.of(sabotage,mission(false));
        float before=days;
        resolve(List.of(sabotage));
        assert disruptions==1&&days>before&&days==before+sabotage.getAddedDisruptionDays();
        assert temp.raidType==MarketCMD.RaidType.DISRUPT&&temp.objectives.get(0)==sabotage;
        assert playerXP>0&&spoils.isEmpty();
    }
    void nexUnrest(float strength,int existing,int expected){
        prepare(true);
        temp.objectives=List.of(mission(true),mission(false));
        temp.attackerStr=strength;
        if(existing>0)unrest.add(existing,"Prior raid");
        resolve(List.of(temp.objectives.get(0)));
        assert unrest.getPenalty()==expected;
    }
    public static void main(String[] args){
        init();
        new RaidResolutionTest().stationChoice(false);
        new RaidResolutionTest().stationChoice(true);
        new RaidResolutionTest().raid(false);
        new RaidResolutionTest().raid(true);
        new RaidResolutionTest().failed();
        new RaidResolutionTest().sabotage();
        nexEnabled=true;
        new RaidResolutionTest().nexUnrest(159,0,0);
        new RaidResolutionTest().nexUnrest(160,0,2);
        new RaidResolutionTest().nexUnrest(160,5,6);
        nexEnabled=false;
        System.out.println("Native raid loot, mission identity, sabotage, incomplete extraction, alarm and return options passed.");
    }
}
