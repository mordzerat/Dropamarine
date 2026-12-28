package com.fs.starfarer.api.impl.campaign.rulecmd;

import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.util.Misc.Token;
import com.fs.starfarer.api.util.Misc;
import dropamarine.DropamarinePlugin;
import java.util.*;

public class DropamarineLaunch extends BaseCommandPlugin {
    @Override public boolean execute(String id,InteractionDialogAPI dialog,List<Token> params,Map<String,MemoryAPI> memory){
        String operation=params.isEmpty()?"invade":params.get(0).getString(memory);
        switch(operation){
            case "handlesRaid": return DropamarinePlugin.handlesRaid(dialog);
            case "autoRaid":
                if(!DropamarinePlugin.handlesRaid(dialog))return false;
                return DropamarinePlugin.raidResolver().execute(id,dialog,Misc.tokenize("raidConfirm"),memory);
            case "raid": DropamarinePlugin.launchRaid(dialog);break;
            case "invade": DropamarinePlugin.launch(dialog);break;
            default: return false;
        }
        return true;
    }
}
