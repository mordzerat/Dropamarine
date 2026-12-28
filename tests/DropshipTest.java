package dropamarine;

import java.util.*;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShipTypeHints;
import com.fs.starfarer.api.fleet.*;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;

/** Check real member identity across the planner, deployment and departure render paths. */
public class DropshipTest extends CampaignTest {
    static final Map<String,SpriteAPI> sprites=new HashMap<>();
    static SpriteAPI sprite(String path){
        if(path.equals("missing"))return null;
        return sprites.computeIfAbsent(path,key->mock(SpriteAPI.class,(n,a)->switch(n){
            case "getWidth" -> 80f;
            case "getHeight" -> 200f;
            default -> fail(n);
        }));
    }
    static class Ship {
        String id,hull,override,mod;
        boolean mothballed,wing,station,ally;
        boolean carrier,civilian,unready;
        ShipAPI.HullSize size=ShipAPI.HullSize.DESTROYER;
        List<String> wings=List.of(),builtIn=List.of();
        float berths=60,health=1,support;
        EnumSet<ShipTypeHints> hints=EnumSet.noneOf(ShipTypeHints.class);
        Ship(String id,String hull,ShipTypeHints... types){
            this.id=id;this.hull=hull;
            Collections.addAll(hints,types);
        }
        final ShipHullSpecAPI spec=mock(ShipHullSpecAPI.class,(n,a)->switch(n){
            case "getHullName" -> hull;
            case "getSpriteName" -> hull+".png";
            case "getHints" -> hints;
            case "getHullSize" -> size;
            case "getBuiltInWings" -> builtIn;
            default -> fail(n);
        });
        final FleetMemberAPI member=mock(FleetMemberAPI.class,(n,a)->switch(n){
            case "getId" -> id;
            case "getShipName" -> "ISS "+id;
            case "getSpriteOverride" -> override;
            case "getOverrideSpriteSize" -> new org.lwjgl.util.vector.Vector2f(200,100);
            case "getHullSpec" -> spec;
            case "getStats" -> mock(MutableShipStatsAPI.class,(k,b)->
                mock(com.fs.starfarer.api.util.DynamicStatsAPI.class,(x,y)->support));
            case "getStatus" -> mock(FleetMemberStatusAPI.class,(k,b)->health);
            case "getVariant" -> mock(ShipVariantAPI.class,(k,b)->switch(k){
                case "hasHullMod" -> b[0].equals(mod);
                case "getFittedWings" -> wings;
                default -> fail(k);
            });
            case "canBeDeployedForCombat" -> !unready;
            case "isCarrier" -> carrier;
            case "isCivilian" -> civilian;
            case "isCapital" -> size==ShipAPI.HullSize.CAPITAL_SHIP;
            case "isCruiser" -> size==ShipAPI.HullSize.CRUISER;
            case "isDestroyer" -> size==ShipAPI.HullSize.DESTROYER;
            case "isFrigate" -> size==ShipAPI.HullSize.FRIGATE;
            case "getMaxCrew" -> berths+10;
            case "getMinCrew" -> 10f;
            case "isMothballed" -> mothballed;
            case "isStation" -> station;
            case "isFighterWing" -> wing;
            case "isAlly" -> ally;
            default -> fail(n);
        });
    }
    static class Draw extends Canvas {
        List<Integer> textures=new ArrayList<>();
        List<String> names=new ArrayList<>();
        float ratio;
        void quad(float x,float y,float w,float h,float angle,int u,int v,int sw,int sh,int tint){
            if(v<=-FLEET){textures.add(-v-FLEET);ratio=w/h;}
            assert v!=Scenery.HANGAR||u!=0:"generic lander";
        }
        void text(String s,float x,float y,InterfaceFont.Style style,int c){names.add(s);}
    }
    List<Dropship> assigned(){return Dropship.assign(Global.getSector().getPlayerFleet());}
    void check(){
        setup();temp.canBombard=true;
        ships.clear();
        Ship wing=new Ship("Wing","Fighter"),station=new Ship("Station","Fortress"),ally=new Ship("Ally","Transport");
        Ship reserve=new Ship("Cold","Transport"),wreck=new Ship("Lost","Transport");
        wing.wing=true;station.station=true;ally.ally=true;reserve.mothballed=true;wreck.health=0;
        ships.addAll(List.of(wing.member,station.member,ally.member,reserve.member,wreck.member));
        assert assigned().isEmpty()&&DropamarinePlugin.block(market).contains("active ship");
        Ship escort=new Ship("Escort","Hound"),large=new Ship("Line","Eagle");
        large.berths=150;
        ships.addAll(List.of(escort.member,large.member));
        assert assigned().size()==1&&assigned().get(0).member()==large.member;
        Ship cargoShip=new Ship("Mule","Buffalo",ShipTypeHints.FREIGHTER);
        ships.add(cargoShip.member);
        assert assigned().size()==1&&assigned().get(0).member()==cargoShip.member;
        Ship troop=new Ship("Atlas","Valkyrie",ShipTypeHints.TRANSPORT);
        troop.override="skin.png";
        ships.add(troop.member);ships.add(troop.member);
        assert DropamarinePlugin.block(market)==null;
        TacticalPanel p=new TacticalPanel(new Invasion(market,null));
        assert p.ships.size()==1&&p.ships.get(0).member()==troop.member;
        assert p.ships.get(0).sprite()==sprites.get("skin.png");
        Draw draw=new Draw();
        Theater.parked(draw,p);
        assert draw.textures.equals(List.of(0,0))&&draw.ratio==2f;
        assert draw.names.contains("ISS Atlas")&&draw.names.contains("Valkyrie");
        p.change(0,12);troop.mothballed=true;p.deploy();
        assert !p.b.started&&p.notice.contains("unavailable");
        troop.mothballed=false;p.deploy();
        assert p.b.started&&p.b.waveUnits==12;
        for(var unit:p.b.units)if(unit!=null&&unit.team==0)
            assert Math.abs(unit.y-p.b.padY(1))<=17;
        draw.textures.clear();Theater.flight(draw,p);
        assert draw.textures.equals(List.of(0,0));
        Ship twin=new Ship("Hera","Valkyrie",ShipTypeHints.TRANSPORT);
        twin.override="missing";
        ships.add(twin.member);
        p=new TacticalPanel(new Invasion(market,null));
        assert p.ships.size()==2&&p.ships.get(1).member()==twin.member;
        assert p.ships.get(1).sprite()==sprites.get("Valkyrie.png");
        p.change(0,2);p.deploy();
        assert Math.abs(p.b.units[0].y-p.b.padY(0))<1&&Math.abs(p.b.units[1].y-p.b.padY(2))<1;
        draw.textures.clear();Theater.flight(draw,p);
        assert draw.textures.equals(List.of(0,0,1,1))&&Math.abs(draw.ratio-.4f)<.001;
        p.planning=true;p.change(0,1);p.deploy();
        draw.textures.clear();Theater.flight(draw,p);
        assert p.b.waveUnits==1&&draw.textures.equals(List.of(0,0));
        Ship support=new Ship("Raider","Custom"),advanced=new Ship("Ghost","Phantom");
        support.mod=HullMods.GROUND_SUPPORT;advanced.mod=HullMods.ADVANCED_GROUND_SUPPORT;
        ships.addAll(List.of(support.member,advanced.member));
        var list=assigned();
        assert list.size()==3&&list.get(0).member()==advanced.member&&list.get(1).member()==support.member;
        assert list.get(2).member()==troop.member;
        System.out.println("Fleet eligibility, identity, hull art, pad assignments, liftoff and reinforcements passed.");
    }
    public static void main(String[] args){init();new DropshipTest().check();}
}
