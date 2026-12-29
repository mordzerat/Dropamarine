package dropamarine;

/** Ground versions of Starsector weapons. Damage is per trigger pull and split evenly over the burst. */
final class Weapon {
    static final int BULLET=0,PULSE=1,PLASMA=2,SHELL=3,MISSILE=4,BEAM=5,FLAME=6;
    final int id,kind,period,burst,gap,capacity;
    final String name,sound;
    /** Multipliers against armor and against infantry, then range and blast radius in cells. */
    final float damage,hard,soft,range,splash,volume;
    private Weapon(int id,String name,int kind,float damage,float hard,float soft,float range,int period,int burst,int gap,float splash,String sound,float volume){
        this(id,name,kind,damage,hard,soft,range,period,burst,gap,splash,sound,volume,0);
    }
    private Weapon(int id,String name,int kind,float damage,float hard,float soft,float range,int period,int burst,int gap,float splash,String sound,float volume,int capacity){
        this.id=id;this.name=name;this.kind=kind;this.damage=damage;this.hard=hard;this.soft=soft;this.range=range;
        this.period=period;this.burst=burst;this.gap=gap;this.splash=splash;this.sound=sound;this.volume=volume;
        this.capacity=capacity;
    }
    static final Weapon[] ALL={
        new Weapon(0,"Machine gun",BULLET,9,.8f,1,6,12,4,2,0,"light_machinegun_fire",.3f),
        new Weapon(1,"Pulse rifle",PULSE,13,1.5f,1,6.5f,17,2,4,0,"ir_pulse_laser_fire",.22f),
        new Weapon(2,"Annihilator rockets",MISSILE,95,1,.3f,8.5f,120,1,1,.9f,"annihilator_fire",.45f,2),
        new Weapon(3,"Heavy machine gun",BULLET,20,.9f,1,7,16,5,2,0,"heavy_machinegun_fire",.35f),
        new Weapon(4,"Flamethrower",FLAME,40,.55f,1,3.6f,15,5,3,.8f,null,0),
        new Weapon(5,"Heavy blaster",PLASMA,52,1.4f,.8f,7.5f,42,1,1,.6f,"heavy_blaster_fire",.4f),
        new Weapon(6,"Hellbore cannon",SHELL,85,1.15f,1,12,42,1,1,1.3f,"hellbore_fire",.5f),
        new Weapon(7,"Mark IX autocannon",BULLET,80,.95f,1,12,39,4,4,0,"autocannon_fire_mark9",.4f),
        new Weapon(8,"Coaxial gun",BULLET,14,.4f,1,7,20,5,2,0,"light_machinegun_fire",.3f),
        new Weapon(9,"Assault chaingun",BULLET,60,1.1f,.9f,11,26,8,2,0,"chaingun_fire",.35f),
        new Weapon(10,"Pulse laser",PULSE,62,1.1f,1,10.5f,26,4,4,0,"pulse_laser_fire",.35f),
        new Weapon(11,"Swarmer missiles",MISSILE,72,1,.8f,13,165,1,1,.9f,"swarmer_fire",.4f,4),
        new Weapon(12,"High intensity laser",BEAM,150,1.25f,.7f,14,50,9,3,0,null,0),
        new Weapon(13,"Plasma cannon",PLASMA,150,1,1,13,50,3,5,1.1f,"plasma_cannon_fire",.5f),
        new Weapon(14,"Harpoon missiles",MISSILE,190,1.3f,.5f,14,190,1,1,1.2f,"harpoon_fire",.5f,2),
    };
    // Support weapons never enter the ground issue pool. Orbital airbursts
    // have a separate fragmentation profile against exposed infantry.
    static final Weapon STRAFE=new Weapon(7,"Strafing run",BULLET,66,1.3f,.85f,0,1,1,1,2.1f,null,0);
    static final Weapon BOMB=new Weapon(14,"Bombing run",MISSILE,90,1.6f,.8f,0,1,1,1,3.1f,null,0);
    static final Weapon ORBITAL=new Weapon(6,"Orbital fire",SHELL,145,1,1.35f,0,1,1,1,4,null,0);
    static final Weapon HEAVY_ORBITAL=new Weapon(6,"Capital fire",SHELL,185,1,1.25f,0,1,1,1,4,null,0);
    boolean orbital(){return this==ORBITAL||this==HEAVY_ORBITAL;}
    static final float ORBITAL_FALLOFF=.95f;
    float lethalRadius(){
        return splash*(float)Math.sqrt((1-(Battle.HP[0]+Battle.ARM[0])/(damage*soft))/ORBITAL_FALLOFF);
    }
    /** Main weapons handed out to each type of unit in turn, and what it carries besides. */
    static final int[][] ISSUE={{0,1,0,0,0},{3,4,5,3},{6,7,6},{9,10},{12,13}};
    static final int[] EXTRA={2,-1,8,11,14};
    static Weapon main(int type,int seq){return ALL[ISSUE[type][seq%ISSUE[type].length]];}
    static Weapon extra(int type){return EXTRA[type]<0?null:ALL[EXTRA[type]];}
    static Weapon extra(int type,int seq){return type==0&&seq%5!=4?null:extra(type);}

    // Muzzle positions in unit radii. Both projectile origins and the renderer
    // use the same mount and side, counting rounds after the shot leaves.
    static float ahead(int type,boolean main){
        return switch(type){
            case 2 -> main?1.87f:.29f;
            case 3,4 -> main?(type==3?.99f:.95f):.23f;
            default -> main?1.37f:.8f;
        };
    }
    static float side(Battle.Unit u,boolean main){
        int type=u.type;
        if(type<2)return main?.31f:-.52f;
        if(type==2)return main?0:-.21f;
        // Damage ticks from one sustained beam all come from the same emitter.
        boolean positive=main?(u.arm.kind==BEAM?u.beamRight:(u.rounds&1)==1):(u.ordnance&1)==0;
        return (positive?1:-1)*(type==3?.57f:.55f);
    }
    static float lift(int type,boolean main){
        return switch(type){
            case 2 -> main?.072f:.20f;
            case 3 -> main?.076f:.24f;
            case 4 -> main?.073f:.31f;
            default -> main?0:.2f;
        };
    }
    /** Bullets, beams and flames land at once. Everything else has to get there. */
    boolean flies(){return kind==PULSE||kind==PLASMA||kind==SHELL||kind==MISSILE;}
    /** Cells per tick. */
    float speed(){return kind==MISSILE?.42f:kind==PLASMA?.75f:kind==SHELL?1.7f:1.25f;}
    static String kit(int type){
        StringBuilder s=new StringBuilder();
        java.util.LinkedHashSet<Integer> set=new java.util.LinkedHashSet<>();
        for(int i:ISSUE[type])set.add(i);
        for(int i:set)s.append(s.length()==0?"":" / ").append(ALL[i].name);
        if(type<2)return s+(type==0?"    /    2 rockets per 5 marines":"")
            +"    /    1 anti-armor drone per "+ArmorDrone.issue(type);
        Weapon w=extra(type);
        if(w==null)return s.toString();
        return s+" + "+(w.capacity==0?"":w.capacity+" ")+w.name;
    }
    /** One round, drawn on its way to the target. */
    static final class Round {
        Weapon w;
        float x,y,ex,ey,lean;
        int team,type,born=-99,eta,left,target=-1,targetId;
        boolean blast;
        Battle.Base base;
        Battle.Unit emitter;
    }
    // Everything else worth hearing, numbered after the weapons.
    static final int BURST=20,BLAST=21,FUEL=22,COLLAPSE=23;
    record Noise(int kind,float x,float y){}
}
