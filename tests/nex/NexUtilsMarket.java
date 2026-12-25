package exerelin.utilities;

import com.fs.starfarer.api.campaign.econ.MarketAPI;

public class NexUtilsMarket {
    public static void incrementInvasionFailStreak(MarketAPI market,com.fs.starfarer.api.campaign.FactionAPI attacker,boolean missions){
        assert attacker.isPlayerFaction()&&missions;
        var mem=market.getMemoryWithoutUpdate();
        String key="$nex_invasionFailStreak";
        mem.set(key,mem.contains(key)?1+mem.getInt(key):1);
    }
    public static String getOriginalOwner(MarketAPI m){return null;}
}
