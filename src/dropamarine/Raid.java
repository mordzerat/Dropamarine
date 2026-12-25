package dropamarine;

import java.util.ArrayList;
import java.util.List;
import static dropamarine.Battle.*;

/** A tactical sortie. Several campaign objectives may share a single facility. */
final class Raid {
    private record Objective(int site,String name){}
    private final List<Objective> objectives=new ArrayList<>();
    private final String[] names;
    private final boolean[] secured;
    private final int[] counts;
    private int done;
    final boolean sabotage;
    boolean locked;

    Raid(int siteCount,boolean sabotage){
        names=new String[siteCount];
        secured=new boolean[siteCount];
        counts=new int[siteCount];
        this.sabotage=sabotage;
    }
    void add(int site,String displayName){
        names[site]=counts[site]++==0?displayName:names[site]+", "+displayName;
        objectives.add(new Objective(site,displayName));
    }
    boolean target(int site){return counts[site]>0;}
    boolean secured(int site){return secured[site];}
    String name(int site){return names[site];}
    int site(int objective){return objectives.get(objective).site();}
    String objectiveName(int objective){return objectives.get(objective).name();}
    boolean completed(int objective){return secured[site(objective)];}
    int total(){return objectives.size();}
    int done(){return done;}
    void check(int site,Base base){
        if(locked||!target(site)||secured(site))return;
        // Pre-existing damage gives no credit. Holding the perimeter also lets
        // the raiders plant charges without demolishing the entire facility.
        if(base.owner==0||sabotage&&(base.damage>=base.max*.5f||base.hp<=0)){
            secured[site]=true;
            done+=counts[site];
        }
    }
}
