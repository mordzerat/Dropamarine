package dropamarine;

import com.fs.starfarer.api.*;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.campaign.econ.*;
import com.fs.starfarer.api.campaign.listeners.ColonyPlayerHostileActListener;
import com.fs.starfarer.api.campaign.listeners.GroundRaidObjectivesListener;
import com.fs.starfarer.api.campaign.listeners.ListenerManagerAPI;
import com.fs.starfarer.api.campaign.listeners.MarineLossesStatModifier;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.MutableStatWithTempMods;
import com.fs.starfarer.api.fleet.MutableFleetStatsAPI;
import com.fs.starfarer.api.impl.PlayerFleetPersonnelTracker;
import com.fs.starfarer.api.impl.campaign.CoreReputationPlugin;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import com.fs.starfarer.api.impl.campaign.econ.RecentUnrest;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.MarketCMD;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.loading.IndustrySpecAPI;
import java.util.*;
import java.lang.reflect.Proxy;
import java.util.function.BiFunction;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import org.lwjgl.input.Keyboard;

public class CampaignTest {
    static <T> T mock(Class<T> t,BiFunction<String,Object[],Object> handler){
        return t.cast(Proxy.newProxyInstance(t.getClassLoader(),new Class<?>[]{t},(p,m,a)->switch(m.getName()){
            case "hashCode" -> System.identityHashCode(p);
            case "equals" -> p==a[0];
            default -> handler.apply(m.getName(),a);
        }));
    }
    static Object fail(String method){throw new AssertionError(method);}
    int marines=100,guns=30,food=7,supplies;
    float fuel=300;
    int fuelDebits,supplyDebits;
    int availability=4;
    String owner="pirates",planetOwner="pirates";
    final Set<String> submarkets=new HashSet<>();
    final Map<Object,Float> expires=new HashMap<>();
    boolean annex,hostile=true,transponder=true;
    int reputationHits;
    float days=50;
    final Map<String,Object> data=new HashMap<>();
    final MarketCMD.TempData temp=new MarketCMD.TempData();
    final RecentUnrest unrest=new RecentUnrest();
    final FactionAPI player=mock(FactionAPI.class,(n,a)->switch(n){
        case "isPlayerFaction" -> true;
        case "getId" -> "player";
        default -> fail(n);
    });
    final FactionAPI enemy=mock(FactionAPI.class,(n,a)->switch(n){
        case "getCustomBoolean" -> true;
        case "isPlayerFaction","isNeutralFaction" -> false;
        case "getId" -> "pirates";
        case "isHostileTo" -> hostile;
        default -> fail(n);
    });
    final FactionAPI ally=mock(FactionAPI.class,(n,a)->switch(n){
        case "isPlayerFaction","isNeutralFaction","isHostileTo" -> false;
        case "getId","getDisplayName" -> "ally";
        default -> fail(n);
    });
    final List<MarketAPI> markets=new ArrayList<>();
    final MemoryAPI mem=mock(MemoryAPI.class,(n,a)->switch(n){
        case "get","getString","getInt" -> data.get(a[0]);
        case "getExpire" -> expires.getOrDefault(a[0],0f);
        case "contains" -> data.containsKey(a[0]);
        case "getBoolean" -> Boolean.TRUE.equals(data.get(a[0]));
        case "expire" -> {expires.put(a[0],(float)a[1]);yield null;}
        case "addRequired" -> null;
        case "unset" -> {data.remove(a[0]);expires.remove(a[0]);yield null;}
        case "set" -> {data.put((String)a[0],a[1]);if(a.length>2)expires.put(a[0],(float)a[2]);yield null;}
        default -> fail(n);
    });
    int raidReports,lootTransfers;
    MarketCMD.TempData reportedRaid;
    final Map<String,Integer> spoils=new HashMap<>();
    final CargoAPI loot=mock(CargoAPI.class,(n,a)->switch(n){
        case "getTotalCrew" -> 0;
        case "getFuel" -> spoils.getOrDefault("fuel",0).floatValue();
        case "getSpaceUsed" -> 0f;
        case "getCredits" -> new com.fs.starfarer.api.util.MutableValue();
        case "addCommodity" -> {spoils.merge((String)a[0],((Number)a[1]).intValue(),Integer::sum);yield null;}
        case "getCommodityQuantity" -> spoils.getOrDefault(a[0],0).floatValue();
        case "sort","updateSpaceUsed" -> null;
        case "isEmpty" -> spoils.isEmpty();
        default -> fail(n);
    });
    final CargoAPI cargo=mock(CargoAPI.class,(n,a)->switch(n){
        case "getMarines" -> marines;
        case "getSupplies" -> (float)supplies;
        case "removeSupplies" -> {
            float amount=((Number)a[0]).floatValue();
            assert amount>0&&amount<=supplies&&amount==(int)amount;
            supplies-=(int)amount;supplyDebits++;yield null;
        }
        case "getFuel" -> fuel;
        case "removeFuel" -> {
            float amount=((Number)a[0]).floatValue();
            assert amount>0&&amount<=fuel;
            fuel-=amount;fuelDebits++;yield null;
        }
        case "getCommodityQuantity" -> "fuel".equals(a[0])?fuel:(float)("food".equals(a[0])?food:guns);
        case "removeMarines" -> {marines-=(int)a[0];yield null;}
        case "addMarines" -> {marines+=(int)a[0];yield null;}
        case "addAll" -> {
            assert a[0]==loot&&raidReports==1;
            lootTransfers++;
            supplies+=spoils.getOrDefault("supplies",0);
            food+=spoils.getOrDefault("food",0);
            guns+=spoils.getOrDefault("hand_weapons",0);
            yield null;
        }
        case "addCommodity" -> {
            int amount=((Number)a[1]).intValue();
            if("food".equals(a[0]))food+=amount;
            else if("supplies".equals(a[0]))supplies+=amount;
            else guns+=amount;
            yield null;
        }
        case "removeCommodity" -> {
            int amount=((Number)a[1]).intValue();
            if("food".equals(a[0]))food-=amount;else guns-=amount;
            yield null;
        }
        default -> fail(n);
    });
    final List<CampaignFleetAPI> orbit=new ArrayList<>();
    final List<com.fs.starfarer.api.fleet.FleetMemberAPI> ships=new ArrayList<>();
    boolean stationMarket;
    final SectorEntityToken orbital=mock(SectorEntityToken.class,(n,a)->switch(n){
        case "getName" -> "Naeran Orbital Storage & Resupply";
        case "getMemoryWithoutUpdate" -> mem;
        case "getContainingLocation" -> mock(LocationAPI.class,(k,b)->orbit);
        case "getLocation" -> new org.lwjgl.util.vector.Vector2f();
        case "getRadius" -> 1f;
        default -> fail(n);
    });
    final PlanetAPI planet=mock(PlanetAPI.class,(n,a)->switch(n){
        case "getName" -> "Sandstone Prime";
        case "getMemoryWithoutUpdate" -> mem;
        case "getContainingLocation" -> mock(LocationAPI.class,(k,b)->orbit);
        case "getLocation" -> new org.lwjgl.util.vector.Vector2f();
        case "getRadius" -> 1f;
        case "getTypeId" -> "desert";
        case "isGasGiant" -> false;
        case "setFaction" -> {planetOwner=(String)a[0];yield null;}
        default -> fail(n);
    });
    final Industry pop=mock(Industry.class,(n,a)->switch(n){
        case "getId" -> "population";
        case "getSpec" -> mock(IndustrySpecAPI.class,(k,b)->false);
        case "isBuilding" -> false;
        case "isFunctional","canBeDisrupted" -> true;
        case "getSupply","getDemand" -> new MutableCommodityQuantity((String)a[0]);
        case "adjustCommodityDangerLevel" -> a[1];
        case "getDisruptedDays" -> days;
        case "setDisrupted" -> {days=(float)a[0];yield null;}
        default -> fail(n);
    });
    Industry installation(String id,boolean disrupted){
        return mock(Industry.class,(n,a)->switch(n){
            case "getId" -> id;
            case "isHidden","isBuilding","isImproved" -> false;
            case "isDisrupted" -> disrupted;
            case "getAICoreId" -> null;
            case "getVisibleInstalledItems" -> List.of();
            default -> fail(n);
        });
    }
    List<Industry> facilities=List.of(pop);
    // Let the game's commodity raid plugin calculate loot and temporary shortages.
    final Map<String,MutableStatWithTempMods> stocks=new HashMap<>();
    CommodityOnMarketAPI commodity(String id){
        return mock(CommodityOnMarketAPI.class,(n,a)->switch(n){
            case "getId" -> id;
            case "getMarket" -> market;
            case "getAvailable" -> availability;
            case "getMaxDemand","getMaxSupply" -> 4;
            case "getCommodity" -> mock(CommoditySpecAPI.class,(k,b)->switch(k){
                case "getBaseDanger" -> MarketCMD.RaidDangerLevel.LOW;
                case "getEconUnit","getBasePrice" -> 100f;
                case "getId","getName" -> id;
                default -> fail(k);
            });
            case "getAvailableStat" -> stocks.computeIfAbsent(id,k->new MutableStatWithTempMods(availability));
            case "getCombinedTradeModQuantity" -> 0f;
            case "getModValueForQuantity" -> (float)a[0]/100f;
            case "getTradeMod","getTradeModPlus","getTradeModMinus" -> new MutableStatWithTempMods(0);
            default -> fail(n);
        });
    }
    final MarketAPI market=mock(MarketAPI.class,(n,a)->switch(n){
        case "getContainingLocation" -> mock(LocationAPI.class,(k,b)->k.equals("getFleets")?orbit:fail(k));
        case "isInEconomy" -> true;
        case "hasCondition","isPlanetConditionMarketOnly","isHidden" -> false;
        case "hasSubmarket" -> submarkets.contains(a[0]);
        case "getSubmarket","getAdmin" -> null;
        case "addSubmarket" -> {submarkets.add((String)a[0]);yield null;}
        case "removeSubmarket" -> {submarkets.remove(a[0]);yield null;}
        case "getId" -> stationMarket?"naera_station_market":"Sandstone";
        case "getName" -> stationMarket?orbital.getName():"Sandstone";
        case "getPlanetEntity" -> stationMarket?null:planet;
        case "getPrimaryEntity" -> stationMarket?orbital:planet;
        case "getConnectedEntities" -> Set.of();
        case "getCondition" -> mock(MarketConditionAPI.class,(k,b)->unrest);
        case "getCommodityData" -> commodity((String)a[0]);
        case "getFaction" -> annex?player:enemy;
        case "getIndustries" -> facilities;
        case "getIndustry" -> pop;
        case "getMemoryWithoutUpdate" -> mem;
        case "getSize" -> stationMarket?6:4;
        case "getStabilityValue" -> 6f;
        case "getHazardValue" -> 1f;
        case "getSubmarketsCopy" -> List.of();
        case "isPlayerOwned" -> annex;
        case "setPlayerOwned" -> {annex=(boolean)a[0];yield null;}
        case "setFactionId" -> {owner=(String)a[0];yield null;}
        case "reapplyConditions","reapplyIndustries","setAdmin" -> null;
        default -> fail(n);
    });
    static boolean nexEnabled;
    InteractionDialogAPI current;
    void entry(){
        Set<Object> options=new LinkedHashSet<>(),disabled=new HashSet<>();
        Map<Object,String> labels=new HashMap<>();
        OptionPanelAPI panel=mock(OptionPanelAPI.class,(n,a)->switch(n){
            case "hasOption" -> options.contains(a[0]);
            case "addOption" -> {boolean added=options.add(a[1]);assert added:"duplicate option "+a[1];labels.put(a[1],(String)a[0]);yield null;}
            case "setOptionText" -> {labels.put(a[1],(String)a[0]);yield null;}
            case "setEnabled" -> {if(!(boolean)a[1])disabled.add(a[0]);yield null;}
            default -> fail(n);
        });
        SectorEntityToken target=mock(SectorEntityToken.class,(n,a)->market);
        List<Object> dialogs=new ArrayList<>();
        current=mock(InteractionDialogAPI.class,(n,a)->switch(n){
            case "getInteractionTarget" -> target;
            case "getOptionPanel" -> panel;
            case "showCustomVisualDialog" -> {dialogs.add(a[2]);yield null;}
            default -> fail(n);
        });
        var hook=new DropamarinePlugin.LandingOption();
        var launch=new com.fs.starfarer.api.impl.campaign.rulecmd.DropamarineLaunch();
        options.add("marketConsiderHostile");
        hook.advance(0);hook.advance(0);
        assert options.equals(Set.of("marketConsiderHostile")):"unexpected colony shortcut";
        options.clear();options.addAll(List.of("mktEngage","mktRaid","mktBombard","mktBack"));
        hook.advance(0);hook.advance(0);
        assert options.contains("dropamarine_land")&&disabled.isEmpty();
        launch.execute("dm_launch",current,List.of(),Map.of());
        assert dialogs.size()==1&&dialogs.get(0) instanceof TacticalPanel.Window;
        options.remove("dropamarine_land");options.add("nex_mktInvade");
        nexEnabled=true;temp.canRaid=false;
        hook.advance(0);
        assert options.contains("nex_mktInvade")&&disabled.contains("dropamarine_land");
        assert labels.get("nex_mktInvade").endsWith("(Nexerelin)");
        nexEnabled=false;current=null;
    }
    int objectiveReports;
    long playerXP,lastAward;
    final StatBonus operations=new StatBonus();
    final MutableStat casualtyMod=new MutableStat(1);
    final List<GroundRaidObjectivesListener> raidListeners=new ArrayList<>();
    void setup(){
        markets.add(market);
        ships.add(new DropshipTest.Ship("1","Valkyrie").member);
        Global.setFactory(mock(FactoryAPI.class,(n,a)->n.equals("createCargo")?loot:fail(n)));
        raidListeners.add(mock(GroundRaidObjectivesListener.class,(n,a)->{
            assert n.equals("reportRaidObjectivesAchieved")&&raidReports==0&&lootTransfers==0;
            var result=(GroundRaidObjectivesListener.RaidResultData)a[0];
            assert result.market==market&&result.entity==planet&&result.type==MarketCMD.RaidType.VALUABLE;
            assert result.marinesTokensInReserve==0&&result.xpGained>0&&lastAward==result.xpGained;
            assert result.marinesTokens==MarketCMD.MAX_MARINE_TOKENS&&result.objectives.size()==3;
            objectiveReports++;
            return null;
        }));
        var listener=mock(ColonyPlayerHostileActListener.class,(n,a)->{
            assert n.equals("reportRaidForValuablesFinishedBeforeCargoShown");
            assert a[0]==current&&a[1]==market&&a[3]==loot&&lootTransfers==0&&objectiveReports==1;
            var raid=(MarketCMD.TempData)a[2];
            reportedRaid=raid;
            assert raid.raidType==MarketCMD.RaidType.VALUABLE&&raid.raidLoot==loot;
            assert !spoils.isEmpty()&&raid.objectives.size()==3;
            assert raid.objectives.stream().mapToInt(o->o.getMarinesAssigned()).sum()==MarketCMD.MAX_MARINE_TOKENS;
            raidReports++;
            return null;
        });
        Global.setSector(mock(SectorAPI.class,(n,a)->switch(n){
            case "getClock" -> mock(CampaignClockAPI.class,(k,b)->k.equals("getTimestamp")?1234L:fail(k));
            case "getGenericPlugins" -> mock(GenericPluginManagerAPI.class,(k,b)->k.equals("addPlugin")?null:fail(k));
            case "getListenerManager" -> mock(ListenerManagerAPI.class,(k,b)->switch(k){
                case "addListener" -> {raidListeners.add((GroundRaidObjectivesListener)b[0]);yield null;}
                case "getListeners" -> b[0]==ColonyPlayerHostileActListener.class?List.of(listener):
                    b[0]==GroundRaidObjectivesListener.class?raidListeners:
                    b[0]==MarineLossesStatModifier.class?List.of():fail(k);
                default -> fail(k);
            });
            case "adjustPlayerReputation" -> {
                var envelope=(CoreReputationPlugin.RepActionEnvelope)a[0];
                var impact=(CoreReputationPlugin.CustomRepImpact)envelope.param;
                assert envelope.action==CoreReputationPlugin.RepActions.CUSTOM&&a[1].equals("pirates");
                assert impact.ensureAtBest==RepLevel.HOSTILE&&impact.delta==-.04f;
                reputationHits++;hostile=true;yield null;
            }
            case "getPlayerStats" -> mock(MutableCharacterStatsAPI.class,(k,b)->{
                assert k.equals("addXP");lastAward=(long)b[0];playerXP+=lastAward;return null;
            });
            case "getPlayerFaction" -> player;
            case "getMemoryWithoutUpdate" -> mem;
            case "getPlayerFleet" -> mock(CampaignFleetAPI.class,(k,b)->switch(k){
                case "isTransponderOn" -> transponder;
                case "getCargo" -> cargo;
                case "getStats" -> mock(MutableFleetStatsAPI.class,(key,v)->mock(DynamicStatsAPI.class,(method,params)->switch(method){
                    case "getMod" -> operations;
                    case "getStat" -> casualtyMod;
                    default -> fail(method);
                }));
                case "getFleetData" -> mock(FleetDataAPI.class,(key,values)->{
                    assert key.equals("getMembersListCopy");return List.copyOf(ships);
                });
                default -> fail(k);
            });
            case "getEconomy" -> mock(EconomyAPI.class,(k,b)->markets);
            case "getCampaignUI" -> mock(CampaignUIAPI.class,(k,b)->switch(k){
                case "isShowingDialog" -> current!=null;
                case "getCurrentInteractionDialog" -> current;
                default -> null;
            });
            case "getPlayerPerson" -> null;
            case "getFaction" -> "ally".equals(a[0])?ally:enemy;
            default -> fail(n);
        }));
        data.put("$MarketCMD_temp",temp);
        data.put("$raid_random",new Random(1));
        PlayerFleetPersonnelTracker.getInstance();
    }
    void addNearbyScout(){
        orbit.add(mock(CampaignFleetAPI.class,(n,a)->switch(n){
            case "getFaction" -> enemy;
            case "isStationMode" -> false;
            case "getLocation" -> new org.lwjgl.util.vector.Vector2f();
            case "getRadius" -> 1f;
            case "getFleetData" -> mock(FleetDataAPI.class,(k,b)->List.of(mock(com.fs.starfarer.api.fleet.FleetMemberAPI.class,(x,y)->false)));
            default -> fail(n);
        }));
    }
    // Full tactical simulation with a disposable campaign fixture. Nothing sets a
    // winner, teleports a unit, or edits a control point or casualty count.
    void assault(){
        marines=600;guns=800;food=100;
        setup();
        temp.canRaid=temp.canBombard=true;
        var launch=DropamarinePlugin.landing(market);
        assert launch.reason()==null;
        var p=new TacticalPanel(new Invasion(market,null,launch));
        p.pos=PanelTest.frame();
        Battle b=p.b;
        var hq=b.bases.get(0);
        int waves=0;
        for(int i=0;i<Battle.HZ*240&&b.state==Battle.RUNNING;i++){
            if(i==0||i%(10*Battle.HZ)==0&&b.capacity(0,0)>30){
                if(i==0)p.armor();else p.autofill();
                p.deploy();waves++;
                assert b.started;
                if(hq.hp>0)p.order(hq.x,hq.y,-1,false,true);
                p.order(hq.x,hq.y,-1,hq.hp>0,false);
            }
            b.step();
        }
        int men=Battle.personnel(b.loss[0]),gear=Invasion.cost(b.loss[0],Battle.GUNS);
        System.out.printf("%s simulation: %d defenders, %d waves, %ds, %d lost crew, %d lost armaments, %d defender losses%n",
            nexEnabled?"Nex":"Vanilla",b.defenders,waves,b.tick/Battle.HZ,men,gear,Battle.personnel(b.loss[1]));
        assert b.state==Battle.WON:b.state+" with "+b.active[0]+" vs "+b.active[1];
        p.ended();p.advance(1);
        PanelTest.click(p,305,545);PanelTest.click(p,600,650);p.finish();
        assert p.done&&annex&&owner.equals("player")&&owner.equals(planetOwner);
        assert marines==600-men&&guns==800-gear&&food==100-b.eaten&&reputationHits==1;
        assert PlayerFleetPersonnelTracker.getInstance().getMarineData().num==marines;
        assert mem.getExpire("$raid_cooldown")>0&&"OPEN".equals(data.get("$tradeMode"));
    }
    void run(){
        setup();
        var town=Garrison.standalone(market);
        assert town.militia()==594&&town.marines()==0&&town.arms()==0;
        availability=3;
        assert Garrison.standalone(market).militia()==475;
        availability=4;
        String military=com.fs.starfarer.api.impl.campaign.ids.MemFlags.MARKET_MILITARY;
        data.put(military,true);
        facilities=List.of(pop,installation("heavybatteries",false),installation("highcommand",false));
        var fortress=Garrison.standalone(market);
        assert fortress.militia()==1217&&fortress.marines()==470&&fortress.arms()==51:fortress;
        facilities=List.of(pop,installation("heavybatteries",true),installation("highcommand",false));
        var damaged=Garrison.standalone(market);
        assert damaged.militia()==920&&damaged.marines()==313&&damaged.arms()==32:damaged;
        facilities=List.of(pop);
        data.remove(military);
        for(int people:new int[]{0,1,3,50,217,9000})for(int arms:new int[]{0,1,5,12,80,450}){
            int[] mix=new Garrison(70,people,arms,.4f).troops(3,2);
            assert Battle.personnel(mix)==70+people&&mix[0]>=70;
            assert Invasion.cost(mix,Battle.GUNS)<=arms;
        }
        addNearbyScout();
        temp.canRaid=true;
        assert DropamarinePlugin.block(market)!=null:"a raid alone cannot clear an orbital station";
        temp.canBombard=true;
        assert DropamarinePlugin.block(market)==null:"a fleet declining combat must not block an invasion";
        entry();
        orbit.clear();
        assert DropamarinePlugin.block(market)==null;
        Invasion sortie=new Invasion(market,null);
        Battle b=sortie.battle;
        assert b.militia==594&&b.defenders==594;
        assert sortie.planetName.equals("Sandstone Prime");
        assert b.deploy(0,2,4)==4;
        assert b.deploy(0,3,1)==1;
        assert b.capacity(0,2)==0;
        b.hit(b.units[1],2000);
        assert b.deploy(1,0,3)==3;
        b.hit(b.units[5],2000);b.hit(b.units[6],2000);
        b.bases.get(0).damage=200;
        b.withdrawal.begin(b);RaidBattleTest.complete(b);
        assert b.state==Battle.RETREAT&&b.withdrawal.recovered+Battle.personnel(b.loss[0])==b.landed;
        sortie.settle(0,0);sortie.settle(0,0);
        assert !annex && marines==97 && guns==25 && food==5;
        var veterans=PlayerFleetPersonnelTracker.getInstance().getMarineData();
        assert veterans.num==97&&veterans.xp>0&&playerXP>0;
        assert days==50 && unrest.getPenalty()==2;
        String losses=Invasion.PREFIX+"loss0";
        assert data.get(losses).equals(2);
        assert mem.get(DefenseMemory.KEY) instanceof String&&mem.getExpire(DefenseMemory.KEY)==60;
        expires.put(losses,30f);
        Invasion victory=new Invasion(market,null);
        assert victory.battle.history.priority(victory.battle,victory.battle.bases.get(0));
        assert victory.battle.reserve[1][0]==victory.maximum[0]-1;
        victory.battle.deploy(0,0,5);
        victory.battle.state=Battle.WON;
        victory.battle.bases.get(0).damage=1200;
        victory.settle(0,0);
        assert annex && days==180 && food==4 && marines==97;
        assert owner.equals("player")&&owner.equals(planetOwner)&&submarkets.size()==2;
        assert expires.get(losses)==30f;
        assert !mem.contains(DefenseMemory.KEY);
        annex=false;
        // Backing out before anything lands is free and keeps the colony menu open.
        TacticalPanel early=new TacticalPanel(new Invasion(market,null));early.pos=PanelTest.frame();
        PanelTest.key(early,Keyboard.KEY_ESCAPE);
        assert early.done && food==4 && marines==97;
        TacticalPanel panel=new TacticalPanel(new Invasion(market,null));panel.pos=PanelTest.frame();
        int[] closed={0};
        TacticalPanel.Window window=panel.new Window();
        CustomPanelAPI frame=mock(CustomPanelAPI.class,(n,a)->panel.pos);
        window.init(frame,mock(CustomVisualDialogDelegate.DialogCallbacks.class,(n,a)->{closed[0]++;window.reportDismissed(0);return null;}));
        panel.deploy();assert !panel.b.started : "an empty manifest landed";
        panel.change(0,5);panel.deploy();
        int landed=panel.b.landed;
        assert landed>0;
        panel.b.state=Battle.WON;panel.ended();
        PanelTest.click(panel,305,545);assert panel.action<0;
        panel.advance(1);
        for(int code:new int[]{Keyboard.KEY_ESCAPE,Keyboard.KEY_SPACE,Keyboard.KEY_RETURN})PanelTest.key(panel,code);
        assert !panel.done && !annex : "a stray key discarded the conquest";
        PanelTest.click(panel,305+124,545);assert panel.action<0 : "no recipient";
        PanelTest.click(panel,305,545);PanelTest.click(panel,305,545);
        assert panel.action==0 && !panel.done && !annex;
        PanelTest.click(panel,600,650);
        assert annex && panel.done && closed[0]==1 && food==4-panel.b.eaten;
        annex=false;owner=planetOwner="pirates";food=10;
        markets.add(mock(MarketAPI.class,(n,a)->switch(n){
            case "getFaction" -> ally;
            case "isHidden" -> false;
            default -> fail(n);
        }));
        Invasion transfer=won();
        assert transfer.recipients.equals(List.of(ally));
        transfer.settle(1,0);
        assert !annex&&owner.equals("ally")&&owner.equals(planetOwner);
        owner=planetOwner="pirates";
        data.put(Invasion.PREFIX+"owner","ally");
        Invasion liberation=won();
        assert liberation.canLiberate();
        liberation.settle(2,0);
        assert !annex&&owner.equals("ally")&&owner.equals(planetOwner);
        owner=planetOwner="pirates";
        current=mock(InteractionDialogAPI.class,(n,a)->n.equals("getTextPanel")||n.equals("getPlugin")?null:fail(n));
        Invasion raid=won();
        raid.settle(3,0);raid.settle(3,0);
        assert owner.equals("pirates")&&!annex&&raidReports==1&&lootTransfers==1;
        assert reportedRaid.marinesLost==0;
        assert reportedRaid.objectives.stream().allMatch(o->o.getMarinesAssigned()==3||o.getMarinesAssigned()==4);
        assert supplies==spoils.get("supplies")&&food==7+spoils.get("food")&&guns==25+spoils.get("hand_weapons");
        assert stocks.size()==3&&stocks.values().stream().allMatch(stock->stock.getModifiedValue()<4);
        assert mem.getBoolean(MemFlags.RECENTLY_RAIDED)&&data.get(Misc.LAST_RAIDED_AT).equals(1234L);
        assert mem.getExpire(MarketCMD.DEFENDER_INCREASE_KEY)>0;
        System.out.println("Orbital block, recovery, equipment, extraction, all campaign outcomes and disruption passed.");
    }
    void priorityRaid(){
        setup();
        var veterans=PlayerFleetPersonnelTracker.getInstance().getMarineData();
        veterans.addXP(50);
        PlayerFleetPersonnelTracker.getInstance().update();
        var transport=new DropshipTest.Ship("2","Support");
        transport.support=40;
        ships.add(transport.member);
        Invasion raid=new Invasion(market,null);
        assert raid.battle.operationsBonus==95:raid.battle.operationsBonus;
        assert raid.battle.defenders==594&&raid.battle.men==100&&raid.battle.preparedness==0;
        assert raid.battle.deploy(0,0,2)==2;
        raid.battle.hit(raid.battle.units[0],2000);
        raid.battle.state=Battle.WON;
        raid.settle(3,0,3);
        assert raidReports==1&&lootTransfers==1&&reportedRaid.marinesLost==1&&marines==99;
        assert veterans.num==99&&veterans.xp==49.5f&&playerXP==reportedRaid.xpGained;
        assert new Invasion(market,null).battle.preparedness>0;
        assert spoils.get("hand_weapons")>spoils.get("supplies")+spoils.get("food");
        assert guns==30+spoils.get("hand_weapons")&&food==6+spoils.get("food");
    }
    Invasion won(){
        Invasion session=new Invasion(market,current);
        assert session.battle.deploy(0,0,1)==1;
        session.battle.state=Battle.WON;
        return session;
    }
    static void init(){
        Global.setSettings(mock(SettingsAPI.class,(n,a)->switch(n){
            case "getModManager" -> mock(ModManagerAPI.class,(k,b)->nexEnabled);
            case "getSprite" -> DropshipTest.sprite((String)a[0]);
            case "getScreenWidth" -> 1920f;
            case "getScreenHeight" -> 1080f;
            case "getBoolean","isDevMode","isInGame" -> false;
            case "getShippingCapacity" -> 4;
            case "getFloat" -> 1f;
            case "getInt" -> 1;
            case "getColor" -> java.awt.Color.WHITE;
            default -> fail(n);
        }));
        Global.setSoundPlayer(mock(SoundPlayerAPI.class,(n,a)->null));
    }
    public static void main(String[] args){
        init();
        new CampaignTest().run();
        new CampaignTest().assault();
        new CampaignTest().priorityRaid();
    }
}
