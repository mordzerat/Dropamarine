package dropamarine;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShipTypeHints;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import java.util.*;

/** One real fleet member per occupied pad. Only held for the paused invasion dialog. */
record Dropship(FleetMemberAPI member,SpriteAPI sprite,String name,String hull,float width,float height) {
    static boolean eligible(FleetMemberAPI ship){
        if(ship.isFighterWing()||ship.isMothballed()||ship.isAlly()||ship.isStation())return false;
        var spec=ship.getHullSpec();
        if(spec==null||spec.getHullSize()==HullSize.FIGHTER||spec.getHints().contains(ShipTypeHints.MODULE))return false;
        var status=ship.getStatus();
        return status==null||status.getHullFraction()>0;
    }
    private static int priority(FleetMemberAPI ship){
        var variant=ship.getVariant();
        if(variant!=null&&variant.hasHullMod(HullMods.ADVANCED_GROUND_SUPPORT))return 0;
        if(variant!=null&&variant.hasHullMod(HullMods.GROUND_SUPPORT))return 1;
        var hints=ship.getHullSpec().getHints();
        if(hints.contains(ShipTypeHints.TRANSPORT))return 2;
        if(hints.contains(ShipTypeHints.LINER))return 3;
        if(hints.contains(ShipTypeHints.FREIGHTER))return 4;
        return 5;
    }
    private static SpriteAPI image(String path){
        if(path==null||path.isBlank())return null;
        try{
            SpriteAPI sprite=Global.getSettings().getSprite(path);
            if(sprite!=null&&sprite.getWidth()>0&&sprite.getHeight()>0)return sprite;
        }catch(RuntimeException error){
            Global.getLogger(Dropship.class).warn("Could not read fleet hull sprite "+path,error);
        }
        return null;
    }
    private static Dropship from(FleetMemberAPI ship){
        var spec=ship.getHullSpec();
        SpriteAPI sprite=image(ship.getSpriteOverride());
        var size=sprite==null?null:ship.getOverrideSpriteSize();
        if(sprite==null)sprite=image(spec.getSpriteName());
        if(sprite==null)return null;
        float w=sprite.getWidth(),h=sprite.getHeight();
        if(size!=null&&size.x>0&&size.y>0){w=size.x;h=size.y;}
        // Preserve the hull's proportions, including modded wide hulls.
        float scale=1/Math.max(w,h);
        String name=ship.getShipName(),hull=spec.getHullName();
        if(name==null||name.isBlank())name=hull;
        return new Dropship(ship,sprite,name,hull,w*scale,h*scale);
    }
    static List<Dropship> assign(CampaignFleetAPI fleet){
        var ships=new ArrayList<>(fleet.getFleetData().getMembersListCopy());
        ships.removeIf(s->!eligible(s));
        // Stable sort keeps fleet order for equal candidates. Don't fill spare
        // pads with warships when a transport is available.
        ships.sort(Comparator.comparingInt(Dropship::priority)
            .thenComparingDouble(s->s.getMinCrew()-s.getMaxCrew()));
        var assigned=new ArrayList<Dropship>();
        var ids=new HashSet<String>();
        for(var ship:ships){
            int role=priority(ship);
            if(!assigned.isEmpty()&&role>=4&&role!=priority(assigned.get(0).member))break;
            if(!ids.add(ship.getId()))continue;
            Dropship craft=from(ship);
            if(craft==null)continue;
            assigned.add(craft);
            if(assigned.size()==Battle.PADS||role==5)break;
        }
        return List.copyOf(assigned);
    }
}
