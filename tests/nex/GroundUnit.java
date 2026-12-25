package exerelin.campaign.intel.groundbattle;

import java.util.Map;
import com.fs.starfarer.api.impl.campaign.ids.Commodities;

public class GroundUnit {
    public boolean player=true;
    private final String id;
    private final int people,arms;
    public GroundUnit(){this("marine",40,12);}
    public GroundUnit(String id,int people,int arms){this.id=id;this.people=people;this.arms=arms;}
    public GroundUnitDef getUnitDef(){return GroundUnitDef.getUnitDef(id);}
    public int getPersonnelCount(){return people;}
    public boolean isPlayer(){return player;}
    public int getMarines(){return id.equals("militia")?0:people;}
    public Map<String,Integer> getEquipmentMap(){return Map.of(Commodities.HAND_WEAPONS,arms);}
}
