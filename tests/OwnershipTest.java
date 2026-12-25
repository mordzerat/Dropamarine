package dropamarine;

import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.campaign.econ.*;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.ids.*;
import java.lang.reflect.Proxy;
import java.util.*;

/** Standalone capture of a colony with a recovering station and an existing contact. */
public class OwnershipTest extends CampaignTest {
    int activeChanges,baseChanges,shopChanges;
    String stationOwner;
    boolean listed=true,resident=true,hidden=true,replaced;
    SubmarketAPI shop(FactionAPI owner,boolean black){
        return mock(SubmarketAPI.class,(n,a)->switch(n){
            case "getFaction" -> owner;
            case "getPlugin" -> mock(SubmarketPlugin.class,(k,b)->k.equals("isBlackMarket")?black:fail(k));
            case "setFaction" -> {
                assert !black&&owner==enemy&&a[0]==ally;
                shopChanges++;yield null;
            }
            default -> fail(n);
        });
    }
    void check(boolean separate){
        setup();
        data.put(MemFlags.MEMORY_KEY_PLAYER_HOSTILE_ACTIVITY_NEAR_MARKET,true);
        data.put("$tradeMode","CLOSED");
        var active=mock(CampaignFleetAPI.class,(n,a)->{
            assert n.equals("setFaction")&&a[0].equals("ally")&&(boolean)a[1];
            activeChanges++;return null;
        });
        var base=mock(CampaignFleetAPI.class,(n,a)->{
            assert n.equals("setFaction")&&a[0].equals("ally")&&(boolean)a[1];
            baseChanges++;return null;
        });
        data.put(MemFlags.STATION_FLEET,active);
        data.put(MemFlags.STATION_BASE_FLEET,separate?base:active);
        var station=mock(SectorEntityToken.class,(n,a)->switch(n){
            case "hasTag" -> Tags.STATION.equals(a[0]);
            case "getMemoryWithoutUpdate" -> mem;
            case "getFaction" -> enemy;
            case "setFaction" -> {stationOwner=(String)a[0];yield null;}
            default -> fail(n);
        });
        var admin=mock(PersonAPI.class,(n,a)->switch(n){
            case "getFaction" -> enemy;
            case "isDefault","isPlayer","isAICore" -> false;
            default -> fail(n);
        });
        var entry=mock(CommDirectoryEntryAPI.class,(n,a)->switch(n){
            case "isHidden" -> hidden;
            case "setHidden" -> {hidden=(boolean)a[0];yield null;}
            default -> fail(n);
        });
        var directory=mock(CommDirectoryAPI.class,(n,a)->switch(n){
            case "getEntryForPerson" -> a[0]==admin&&listed?entry:null;
            case "addPerson" -> {assert a[0]==admin&&!listed;listed=true;hidden=false;yield "contact";}
            default -> fail(n);
        });
        var target=(MarketAPI)Proxy.newProxyInstance(getClass().getClassLoader(),new Class<?>[]{MarketAPI.class},
            (p,m,a)->switch(m.getName()){
                case "getConnectedEntities" -> Set.of(station);
                case "getSubmarketsCopy" -> List.of(shop(enemy,false),shop(enemy,true),shop(player,false));
                case "getAdmin" -> replaced?null:admin;
                case "getPeopleCopy" -> resident?List.of(admin):List.of();
                case "getCommDirectory" -> directory;
                case "setAdmin" -> {assert a[0]==null;replaced=true;resident=listed=false;yield null;}
                case "addPerson" -> {assert !resident&&a[0]==admin;resident=true;yield null;}
                default -> m.invoke(market,a);
            });
        new Invasion(target,null).transfer(ally);
        assert !annex&&owner.equals("ally")&&owner.equals(planetOwner)&&owner.equals(stationOwner);
        assert activeChanges==1&&baseChanges==(separate?1:0)&&shopChanges==1;
        assert replaced&&resident&&listed&&hidden;
        assert !data.containsKey(MemFlags.MEMORY_KEY_PLAYER_HOSTILE_ACTIVITY_NEAR_MARKET);
        assert "OPEN".equals(data.get("$tradeMode"));
    }
    public static void main(String[] args){
        init();
        new OwnershipTest().check(true);
        new OwnershipTest().check(false);
        System.out.println("Vanilla station fleets, submarket allegiance, admin contact and trade access passed.");
    }
}
