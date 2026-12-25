package com.fs.starfarer.api.impl.campaign.rulecmd;

import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.util.Misc.Token;
import java.util.*;

public class DropamarineLaunch extends BaseCommandPlugin {
    @Override public boolean execute(String id,InteractionDialogAPI dialog,List<Token> params,Map<String,MemoryAPI> memory){
        if(!params.isEmpty()&&"raid".equals(params.get(0).getString(memory)))dropamarine.DropamarinePlugin.launchRaid(dialog);
        else dropamarine.DropamarinePlugin.launch(dialog);
        return true;
    }
}
