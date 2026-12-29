package dropamarine;

import java.lang.reflect.Proxy;
import java.util.*;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.campaign.econ.Industry;
import com.fs.starfarer.api.campaign.listeners.*;
import com.fs.starfarer.api.campaign.rules.*;
import com.fs.starfarer.api.impl.PlayerFleetPersonnelTracker;
import com.fs.starfarer.api.impl.campaign.graid.*;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.MarketCMD;
import com.fs.starfarer.api.loading.IndustrySpecAPI;
import com.fs.starfarer.api.util.Misc;
import exerelin.campaign.intel.groundbattle.GBUtils;
import org.lwjgl.input.Keyboard;
import static dropamarine.Battle.*;

/** Drive the tactical panel through landing, partial success, evacuation and settlement. */
public class RaidCampaignTest extends RaidResolutionTest {
    int postRaid,shown,initialMarines;
    // Run the game's actual continuation and listener dispatch. Stand in for the
    // campaign rules database and the screen where the player picks up cargo.
    void continueRaid(GroundRaidObjectivePlugin chosen,boolean sabotage){
        var sector=Global.getSector();
        var hostileAct=mock(ColonyPlayerHostileActListener.class,(n,a)->{
            assert n.equals(sabotage?"reportRaidToDisruptFinished":"reportRaidForValuablesFinishedBeforeCargoShown");
            assert a[0]==current&&a[1]==market&&a[2]==temp&&a[3]==(sabotage?chosen.getSource():loot);
            assert objectiveReports==1&&raidReports++==0;
            return null;
        });
        raidListeners.set(0,mock(GroundRaidObjectivesListener.class,(n,a)->{
            assert n.equals("reportRaidObjectivesAchieved")&&a[1]==current;
            var result=(GroundRaidObjectivesListener.RaidResultData)a[0];
            assert result.market==market&&result.objectives.equals(List.of(chosen));
            assert result.marinesLost==initialMarines-marines&&result.xpGained==playerXP;
            assert result.marinesTokens==(stationMarket?4:6);
            assert result.marinesTokensInReserve==result.marinesTokens-chosen.getMarinesAssigned();
            objectiveReports++;
            return null;
        }));
        var memory=Map.of("local",mem);
        var rule=mock(RuleAPI.class,(n,a)->switch(n){
            case "getOptions","getScriptCopy" -> List.of();
            case "getId" -> "marketHostileRaidPostRaidDefault";
            case "pickText" -> null;
            case "runScript" -> {
                assert raidReports==1;
                postRaid++;
                new MarketCMD().execute("marketHostileRaidPostRaidDefault",current,
                    Misc.tokenize("addContinueToRaidResultOption"),memory);
                yield null;
            }
            default -> fail(n);
        });
        Global.setSector((SectorAPI)Proxy.newProxyInstance(getClass().getClassLoader(),new Class<?>[]{SectorAPI.class},
            (p,m,a)->switch(m.getName()){
                case "getRules" -> mock(RulesAPI.class,(k,b)->{
                    assert k.equals("getBestMatching")&&b[1].equals("PostGroundRaid");
                    return rule;
                });
                case "getListenerManager" -> mock(ListenerManagerAPI.class,(k,b)->{
                    assert k.equals("getListeners");
                    if(b[0]==ColonyPlayerHostileActListener.class)return List.of(hostileAct);
                    assert b[0]==GroundRaidObjectivesListener.class;
                    return raidListeners;
                });
                default -> m.invoke(sector,a);
            }));
        var previous=current;
        current=(InteractionDialogAPI)Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[]{InteractionDialogAPI.class},(p,m,a)->m.getName().equals("getVisualPanel")?
                mock(VisualPanelAPI.class,(k,b)->{
                    assert k.equals("showLoot")&&b[1]==loot&&postRaid==1;
                    shown++;
                    return null;
                }):m.invoke(previous,a));
        int before=marines;
        new MarketCMD().execute("marketHostileRaidConfirmContSel",current,Misc.tokenize("raidConfirmContinue"),memory);
        assert postRaid==1&&options.equals(List.of(MarketCMD.RAID_RESULT));
        assert marines==before&&PlayerFleetPersonnelTracker.getInstance().getMarineData().num==before;
        if(!sabotage){
            new MarketCMD().execute("marketHostileRaidResultSel",current,Misc.tokenize("raidResult"),memory);
            assert shown==1&&lootTransfers==0;
        }
    }
    Industry facility(String id){
        return mock(Industry.class,(n,a)->switch(n){
            case "getId","getCurrentName" -> id;
            case "getSpec" -> mock(IndustrySpecAPI.class,(k,b)->switch(k){
                case "hasTag" -> id.equals("orbitalstation")&&b[0].equals("station");
                case "getDisruptDanger" -> MarketCMD.RaidDangerLevel.LOW;
                default -> fail(k);
            });
            case "isBuilding","isHidden","isImproved","isDisrupted" -> false;
            case "getSupply","getDemand" -> new com.fs.starfarer.api.campaign.econ.MutableCommodityQuantity((String)a[0]);
            case "adjustCommodityDangerLevel" -> a[1];
            case "getAICoreId" -> null;
            case "getVisibleInstalledItems" -> List.of();
            case "isFunctional","canBeDisrupted" -> true;
            case "getDisruptedDays" -> days;
            case "setDisrupted" -> {disruptions++;days=(float)a[0];yield null;}
            default -> fail(n);
        });
    }
    enum Scenario { PORT, SABOTAGE, ABORT, HQ, STATION }
    void run(boolean nex,Scenario scenario){
        boolean hq=scenario==Scenario.HQ,sabotage=scenario==Scenario.SABOTAGE,abort=scenario==Scenario.ABORT;
        nexEnabled=nex;
        stationMarket=scenario==Scenario.STATION;
        initialMarines=marines=stationMarket?271:200;guns=200;food=50;supplies=10;
        prepare(!hq);
        if(abort){
            var transport=new DropshipTest.Ship("1","Valkyrie");
            transport.mod=com.fs.starfarer.api.impl.campaign.ids.HullMods.GROUND_SUPPORT;
            ships.set(0,transport.member);
        }
        if(!abort){
            var cruiser=new DropshipTest.Ship("Eagle","Eagle");
            cruiser.size=com.fs.starfarer.api.combat.ShipAPI.HullSize.CRUISER;
            ships.set(0,cruiser.member);
        }
        temp.canRaid=true;temp.canBombard=sabotage;
        var port=facility("spaceport");
        int site=hq?0:stationMarket?3:1;
        if(stationMarket){
            temp.raidMult=.36f;temp.attackerStr=306;
            facilities=List.of(pop,port,facility("heavyindustry"),facility("militarybase"),facility("orbitalstation"),
                facility("shipbreaking"),facility("frontier"),facility("vice"),facility("biosphere"));
        }else if(!hq)facilities=List.of(pop,port);
        // A depleted garrison is still able to shoot back during extraction.
        int defenders=hq?110:100;
        GBUtils.full=new float[]{defenders,0,0};GBUtils.damage=0;
        int[] previousLosses=Garrison.standalone(market).troops(stationMarket?2:0,stationMarket?1:0);
        previousLosses[0]-=defenders;
        if(!nex)for(int k=0;k<MAX;k++)mem.set(Invasion.PREFIX+"loss"+k,previousLosses[k],60f);
        GroundRaidObjectivePlugin chosen;
        if(sabotage){
            temp.raidType=MarketCMD.RaidType.DISRUPT;
            chosen=new DisruptIndustryRaidObjectivePluginImpl(market,port);
        }else{
            var goods=new CommodityGroundRaidObjectivePluginImpl(market,stationMarket?"fuel":"supplies");
            goods.setSource(facilities.get(site));
            chosen=goods;
        }
        chosen.setMarinesAssigned(stationMarket?4:3);
        var missed=mock(GroundRaidObjectivePlugin.class,(n,a)->switch(n){
            case "getNameOverride" -> "Target at HQ";
            case "getSource" -> pop;
            case "getMarinesAssigned" -> 2;
            case "getMarinesRequired" -> 1;
            default -> fail(n);
        });
        temp.objectives=hq||stationMarket?List.of(chosen):List.of(chosen,missed);
        assert DropamarinePlugin.raidBlock(market)==null:DropamarinePlugin.raidBlock(market);
        var p=launch();
        assert marines==initialMarines;
        p.pos=PanelTest.frame();
        Battle b=p.b;
        if(stationMarket)assert b.bases.size()==8&&b.bases.get(site).site.id().equals("militarybase");
        assert b.raid.site(0)==site&&(hq||stationMarket||b.raid.site(1)==0)&&b.raid.sabotage==sabotage;
        assert b.defenders==defenders:b.defenders;
        if(hq){p.change(1,95);p.change(2,5);}
        else if(sabotage){p.change(2,10);p.change(1,20);}
        else{p.change(0,32);p.change(1,12);p.change(2,2);}
        p.deploy();
        assert b.started&&reputationHits==0;
        if(!abort){
            // The campaign allows quick raids through a blockade, including
            // raids on independent station markets. Only sabotage has clearance here.
            assert b.support.source(FleetSupport.Task.FIRE,b.tick)!=null;
            String denied=b.support.call(b,FleetSupport.Task.FIRE,PAD,b.padY(1),0);
            assert (denied==null)==sabotage;
            assert fuelDebits==0&&b.support.missions.size()==(sabotage?1:0);
        }
        assert b.active[1]==defenders&&b.command.squads.stream().anyMatch(s->s.team==1
            &&s.site==b.bases.get(site)&&s.post!=null&&s.members.stream().allMatch(u->u.garrison==s.post));
        p.fast=true;p.paused=false;
        if(abort){
            int arrived=b.landed,last=b.seq;
            assert b.support.call(b,FleetSupport.Task.DROP,21,b.padY(1),0)==null;
            while(b.tick<FleetSupport.Task.DROP.delay&&b.state==RUNNING)p.advance(.1f);
            assert b.landed==arrived+8;
            Unit marine=Arrays.stream(b.units).filter(u->u!=null&&u.team==0&&u.id>last).findFirst().orElseThrow();
            b.hit(marine,5000);
            assert b.loss[0][0]==1;
        }else{
            Base target=b.bases.get(site);
            if(hq)p.order(target.x,target.y,-1,false,true);
            p.order(target.x,target.y,-1,hq,sabotage);
            for(int i=0;i<800&&b.state==RUNNING&&!b.raid.secured(site);i++)p.advance(.1f);
            assert b.state==RUNNING&&b.raid.done()==1&&b.raid.secured(site):target.capture;
            if(!hq)assert b.bases.get(0).owner==1;
        }
        PanelTest.key(p,Keyboard.KEY_X);assert p.ask;
        PanelTest.click(p,332,655);assert p.extracting();
        PanelTest.key(p,Keyboard.KEY_R);assert !p.planning;
        for(int i=0;i<1500&&b.state==RUNNING;i++)p.advance(.1f);
        assert b.state==(abort?RETREAT:WON)&&b.withdrawal.recovered>0;
        assert b.withdrawal.recovered+personnel(b.loss[0])==b.landed;
        p.advance(1);PanelTest.click(p,550,575);assert p.done;
        p.finish();
        assert !annex&&owner.equals("pirates")&&planetOwner.equals(owner);
        if(!abort){
            var memory=new DefenseMemory();
            memory.load(b,owner,mem.get(DefenseMemory.KEY));
            assert memory.priority(b,b.bases.get(site))&&mem.getExpire(DefenseMemory.KEY)==60;
        }
        assert !data.containsKey(Invasion.PREFIX+"owner")&&!mem.contains("$nex_recentlyInvaded");
        assert marines==initialMarines-personnel(b.loss[0])&&guns==200-Invasion.cost(b.loss[0],GUNS)&&food==50-b.eaten;
        assert fuel==(sabotage?275:abort?294:300)&&fuelDebits==(sabotage||abort?1:0);
        assert supplyDebits==(abort?1:0)&&b.support.suppliesUsed==(abort?2:0);
        if(abort)assert supplies==8;
        if(hq)assert marines<200&&guns<200;
        assert temp.marinesLost==initialMarines-marines&&reputationHits==1&&mem.getExpire("$raid_cooldown")>0;
        assert options.equals(List.of(abort?MarketCMD.RAID_RESULT:MarketCMD.RAID_CONFIRM_CONTINUE));
        assert temp.objectives.equals(abort?List.of():List.of(chosen))&&lootTransfers==0;
        assert disruptions==(!abort&&sabotage?1:0)&&spoils.isEmpty()==(abort||sabotage);
        if(stationMarket)assert spoils.get("fuel")>0&&stocks.get("fuel").getModifiedValue()<4;
        if(!abort&&personnel(b.loss[1])>0){
            if(nex)assert GBUtils.damage>0;
            else assert mem.getInt(Invasion.PREFIX+"loss0")>previousLosses[0];
        }
        if(!abort)continueRaid(chosen,sabotage);
        System.out.printf("%s %s raid, %d/%d objectives, %d evacuated, %d lost, %d defenders killed.%n",
            nex?"Nex":"Vanilla",scenario,b.raid.done(),b.raid.total(),
            b.withdrawal.recovered,temp.marinesLost,personnel(b.loss[1]));
    }
    public static void main(String[] args){
        init();
        for(boolean nex:new boolean[]{false,true})for(Scenario s:Scenario.values())new RaidCampaignTest().run(nex,s);
    }
}
