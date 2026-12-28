package dropamarine;

import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.Global;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import org.apache.log4j.Level;

/** Test missing and installed dependencies in separate JVMs. */
public class NexTest {
    private static Class<?> api(String name) throws ClassNotFoundException {
        return Class.forName("exerelin."+name,false,NexTest.class.getClassLoader());
    }
    public static void main(String[] args) throws ReflectiveOperationException {
        if(args.length>0&&args[0].equals("installed")){
            // Resolve the exact static descriptors without invoking campaign code.
            var lookup=MethodHandles.publicLookup();
            var battle=api("campaign.intel.groundbattle.GroundBattleIntel");
            var invasion=api("campaign.InvasionRound");
            var market=api("utilities.NexUtilsMarket");
            lookup.findStatic(battle,"getOngoing",MethodType.methodType(battle,MarketAPI.class));
            var side=api("campaign.intel.groundbattle.GroundBattleSide");
            var unit=api("campaign.intel.groundbattle.GroundUnit");
            var utils=api("campaign.intel.groundbattle.GBUtils");
            var def=api("campaign.intel.groundbattle.GroundUnitDef");
            var commodity=api("campaign.intel.groundbattle.GroundUnitDef$GroundUnitCommodity");
            var menu=Class.forName("com.fs.starfarer.api.impl.campaign.rulecmd.salvage.Nex_MarketCMD",false,NexTest.class.getClassLoader());
            assert com.fs.starfarer.api.impl.campaign.rulecmd.salvage.MarketCMD.class.isAssignableFrom(menu);
            lookup.findConstructor(menu,MethodType.methodType(void.class));
            lookup.findStatic(menu,"prepIntel",MethodType.methodType(battle,MarketAPI.class));
            lookup.findStatic(utils,"estimateDefenderCounts",MethodType.methodType(float[].class,battle,boolean.class));
            lookup.findStatic(utils,"getGarrisonDamageMemory",MethodType.methodType(float.class,MarketAPI.class));
            lookup.findStatic(utils,"setGarrisonDamageMemory",MethodType.methodType(void.class,MarketAPI.class,float.class));
            lookup.findStatic(def,"getUnitDef",MethodType.methodType(def,String.class));
            lookup.findGetter(def,"personnel",commodity);
            lookup.findGetter(def,"equipment",commodity);
            lookup.findGetter(def,"strength",float.class);
            lookup.findGetter(def,"id",String.class);
            lookup.findGetter(commodity,"mult",int.class);
            lookup.findStaticGetter(api("campaign.intel.groundbattle.GBConstants"),"LIBERATION_REBEL_MULT",float.class);
            lookup.findStatic(api("campaign.AllianceManager"),"areFactionsAllied",MethodType.methodType(boolean.class,String.class,String.class));
            lookup.findVirtual(unit,"getUnitDef",MethodType.methodType(def));
            lookup.findVirtual(unit,"getPersonnelCount",MethodType.methodType(int.class));
            lookup.findVirtual(side,"getFaction",MethodType.methodType(FactionAPI.class));
            lookup.findVirtual(battle,"isPlayerInitiated",MethodType.methodType(boolean.class));
            lookup.findVirtual(battle,"isPlayerAttacker",MethodType.methodType(Boolean.class));
            lookup.findVirtual(battle,"isNoTransfer",MethodType.methodType(boolean.class));
            lookup.findVirtual(battle,"getTurnNum",MethodType.methodType(int.class));
            lookup.findVirtual(battle,"hasAnyDeployedUnits",MethodType.methodType(boolean.class,boolean.class));
            lookup.findVirtual(battle,"checkForAttackerDefeat",MethodType.methodType(boolean.class,boolean.class));
            lookup.findVirtual(battle,"getSide",MethodType.methodType(side,boolean.class));
            lookup.findVirtual(side,"getUnits",MethodType.methodType(java.util.List.class));
            lookup.findVirtual(side,"getLossesV2",MethodType.methodType(java.util.Map.class));
            lookup.findVirtual(unit,"isPlayer",MethodType.methodType(boolean.class));
            lookup.findVirtual(unit,"getMarines",MethodType.methodType(int.class));
            lookup.findVirtual(unit,"getEquipmentMap",MethodType.methodType(java.util.Map.class));
            lookup.findStatic(invasion,"canInvade",MethodType.methodType(boolean.class,SectorEntityToken.class));
            lookup.findStatic(invasion,"conquerMarket",MethodType.methodType(void.class,MarketAPI.class,FactionAPI.class,boolean.class));
            lookup.findStatic(market,"getOriginalOwner",MethodType.methodType(String.class,MarketAPI.class));
            lookup.findStatic(market,"incrementInvasionFailStreak",MethodType.methodType(void.class,MarketAPI.class,FactionAPI.class,boolean.class));
            lookup.findStatic(api("campaign.PlayerFactionStore"),"getPlayerFaction",MethodType.methodType(FactionAPI.class));
            System.out.println("Installed Nexerelin invasion, ground battle and ownership APIs linked.");
            return;
        }
        Global.getLogger(NexBridge.class).setLevel(Level.OFF);
        MarketAPI market=CampaignTest.mock(MarketAPI.class,(name,values)->CampaignTest.fail(name));
        // Simulate an enabled dependency failing to link. No vanilla ownership
        // action may run in its place, including on subsequent attempts.
        assert !NexBridge.allowed(market);
        assert NexBridge.original(market)==null;
        assert !NexBridge.transfer(market,null);
        assert !NexBridge.allowed(market);
        System.out.println("Missing Nexerelin API safely disables conquest.");
    }
}
