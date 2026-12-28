package com.fs.starfarer.api.impl.campaign.rulecmd.salvage;

import com.fs.starfarer.api.campaign.econ.MarketAPI;
import exerelin.campaign.intel.groundbattle.GroundBattleIntel;

public class Nex_MarketCMD extends MarketCMD {
    public static GroundBattleIntel prepIntel(MarketAPI m){
        assert GroundBattleIntel.ongoing==null;
        com.fs.starfarer.api.impl.PlayerFleetPersonnelTracker.getInstance().getDroppedOffAt("marines",m.getPrimaryEntity(),null,true);
        var intel=new GroundBattleIntel();
        intel.market=m;
        return intel;
    }
}
