package dropamarine;

import java.util.Random;
import dropamarine.Battle.Base;

/** A local doctrine changes orders only. Selection must not consume battle RNG. */
enum Commander {
    AGGRESSIVE("Aggressive","Forward screens counterattack at first contact.",2,5,4),
    DEFENSIVE("Defensive","Reserves guard HQ and relieve strongpoints.",5,2,12),
    MOBILE("Mobile","Armored reserves stage centrally to cover both flanks.",3,3,6),
    ATTRITIONAL("Attritional","Guards hold cover and retake lightly held sites.",7,2,14);

    final String title,description;
    final int reaction,depth,release;
    Commander(String title,String description,int reaction,int depth,int release){
        this.title=title;this.description=description;
        this.reaction=reaction;this.depth=depth;this.release=release;
    }

    static Commander pick(Battle b,String faction){
        // Local facilities and doctrine bias the roll, including on modded worlds.
        int aggressive=4,defensive=4,mobile=4,attritional=4;
        for(var site:b.world.sites())if(!site.damaged())switch(site.id()){
            case "grounddefenses","heavybatteries" -> defensive+=site.defense();
            case "militarybase","highcommand" -> aggressive+=site.defense();
            case "patrolhq","heavyindustry","orbitalworks" -> mobile+=2;
        }
        if(b.enemyPower<120||b.militia>b.defenders/2)attritional+=4;
        if(b.world.stability()<4)attritional+=2;
        if(b.world.stability()>8)defensive+=2;
        if(b.reserve[1][2]+b.reserve[1][3]+b.reserve[1][4]>=4)mobile+=3;
        if(faction==null)faction="";
        switch(faction){
            case "pirates","luddic_path" -> aggressive+=6;
            case "hegemony","persean" -> defensive+=6;
            case "tritachyon","sindrian_diktat" -> mobile+=6;
            case "luddic_church" -> attritional+=6;
        }
        var rng=new Random(0x9e3779b97f4a7c15L*b.world.seed()+0xbf58476d1ce4e5b9L*faction.hashCode());
        int roll=rng.nextInt(aggressive+defensive+mobile+attritional);
        if(roll<aggressive)return AGGRESSIVE;
        if(roll<aggressive+defensive)return DEFENSIVE;
        return roll<aggressive+defensive+mobile?MOBILE:ATTRITIONAL;
    }

    /** Reserve rally point before contact, always an owned objective. */
    Base rally(Battle b){
        Base best=null;
        float distance=Float.MAX_VALUE;
        for(Base a:b.bases)if(a.owner==1){
            if(this==DEFENSIVE||this==ATTRITIONAL)return a;
            float d=this==AGGRESSIVE?a.x:Battle.dist(a.x,a.y,b.w*.5f,b.h*.5f);
            if(d<distance){distance=d;best=a;}
        }
        return best;
    }
}
