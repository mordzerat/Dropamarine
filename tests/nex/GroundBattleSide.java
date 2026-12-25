package exerelin.campaign.intel.groundbattle;

import java.util.*;

public class GroundBattleSide {
    public com.fs.starfarer.api.campaign.FactionAPI getFaction(){
        return com.fs.starfarer.api.Global.getSector().getPlayerFaction();
    }
    final List<GroundUnit> units=new ArrayList<>();
    final Map<String,Integer> losses=new HashMap<>();
    public List<GroundUnit> getUnits(){return units;}
    public Map<String,Integer> getLossesV2(){return losses;}
}
