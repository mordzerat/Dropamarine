package dropamarine;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.ui.*;
import com.fs.starfarer.api.ui.TooltipMakerAPI.TooltipLocation;
import com.fs.starfarer.api.util.Misc;
import java.util.*;

/** Adds deployment costs to the native encounter display. Each new engagement
 * or change of sides creates a new visual, including on the military menu. */
final class FleetReadout {
    private static final Set<String> LIVE_SECTIONS=Set.of("Held in reserve","Deployed in last engagement",
        "Retreated from last engagement");
    private final Set<UIPanelAPI> seen=Collections.newSetFromMap(new WeakHashMap<>());

    void update(UIPanelAPI dialog){
        for(var child:dialog.getChildrenCopy2()){
            if(!(child instanceof UIPanelAPI visual)||!seen.add(visual))continue;
            for(var item:visual.getChildrenCopy2()){
                if(!(item instanceof ScrollPanelAPI scroll))continue;
                for(var entry:scroll.getContentContainer().getChildrenCopy2()){
                    if(entry instanceof UIPanelAPI side)inspect(side);
                }
            }
        }
    }

    // RC10 exposes the members on the icon grid itself. Reading these lists
    // also covers combined fleets without looking through hidden campaign data.
    private void inspect(UIPanelAPI side){
        var parts=side.getChildrenCopy2();
        if(parts.size()<3||!(parts.get(0) instanceof LabelAPI title))return;
        var groups=new LinkedHashMap<LabelAPI,List<? extends FleetMemberAPI>>();
        for(int i=1;i+1<parts.size();i++){
            if(!(parts.get(i) instanceof LabelAPI heading))continue;
            if(heading.getText()==null||!LIVE_SECTIONS.contains(heading.getText()))continue;
            if(parts.get(i+1) instanceof com.fs.starfarer.campaign.ui.supersuper icons)
                groups.put(heading,icons.getMembers());
        }
        if(!groups.isEmpty())show(side,title,groups);
    }

    enum Kind {
        BB("Battleships"), BC("Battlecruisers"), CAP("Other capitals"), CV("Carriers"),
        CA("Cruisers"), DD("Destroyers"), FF("Frigates"), CIV("Civilian ships"),
        STN("Stations"), AUX("Other ships");
        final String name;
        Kind(String name){this.name=name;}
        static Kind of(FleetMemberAPI ship){
            if(ship.isStation())return STN;
            if(ship.isCarrier())return CV;
            if(ship.isCivilian())return CIV;
            if(ship.isCapital()){
                var spec=ship.getHullSpec();
                String type=spec==null?"":Objects.toString(spec.getDesignation(),"").trim().toLowerCase(Locale.ROOT);
                if(type.endsWith("battleship"))return BB;
                if(type.endsWith("battlecruiser"))return BC;
                return CAP;
            }
            if(ship.isCruiser())return CA;
            if(ship.isDestroyer())return DD;
            if(ship.isFrigate())return FF;
            return AUX;
        }
    }

    static final class Tally { int ships,dp; }

    static final class Summary implements TooltipMakerAPI.TooltipCreator {
        final EnumMap<Kind,Tally> rows=new EnumMap<>(Kind.class);
        int ships,dp,ready;

        void add(FleetMemberAPI ship){
            if(ship.isFighterWing()||ship.isMothballed())return;
            int cost=Math.round(ship.getDeploymentPointsCost());
            var row=rows.computeIfAbsent(Kind.of(ship),k->new Tally());
            row.ships++;row.dp+=cost;
            ships++;dp+=cost;
            if(ship.canBeDeployedForCombat())ready+=cost;
        }
        String total(){return ships+(ships==1?" ship   ":" ships   ")+dp+" DP";}
        String classes(boolean compact){
            var line=new StringJoiner("  ");
            rows.forEach((kind,row)->line.add(kind+(compact?"":" ")+row.dp));
            return line.toString();
        }
        public boolean isTooltipExpandable(Object param){return false;}
        public float getTooltipWidth(Object param){return 300;}
        public void createTooltip(TooltipMakerAPI tip,boolean expanded,Object param){
            tip.addTitle("Deployment points");
            tip.beginTable(Global.getSector().getPlayerFaction(),20,"Class",170,"Ships",60,"DP",60);
            var gold=Misc.getHighlightColor();
            rows.forEach((kind,row)->tip.addRow(Alignment.LMID,Misc.getTextColor(),kind+"  "+kind.name,
                ""+row.ships,gold,""+row.dp));
            tip.addRow(Alignment.LMID,gold,"Total",""+ships,gold,""+dp);
            tip.addTable("",0,5);
            if(ready!=dp)tip.addPara("%s DP ready to deploy",5,gold,""+ready);
        }
    }

    static void show(UIPanelAPI side,LabelAPI title,Map<LabelAPI,List<? extends FleetMemberAPI>> groups){
        var fleet=new Summary();
        groups.values().stream().flatMap(Collection::stream).distinct().forEach(fleet::add);
        // Do not resize the original labels. The ship rows and scrollbar
        // are positioned relative to them by the game.
        boolean shown=attach(side,title,fleet,fleet.total(),fleet.dp+" DP");
        for(var entry:groups.entrySet()){
            var heading=entry.getKey();
            if(!shown){
                shown=attach(side,heading,fleet,"Fleet   "+fleet.total(),"Fleet   "+fleet.dp+" DP");
            }else if(groups.size()>1){
                var section=new Summary();
                entry.getValue().forEach(section::add);
                attach(side,heading,section,section.total(),section.dp+" DP");
            }else if(fleet.ships>0){
                attach(side,heading,fleet,fleet.classes(false),fleet.classes(true),"Hover for breakdown");
            }
        }
    }

    private static boolean attach(UIPanelAPI side,LabelAPI anchor,Summary summary,String... choices){
        var settings=Global.getSettings();
        float space=side.getWidth()-anchor.getWidth()-6;
        for(String text:choices){
            var label=settings.createLabel(text,Fonts.ORBITRON_12);
            if(label.getWidth()+10>space)continue;
            label.setColor(Misc.getBasePlayerColor());
            label.setHighlightColor(Misc.getHighlightColor());
            if(text.endsWith(" DP"))label.highlightLast(summary.dp+" DP");
            else if(Character.isDigit(text.charAt(text.length()-1)))
                label.setHighlight(summary.rows.values().stream().map(r->""+r.dp).toArray(String[]::new));
            side.addComponent(label).rightOfMid(anchor,space-label.getWidth());
            var maker=settings.createCustom(1,1,null).createUIElement(summary.getTooltipWidth(null),1,false);
            maker.addTooltipTo(summary,label,TooltipLocation.LEFT,false);
            return true;
        }
        return false;
    }
}
