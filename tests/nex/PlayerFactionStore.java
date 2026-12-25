package exerelin.campaign;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.FactionAPI;

public class PlayerFactionStore {
    public static FactionAPI getPlayerFaction(){return Global.getSector().getPlayerFaction();}
}
