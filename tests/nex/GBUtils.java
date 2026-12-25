package exerelin.campaign.intel.groundbattle;

import com.fs.starfarer.api.campaign.econ.MarketAPI;

/** Configurable headcounts returned by the native campaign estimator. */
public class GBUtils {
    public static float[] full={500,200,60};
    public static int estimates,writes;
    public static float damage;
    public static float[] estimateDefenderCounts(GroundBattleIntel intel,boolean useHealth){
        assert useHealth&&intel.market!=null&&intel!=GroundBattleIntel.ongoing;
        estimates++;
        float[] result=full.clone();
        for(int i=0;i<result.length;i++)result[i]=Math.round(result[i]*(1-damage));
        return result;
    }
    public static float getGarrisonDamageMemory(MarketAPI market){return damage;}
    public static void setGarrisonDamageMemory(MarketAPI market,float value){
        assert value>=0&&value<=1;
        damage=value;writes++;
    }
}
