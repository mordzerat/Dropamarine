package exerelin.campaign;

import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import exerelin.campaign.intel.groundbattle.GroundBattleIntel;

/** Test double, compiled separately from both the mod and installed API checks. */
public class InvasionRound {
    public static boolean permitted=true;
    public static int transfers;
    public static boolean canInvade(SectorEntityToken entity){return permitted;}
    public static void conquerMarket(MarketAPI m,FactionAPI to,boolean player){
        assert permitted&&player&&GroundBattleIntel.getOngoing(m)==null;
        transfers++;
        m.setFactionId(to.getId());
        m.setPlayerOwned(to.isPlayerFaction());
        m.getPrimaryEntity().setFaction(to.getId());
    }
}
