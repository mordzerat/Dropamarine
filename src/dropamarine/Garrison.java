package dropamarine;

import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.campaign.econ.impl.GroundDefenses;
import com.fs.starfarer.api.impl.campaign.econ.impl.ItemEffectsRepo;
import com.fs.starfarer.api.impl.campaign.ids.Commodities;
import com.fs.starfarer.api.impl.campaign.ids.Items;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import static dropamarine.Battle.*;

/** Personnel and equipment are separate budgets. Marines include all vehicle crews. */
record Garrison(int militia,int marines,int arms,float militiaStrength) {
    int[] troops(int military,int production){
        int[] units=new int[MAX];
        int people=marines,gear=arms;
        for(int k=MAX-1;k>=1;k--){
            if(k==4&&military+production<3||k==3&&military+production<1)continue;
            // Leave some equipment for each lighter class. Only trained personnel crew armor.
            units[k]=Math.min(people/MEN[k],gear/(GUNS[k]*k));
            people-=units[k]*MEN[k];
            gear-=units[k]*GUNS[k];
        }
        units[0]=people+militia;
        return units;
    }

    // Standalone baseline in the same personnel scale as a standard Nexerelin market.
    static Garrison standalone(MarketAPI market){
        float fortifications=0,patrols=0;
        for(var ind:market.getIndustries()){
            float contribution=switch(ind.getId()){
                case "grounddefenses"->.5f;case "heavybatteries"->1f;
                case "militarybase"->.2f;case "highcommand"->.3f;case "patrolhq"->.1f;
                default->0;
            };
            if(contribution==0||ind.isHidden()||ind.isBuilding())continue;
            if(ind.isDisrupted())contribution*=.5f;
            if(ind.getId().equals("patrolhq")){
                patrols+=contribution;
                continue;
            }
            if(ind.getId().equals("grounddefenses")||ind.getId().equals("heavybatteries")){
                if(Commodities.ALPHA_CORE.equals(ind.getAICoreId()))contribution*=1+GroundDefenses.ALPHA_CORE_BONUS;
                if(ind.isImproved())contribution*=1+GroundDefenses.IMPROVE_DEFENSE_BONUS;
                for(var item:ind.getVisibleInstalledItems())
                    if(Items.DRONE_REPLICATOR.equals(item.getId()))contribution*=ItemEffectsRepo.DRONE_REPLICATOR_BONUS_MULT;
            }
            fortifications+=contribution;
        }
        int size=market.getSize();
        float regular=(size>=5?.25f:0)+(market.getMemoryWithoutUpdate().getBoolean(MemFlags.MARKET_MILITARY)?.25f:0);
        float trained=regular+fortifications+patrols;
        float scale=Math.scalb(25f,size-1)*(.5f+.075f*market.getStabilityValue());
        scale*=1+.25f*availability(market,Commodities.SUPPLIES);
        float recruits=availability(market,Commodities.MARINES);
        float gear=Math.min(recruits,availability(market,Commodities.HAND_WEAPONS));
        int militia=Math.round(scale*2.5f*(1-regular+fortifications));
        int marines=Math.round(scale*trained*(.5f+.5f*recruits));
        int heavy=Math.round(scale*fortifications*(.5f+.5f*gear)/6);
        return new Garrison(militia,marines+2*heavy,heavy,.4f);
    }
    private static float availability(MarketAPI market,String id){
        var item=market.getCommodityData(id);
        int demand=item.getMaxDemand();
        // Nex evaluates commodity levels in whole demand tiers. Any deficit loses the bonus.
        return item.getAvailable()>=demand?1:0;
    }
}
