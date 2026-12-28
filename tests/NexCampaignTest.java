package dropamarine;

import exerelin.campaign.InvasionRound;
import exerelin.campaign.intel.groundbattle.*;
import com.fs.starfarer.api.campaign.*;
import java.util.*;
import static dropamarine.DropamarinePlugin.*;

/** Reproduce the military menu after Nexerelin has allocated the fleet to an attack. */
public class NexCampaignTest extends CampaignTest {
    // Only military options should gain a Dropamarine action.
    TacticalPanel menu(String nativeAction,boolean switching){
        Set<Object> options=new HashSet<>();
        List<String> warnings=new ArrayList<>();
        OptionPanelAPI panel=mock(OptionPanelAPI.class,(n,a)->switch(n){
            case "hasOption" -> options.contains(a[0]);
            case "addOption" -> {
                assert (switching?"Switch invasion to Dropamarine":"Invade Sandstone (Dropamarine)").equals(a[0]);
                assert options.add(a[1]);yield null;
            }
            case "setOptionText" -> {assert nativeAction.equals(a[1]);yield null;}
            case "addOptionConfirmation" -> {assert OPTION.equals(a[0]);warnings.add((String)a[1]);yield null;}
            default -> fail(n);
        });
        var target=mock(SectorEntityToken.class,(n,a)->market);
        List<TacticalPanel> panels=new ArrayList<>();
        current=mock(InteractionDialogAPI.class,(n,a)->switch(n){
            case "getInteractionTarget" -> target;
            case "getOptionPanel" -> panel;
            case "showCustomVisualDialog" -> {
                var dialog=(TacticalPanel.Window)a[2];
                panels.add((TacticalPanel)dialog.getCustomPanelPlugin());yield null;
            }
            case "dismiss","getTextPanel","getPlugin" -> null;
            default -> fail(n);
        });
        var hook=new LandingOption();
        for(String action:List.of("marketConsiderHostile","nex_mktInvadeConfirm")){
            options.clear();options.add(action);
            hook.advance(0);hook.advance(0);
            assert options.equals(Set.of(action)):"unexpected shortcut on "+action;
        }
        options.clear();options.addAll(List.of("mktBombard",nativeAction,"mktBack"));
        hook.advance(0);hook.advance(0);
        assert options.contains(OPTION)&&options.contains(nativeAction);
        if(switching||!hostile)assert warnings.size()==1&&warnings.get(0).contains(switching?"cancel":"hostile");
        else assert warnings.isEmpty();
        new com.fs.starfarer.api.impl.campaign.rulecmd.DropamarineLaunch()
            .execute("dm_launch",current,List.of(),Map.of());
        assert panels.size()==1&&panels.get(0).session.market==market;
        return panels.get(0);
    }
    void parity(){
        nexEnabled=true;
        setup();
        int[] old=new int[]{50,15,99,0,0};
        for(int i=0;i<old.length;i++){
            data.put(Invasion.PREFIX+"loss"+i,old[i]);
            expires.put(Invasion.PREFIX+"loss"+i,60f);
        }
        // Fresh landings use actual people, even when the campaign changes the number per heavy.
        GroundUnitDef.crew=3;
        GBUtils.full=new float[]{3200,1200,400};
        var force=new Invasion(market,null);
        var tracker=com.fs.starfarer.api.impl.PlayerFleetPersonnelTracker.getInstance();
        assert tracker.getDroppedOff().isEmpty();
        var stored=tracker.getDroppedOffAt("marines",planet,null,true);
        stored.data.num=40;stored.data.xp=12;
        var b=force.battle;
        assert b.defenders==5600&&b.militia==3200;
        assert b.men==marines&&b.guns==guns;
        assert Invasion.cost(b.reserve[1],Battle.GUNS)==400;
        b.reinforce();
        int active=0,local=0,tanks=0;
        for(var u:b.units)if(u!=null){
            active+=Battle.MEN[u.type];
            if(u.militia){
                local++;assert b.firePeriod(u)==Math.round(u.arm.period/.4f);
            }
            if(u.type==2)tanks++;
        }
        assert active+Battle.personnel(b.reserve[1])==5600;
        assert local>0&&tanks>0&&b.used[1]<=b.limit(1);
        assert GroundBattleIntel.ongoing==null&&GBUtils.writes==0;
        GroundUnitDef.crew=2;
        GBUtils.full=new float[]{500,200,60};
        var liberation=NexBridge.garrison(market,new Landing(null),"player");
        assert liberation.militia()==375&&liberation.marines()==320;

        // A damaged garrison takes further losses only once, counting the tank's three crew.
        GBUtils.damage=.5f;
        var landing=new Invasion(market,null);
        b=landing.battle;
        assert b.defenders==410&&b.militia==250;
        assert b.deploy(0,0,1)==1&&b.deploy(1,2,1)==1&&b.deploy(1,0,3)==3;
        b.hit(b.units[1],5000);
        for(var u:b.units)if(u!=null&&u.militia){b.hit(u,5000);break;}
        assert b.militiaLost==1;
        b.withdrawal.begin(b);RaidBattleTest.complete(b);
        assert b.state==Battle.RETREAT&&b.withdrawal.recovered+Battle.personnel(b.loss[0])==b.landed;
        landing.settle(4,0);landing.settle(4,0);
        assert GBUtils.writes==1&&Math.abs(GBUtils.damage-(.5f+4f/820))<.00001f;
        assert data.get(Invasion.PREFIX+"loss0").equals(50);
        var retry=new Invasion(market,null);
        assert retry.battle.defenders==407:retry.battle.defenders;
        retry.settle(4,0);
        assert GBUtils.writes==1;
        assert tracker.getDroppedOff().contains(stored)&&stored.data.xp==12&&stored.data.num==40;
        assert !mem.contains(GBConstants.MEMKEY_INVASION_FAIL_STREAK);
        var defeat=new Invasion(market,null);
        defeat.battle.deploy(0,0,1);
        defeat.battle.state=Battle.LOST;
        defeat.settle(4,0);defeat.settle(4,0);
        assert mem.getInt(GBConstants.MEMKEY_INVASION_FAIL_STREAK)==1;
        GBUtils.damage=0;GBUtils.writes=0;
        System.out.println("Garrison parity, reserve deployment, crew counts, defections and shared losses passed.");
    }
    void plunder(){
        nexEnabled=true;
        setup();
        temp.canRaid=temp.canBombard=true;
        TacticalPanel panel=menu("nex_mktInvade",false);
        panel.pos=PanelTest.frame();
        panel.change(2,2);
        panel.deploy();
        assert panel.b.started&&panel.armorSelected();
        panel.b.hit(panel.b.units[0],5000);
        panel.b.hit(panel.b.units[2],5000);
        panel.b.state=Battle.WON;panel.ended();panel.advance(1);
        PanelTest.click(panel,680,550);
        assert panel.action==3&&raidReports==0;
        for(int i=1;i<=3;i++){PanelTest.click(panel,600,508);assert panel.priority==i;}
        assert lootTransfers==0;
        PanelTest.click(panel,600,650);panel.finish();
        assert panel.done&&raidReports==1&&lootTransfers==1&&reportedRaid.marinesLost==3;
        assert reportedRaid.objectives.get(2).getMarinesAssigned()>5;
        assert marines==97&&guns==25+spoils.get("hand_weapons")&&food==6+spoils.get("food");
        assert GBUtils.damage>0&&GBUtils.damage<.75f&&GBUtils.writes==1;
        assert owner.equals("pirates")&&InvasionRound.transfers==0&&block(market).contains("cooldown");
        GBUtils.damage=0;GBUtils.writes=0;
        System.out.println("Nexerelin armor raid, priority selection, cooldown and one-time settlement passed.");
    }
    void runNex(){
        nexEnabled=true;
        setup();
        addNearbyScout();
        temp.canRaid=true;
        assert block(market).contains("orbital"):"Eochu Bres permits only a quick raid while the fortress is active";
        temp.canBombard=true;
        assert block(market)==null:"Donn's scout declines to engage";
        var donn=menu("nex_mktInvade",false);
        assert donn.planning&&!donn.b.started;
        assert donn.b.defenders==820&&donn.b.militia==500;
        donn.leave();
        assert !annex&&reputationHits==0;
        orbit.clear();
        InvasionRound.permitted=false;
        assert block(market).contains("protects");
        InvasionRound.permitted=true;
        hostile=false;
        var fresh=landing(market);
        assert fresh.reason()==null&&confirmation(market,fresh).contains("hostile");
        new Invasion(market,null,fresh).settle(4,0);
        assert !hostile&&reputationHits==0;
        var first=menu("nex_mktInvade",false);
        first.change(0,1);first.deploy();
        assert first.b.started&&hostile;
        assert reputationHits==1&&mem.getBoolean("$nex_recentlyInvaded");
        assert mem.getExpire(com.fs.starfarer.api.impl.campaign.ids.MemFlags.MEMORY_KEY_PLAYER_HOSTILE_ACTIVITY_NEAR_MARKET)==60f;
        first.exit(4);
        assert !annex&&reputationHits==1&&GBUtils.writes==0;

        // The vanilla raid cooldown blocks new attacks. Only a safe handoff
        // can reuse the cooldown for the invasion that reserved the units.
        temp.canRaid=false;
        assert block(market).contains("cooldown");
        marines=0;guns=0;food=9;
        GroundBattleIntel intel=new GroundBattleIntel();
        intel.market=market;
        intel.getSide(false).getUnits().addAll(List.of(new GroundUnit("militia",499,0),
            new GroundUnit("marine",201,0),new GroundUnit("heavy",118,59)));
        int estimates=GBUtils.estimates;
        GroundBattleIntel.ongoing=intel;
        GroundUnit unit=new GroundUnit();
        intel.getSide(true).getUnits().add(unit);
        intel.initiated=false;
        assert block(market).contains("Another force");
        intel.initiated=true;intel.attacker=null;
        assert block(market)!=null;
        intel.attacker=true;intel.deployed=true;
        assert block(market).contains("withdraw");
        intel.deployed=false;intel.turn=2;
        assert block(market)!=null;
        intel.turn=1;unit.player=false;
        assert block(market).contains("Allied");
        unit.player=true;
        intel.getSide(false).getLossesV2().put("marines",1);
        assert block(market)!=null;
        intel.getSide(false).getLossesV2().clear();
        temp.canBombard=false;
        assert block(market).contains("orbital");
        temp.canBombard=true;
        var plan=landing(market);
        assert plan.reason()==null&&plan.pending()==intel;
        assert confirmation(market,plan).contains("cancel");
        var preview=menu("nex_mktInvadeOpenIntel",true);
        assert preview.b.men==40&&preview.b.guns==12;
        assert preview.b.defenders==818&&preview.b.militia==499;
        assert Invasion.cost(preview.b.reserve[1],Battle.GUNS)==59&&GBUtils.estimates==estimates;
        preview.leave();
        assert GroundBattleIntel.ongoing==intel&&intel.cancellations==0&&marines==0&&guns==0;
        var p=menu("nex_mktInvadeOpenIntel",true);
        p.change(0,10);p.change(1,1);
        intel.deployed=true;p.deploy();
        assert !p.b.started&&intel.cancellations==0;
        intel.deployed=false;p.deploy();
        assert p.b.started&&GroundBattleIntel.ongoing==null&&intel.cancellations==1;
        assert GBUtils.damage==0&&GBUtils.estimates==estimates;
        assert marines==40&&guns==12;
        p.b.hit(p.b.units[10],2000);
        p.b.state=Battle.WON;
        mem.set(GBConstants.MEMKEY_INVASION_FAIL_STREAK,2);
        p.exit(0);p.finish();
        assert marines==40-Battle.MEN[1]&&guns==12-Battle.GUNS[1]&&food==9-p.b.eaten;
        assert annex&&owner.equals("player")&&planetOwner.equals(owner)&&InvasionRound.transfers==1;
        assert GBUtils.damage==.75f;
        assert !mem.contains(GBConstants.MEMKEY_INVASION_FAIL_STREAK);
        assert reputationHits==1&&"OPEN".equals(data.get("$tradeMode"));
        System.out.println("Nexerelin planning, safe handoff, deployment, losses and conquest passed.");
    }
    public static void main(String[] args){
        init();
        new NexCampaignTest().parity();
        new NexCampaignTest().plunder();
        new NexCampaignTest().runNex();
        GBUtils.full=new float[]{500,70,12};
        GBUtils.damage=0;
        new NexCampaignTest().assault();
        assert InvasionRound.transfers==2&&GBUtils.damage==.75f;
    }
}
