package exerelin.campaign.intel.groundbattle;

public class GroundUnitDef {
    public static final String MARINE="marine",MILITIA="militia",HEAVY="heavy";
    public static class GroundUnitCommodity {public int mult=1;}
    public GroundUnitCommodity personnel=new GroundUnitCommodity(),equipment;
    public String id;
    public float strength=1;
    public static int crew=2;
    public static GroundUnitDef getUnitDef(String id){
        var d=new GroundUnitDef();
        d.id=id;
        if(id.equals(HEAVY)){
            d.personnel.mult=crew;
            d.equipment=new GroundUnitCommodity();
            d.strength=5.5f;
        }else if(id.equals(MILITIA))d.strength=.4f;
        return d;
    }
}
