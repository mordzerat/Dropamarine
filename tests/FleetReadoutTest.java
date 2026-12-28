package dropamarine;

import com.fs.starfarer.api.*;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.ui.*;
import java.awt.Color;
import java.nio.file.*;
import java.util.*;
import static dropamarine.CampaignTest.*;

public class FleetReadoutTest {
    static FleetMemberAPI ship(int dp,String designation,String... traits){
        var flags=Set.of(traits);
        var spec=mock(ShipHullSpecAPI.class,(n,a)->n.equals("getDesignation")?designation:fail(n));
        return mock(FleetMemberAPI.class,(n,a)->switch(n){
            case "getHullSpec" -> spec;
            case "getDeploymentPointsCost" -> (float)dp;
            default -> n.startsWith("is")?flags.contains(n):fail(n);
        });
    }
    static final List<String> labels=new ArrayList<>();
    static final UIPanelAPI panel=mock(UIPanelAPI.class,(n,a)->switch(n){
        case "getWidth" -> 396f;
        case "addComponent" -> {
            var l=(LabelAPI)a[0];
            labels.add(l.getText());
            yield mock(PositionAPI.class,(k,b)->{
                assert k.equals("rightOfMid")&&(float)b[1]>=10;
                assert ((LabelAPI)b[0]).getWidth()+(float)b[1]+l.getWidth()==390f;
                return null;
            });
        }
        default -> fail(n);
    });
    static LabelAPI label(String text){
        var font=InterfaceFont.faces[InterfaceFont.Face.ORBITRON_12.ordinal()];
        return mock(LabelAPI.class,(n,a)->switch(n){
            case "getText" -> text;
            case "getWidth" -> font.line(null,text,0,0,font.cap,15,0,1f);
            case "setColor","setHighlightColor","setHighlight","highlightLast" -> null;
            default -> fail(n);
        });
    }
    static void setup() throws Exception {
        var core=Path.of(System.getProperty("dropamarine.core"));
        InterfaceFont.load(InterfaceFont.Face.ORBITRON_12,path->Files.readString(core.resolve(path)));
        var faction=mock(FactionAPI.class,(n,a)->Color.CYAN);
        Global.setSector(mock(SectorAPI.class,(n,a)->n.equals("getPlayerFaction")?faction:fail(n)));
        Global.setSettings(mock(SettingsAPI.class,(n,a)->switch(n){
            case "getBoolean" -> false;
            case "getFloat" -> 1f;
            case "getInt" -> 1;
            case "getColor" -> Color.YELLOW;
            case "createLabel" -> {assert a[1].equals(Fonts.ORBITRON_12);yield label((String)a[0]);}
            case "createCustom" -> fail("Fleet summaries must use plain labels without hover panels");
            default -> fail(n);
        }));
    }
    public static void main(String[] args)throws Exception{
        setup();
        var title=label("Your forces");
        var reserve=label("Held in reserve");
        var carrier=ship(50,"Carrier","isCapital","isCarrier");
        var escort=ship(9,"Destroyer","isDestroyer");
        var group=List.of(carrier,escort,ship(40,"Drone Battleship","isCapital"),
            ship(14,"Cruiser","isCruiser"),ship(5,"Frigate","isFrigate"),
            ship(5,"Frigate","isFrigate"),ship(40,"Battleship","isMothballed"),ship(12,null,"isFighterWing"));
        FleetReadout.show(panel,title,Map.of(reserve,group));
        assert labels.equals(List.of("6 ships   123 DP","BB 40  CV 50  CA 14  DD 9  FF 10")):labels;
        labels.clear();
        var groups=new LinkedHashMap<LabelAPI,List<? extends FleetMemberAPI>>();
        groups.put(label("Deployed in last engagement"),List.of(carrier,escort));
        groups.put(reserve,List.of(ship(10,"Tanker","isCapital","isCivilian")));
        groups.put(label("Retreated from last engagement"),List.of(escort));
        FleetReadout.show(panel,title,groups);
        assert labels.equals(List.of("3 ships   69 DP","2 ships   59 DP","1 ship   10 DP","1 ship   9 DP")):labels;
        labels.clear();
        FleetReadout.show(panel,label("Long fleet name ".repeat(5)),Map.of(reserve,group));
        assert labels.equals(List.of("Fleet   6 ships   123 DP"));
        labels.clear();
        var many=new ArrayList<>(group);
        many.addAll(List.of(ship(40,"Battlecruiser","isCapital"),ship(0,"Fortress","isStation","isCarrier"),
            ship(60,"Dreadnought","isCapital"),ship(10,"Tanker","isCivilian"),ship(1,null)));
        FleetReadout.show(panel,title,Map.of(reserve,many));
        assert labels.equals(List.of("11 ships   234 DP")):labels;
        var fleet=new FleetReadout.Summary();
        many.forEach(fleet::add);
        assert fleet.classes(false).equals("BB 40  BC 40  CAP 60  CV 50  CA 14  DD 9  FF 10  CIV 10  STN 0  AUX 1");
        System.out.println("Fleet totals, inline class DP, group overlap and label widths passed without hover panels.");
    }
}
