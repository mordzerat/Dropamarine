package exerelin.campaign.intel.groundbattle;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.econ.MarketAPI;

public class GroundBattleIntel {
    public MarketAPI market;
    public static GroundBattleIntel ongoing;
    public boolean initiated=true,deployed,protectedBattle;
    public Boolean attacker=true;
    public int turn=1,cancellations;
    final GroundBattleSide attack=new GroundBattleSide(),defense=new GroundBattleSide();
    public static GroundBattleIntel getOngoing(MarketAPI m){return ongoing;}
    public boolean isPlayerInitiated(){return initiated;}
    public Boolean isPlayerAttacker(){return attacker;}
    public boolean isNoTransfer(){return protectedBattle;}
    public int getTurnNum(){return turn;}
    public boolean hasAnyDeployedUnits(boolean attacking){return attacking&&deployed;}
    public GroundBattleSide getSide(boolean attacking){return attacking?attack:defense;}
    public boolean checkForAttackerDefeat(boolean checkUndeployed){
        assert ongoing==this&&!checkUndeployed&&!deployed&&initiated&&turn==1;
        assert attack.losses.isEmpty()&&defense.losses.isEmpty();
        var cargo=Global.getSector().getPlayerFleet().getCargo();
        for(var u:attack.units){
            assert u.isPlayer();
            cargo.addMarines(u.getMarines());
            u.getEquipmentMap().forEach((id,n)->cargo.addCommodity(id,n));
        }
        cancellations++;
        GBUtils.setGarrisonDamageMemory(market,.03f);
        ongoing=null;
        return true;
    }
}
