package dropamarine;

import java.util.*;

/** Fixed-step, campaign-independent ground battle. Coordinates are in street grid cells. */
public final class Battle {
    public static final int CAP=1000, HZ=30, MAX=5;
    public static final String[] NAME={"Marine","Heavy infantry","Tank","Assault mech","Heavy mech"};
    static final int[] MEN={1,1,3,1,2}, GUNS={0,1,5,10,20}, DP={1,2,10,15,30},
        HP={100,180,800,1200,2500}, ARM={1,4,12,16,25};
    // One cell is about 3.3 metres. A marine is under a metre wide, a tank just over six metres long,
    // a landing pad fifty, and the spaceport close to two hundred.
    /** Depth of the landing zone on the west edge, and the centre line of its three pads. */
    static final int ZONE=22,PAD=11,PADS=3;
    // Visible radius and soft formation spacing in cells. Legs can overhang the chassis.
    static final float[] RADIUS={.135f,.165f,.8f,1.05f,1.3f};
    static final float[] SPACE={.23f,.27f,1.45f,1.55f,1.75f};
    static final float[] SPEED={3.4f,3.1f,3.5f,2.8f,2.4f};
    // Handling. Top turn rate of the hull and of the turret or torso in radians per second, then
    // acceleration in cells per second squared (brakes are twice as strong), and the distance
    // covered by one full stride. For a tank that is the length of one tread mark.
    static final float[] TURN={12,10,2.3f,3.2f,2.5f}, AIM={14,12,3.4f,4.6f,3.5f};
    static final float[] ACCEL={24,20,5.5f,7,5}, STRIDE={1,1,.3f,1.4f,1.7f};
    /** Share of the damage that reaches infantry behind cover. */
    static final float COVER=.6f;
    static final int MOVE=1, ATTACK_MOVE=2, HOLD=3, FOCUS=4;
    static final int RUNNING=0, WON=1, LOST=2, RETREAT=3;
    public record Site(String id,String name,int defense,boolean damaged){}
    static final int STATION=8;
    public record World(String name,int size,int seed,int biome,float stability,List<Site> sites){
        boolean station(){return biome==STATION;}
    }
    static class Base {
        final Site site;
        // Half size of the building itself, and of the walled compound around it.
        final int x,y,w,h,max,wide,deep;
        int hp,owner=1,flash,jammedUntil;
        float capture=1,damage,tx,ty;
        boolean taken,contested;
        Base(Site s,int x,int y,int w,int h,int wide,int deep){
            this.wide=wide;this.deep=deep;
            site=s;this.x=x;this.y=y;this.w=w;this.h=h;
            max=1200+600*s.defense;hp=s.damaged?max/2:max;
        }
        int disruption(){
            if(hp<=0)return 180;
            float ratio=damage/max;
            return ratio>=1?180:ratio>.75f?90:ratio>.50f?60:ratio>.25f?30:ratio>.10f?15:0;
        }
    }
    static class Unit {
        boolean militia,reversing;
        int jammedUntil,evade=-1,evadeUntil,droneReady,decoyReady;
        ArmorDrone drone;
        int focusId, id,team,type,hp,order,goal,target=-1,delay,flash,group,manual=-1;
        float x,y,px,py,tx,ty;
        // Heading of the chassis or legs, and of the weapon. Each has its own turning speed.
        float hull,angle,phull,pangle,spin,swing;
        float course,speed,pace,ride,pride;
        // Accumulated hull yaw for independently moving left and right tracks.
        float turn,pturn;
        // Smoothed push from neighbours and the current point to steer for.
        float sx,sy,wx,wy,avoid;
        boolean guided,routed,formationChecked;
        // A point to pass on the way to the goal, or -1. Sends the wings of a large force round the flanks.
        int via=-1;
        // Cell this trooper is running to for cover, or -1. Shielded while something solid faces the enemy.
        int hide=-1;
        boolean shielded;
        Unit leader;
        float flankOffset,trailOffset,march=1;
        int idle=99,rounds,stall;
        // Main and secondary weapon, the rest of a burst, and what it is aimed at.
        Weapon arm,extra,lastWeapon;
        boolean beamRight;
        int burst,beat,burst2,beat2,delay2,fired=-999,mark=-1,markId;
        int mark2=-1,markId2,fired2=-999,ordnance,launched=-999,nextMissile;
        Base markBase;
        // Damage below one full point adds up here.
        float chip;
        boolean selected;
        ArrayDeque<int[]> queue;
        Field field;
        FloorPlan garrison;
        Breach breach;
        int post;

        void assign(int dest,int mode,int focus,boolean append){
            if(append && (order!=HOLD||breach!=null)){
                if(queue==null)queue=new ArrayDeque<>();
                if(queue.size()<24) queue.add(new int[]{dest,mode,focus,focusId,-1});
                return;
            }
            if(queue!=null)queue.clear();
            begin(dest,mode,focus);
        }
        void begin(int dest,int mode,int focus){
            breach=null;reversing=false;
            leader=null;march=1;avoid=0;formationChecked=false;
            garrison=null;goal=dest;order=mode;manual=focus;target=-1;field=null;guided=false;via=hide=-1;
        }
        void arrived(){
            if(queue!=null&&!queue.isEmpty()){
                int[] a=queue.remove();focusId=a[3];begin(a[0],a[1],a[2]);
            }else if(garrison!=null){order=HOLD;field=null;guided=false;}else begin(goal,HOLD,-1);
        }
    }
    final World world;
    Raid raid;
    final Withdrawal withdrawal=new Withdrawal();
    final ArmorAssault armorAssault=new ArmorAssault();
    final DefenseMemory history=new DefenseMemory();
    final Command command;
    final List<FloorPlan> plans=new ArrayList<>();
    final FloorPlan[] inside;
    final byte[] east,south,furniture;
    final boolean[] threshold;
    final int[] reserved;
    FloorPlan building(int p){return inside[p];}
    byte edge(int p,int q){
        return q==p+1?east[p]:q==p-1?east[q]:q>p?south[p]:south[q];
    }
    boolean passage(int p,int q){
        byte e=edge(p,q);return e==0||e==FloorPlan.DOOR;
    }
    void enter(Unit u,FloorPlan plan,boolean queued){
        enter(u,plan,queued,-1);
    }
    void enter(Unit u,FloorPlan plan,boolean queued,int via){
        int q=u.type<2?plan.post(this,u):nearest(cell(u.team==0?plan.x-2:plan.x+plan.w+1,plan.y+plan.h/2),true);
        boolean deferred=queued&&(u.order!=HOLD||u.breach!=null);
        u.assign(q,ATTACK_MOVE,u.type<2?-2:-1,queued);
        if(u.type<2&&!deferred){u.via=via;startEntry(u,false);}
    }
    void startEntry(Unit u,boolean deferred){
        u.garrison=inside[u.goal];u.manual=-1;
        // Other orders can claim a queued window before the squad arrives.
        u.post=deferred&&u.garrison!=null?u.garrison.post(this,u):u.goal;
        if(u.garrison!=null)new Breach(this,u,u.garrison);
    }
    void collapse(FloorPlan f){
        if(f==null)return;
        for(Unit u:units)if(u!=null&&u.hp>0){
            if(inside[cell(u.x,u.y)]==f)hit(u,85);
            if(u.garrison==f){
                if(u.breach!=null){u.goal=u.post;u.order=ATTACK_MOVE;u.guided=false;u.field=null;}
                u.garrison=null;u.breach=null;
            }
        }
        for(int j=f.y;j<f.y+f.h;j++)for(int i=f.x;i<f.x+f.w;i++){
            int p=slot(i,j);inside[p]=null;furniture[p]=0;
            if(i>f.x||inside[p-1]==null)east[p-1]=0;
            if(j>f.y||inside[p-w]==null)south[p-w]=0;
            if(i==f.x+f.w-1&&inside[p+1]==null)east[p]=0;
            if(j==f.y+f.h-1&&inside[p+w]==null)south[p]=0;
        }
        plans.remove(f);
    }
    final int w,h;
    final Random rng;
    final List<Base> bases=new ArrayList<>();
    final FleetSupport support=new FleetSupport();
    int casualties;
    // Low obstacles. Infantry walks round them and armor drives over them.
    final byte[] soft;
    final int[] debris,blocks,head,next=new int[CAP],corpse;
    // Cells armor and infantry can stand on and also reach from the landing zone.
    final boolean[] wide,foot,rock;
    final Unit[] units=new Unit[CAP];
    final int[][] reserve=new int[2][MAX],loss=new int[2][MAX];
    final int[] active=new int[2],used=new int[2],kills=new int[2];
    final float[] morale={100,100};
    final int men,guns,food,enemyPower;
    int operationsBonus,preparedness;
    final int defenders,infantry,militia;
    final float militiaStrength;
    int militiaLost;
    private int militiaProgress;
    // Count across waves and airdrops so splitting the landing never yields extra drones.
    private final int[][] droneIssue=new int[2][2];
    final int shipCount;
    private final int[] unloaded=new int[PADS];
    int waveUnits;
    int landed,committed,eaten,tick,state,share,seq,shots,aiWaves;
    Scenery scenery;
    int blasts;
    boolean started;
    String notice="";
    final Map<Integer,Field> fields=new LinkedHashMap<>(64,.75f,true){
        protected boolean removeEldestEntry(Map.Entry<Integer,Field> e){return size()>64;}
    };
    public Battle(World world,int men,int guns,int food,int[] garrison){
        this(world,men,guns,food,garrison,PADS);
    }
    Battle(World world,int men,int guns,int food,int[] garrison,int shipCount){
        this(world,men,guns,food,garrison,shipCount,0,1);
    }
    Battle(World world,int men,int guns,int food,int[] garrison,int shipCount,int militia,float militiaStrength){
        if(shipCount<0||shipCount>PADS)throw new IllegalArgumentException("Invalid number of landing ships");
        this.shipCount=shipCount;
        this.world=world;this.men=men;this.guns=guns;this.food=food;
        reserve[1]=garrison.clone();
        defenders=personnel(garrison);infantry=garrison[0];
        this.militia=militia;this.militiaStrength=militiaStrength;
        enemyPower=power(garrison)-militia+Math.round(militia*militiaStrength);
        morale[1]=Math.min(100,75+5*world.stability);
        int cols=Math.max(4,world.size);
        w=Math.max(44+cols*26,60+world.sites.size()*15);h=108+Math.max(0,world.size-3)*6;
        soft=new byte[w*h];blocks=new int[w*h];head=new int[w*h];wide=new boolean[w*h];foot=new boolean[w*h];corpse=new int[w*h];debris=new int[w*h];
        inside=new FloorPlan[w*h];east=new byte[w*h];south=new byte[w*h];furniture=new byte[w*h];
        rock=new boolean[w*h];Arrays.fill(head,-1);
        threshold=new boolean[w*h];reserved=new int[w*h];
        rng=new Random(world.seed);
        build();command=new Command(this);
        updateShare();
    }
    static int power(int[] army){
        int v=0;for(int i=0;i<MAX;i++)v+=army[i]*DP[i];return v;
    }
    static int personnel(int[] army){
        int v=0;for(int i=0;i<MAX;i++)v+=army[i]*MEN[i];return v;
    }
    int slot(int x,int y){return y*w+x;}
    int cell(float x,float y){return slot(Math.max(0,Math.min(w-1,(int)x)),Math.max(0,Math.min(h-1,(int)y)));}
    static float sq(float x){return x*x;}
    static float wrap(float a){
        a%=2*(float)Math.PI;
        return a>Math.PI?a-2*(float)Math.PI:a<-Math.PI?a+2*(float)Math.PI:a;
    }
    /** Turning speed for the next tick. Winds up, runs at the limit, and slows down before the mark. */
    static float steer(float rate,float error,float limit){
        limit/=HZ;
        return rate+(Math.max(-limit,Math.min(limit,error*.17f))-rate)*.4f;
    }
    static float dist(float x,float y,float a,float b){return sq(x-a)+sq(y-b);}
    // Only collision queries use cells. Site placement is continuous across districts.
    record Feature(int x,int y,int rx,int ry,boolean rocks){}
    final List<Feature> features=new ArrayList<>();
    boolean vacant(int x,int y,int rx,int ry,int clearance){
        if(x-rx<ZONE||x+rx>w-14||y-ry<4||y+ry>h-4)return false;
        for(Feature f:features)if(Math.abs(x-f.x)<rx+f.rx+clearance&&Math.abs(y-f.y)<ry+f.ry+clearance)return false;
        for(Base a:bases)if(Math.abs(x-a.x)<rx+a.wide+3&&Math.abs(y-a.y)<ry+a.deep+3)return false;
        return true;
    }
    float padY(int j){return h*(.2f+.3f*j);}
    // One ship takes the center. A pair separates onto the outer pads.
    int padForShip(int slot){return shipCount==1?1:shipCount==2?slot*2:slot;}
    // Half sizes of building and compound for each kind of site, see Theater.kind.
    static final int[][] PLAN={{9,7,17,15},{5,5,13,13},{5,5,13,13},{7,5,28,14},{7,6,15,14},{6,5,14,13},{5,5,14,13},{6,6,14,14},{7,6,15,14},{7,6,15,14},{6,6,14,14},{5,5,13,13}};
    /** Distance of the service lanes from the building walls. */
    static final int LANE=2;
    void stamp(int x,int y,int rx,int ry,int id){
        for(int j=y-ry;j<y+ry;j++)Arrays.fill(blocks,slot(x-rx,j),slot(x+rx,j),id);
    }
    void build(){
        Random layout=new Random(world.seed*7717L+3);
        int n=world.sites.size();
        for(int attempt=0;attempt<16;attempt++){
            bases.clear();
            // Crowded colonies build smaller.
            float fit=attempt<5?1:attempt<9?.8f:attempt<13?.64f:.5f;
            for(int i=0;i<n;i++){
                Site site=world.sites.get(i);
                int[] plan=PLAN[Theater.kind(site,i)];
                int rx=Math.max(3,Math.round(plan[0]*fit)),ry=Math.max(3,Math.round(plan[1]*fit));
                int wide=Math.max(rx+5,Math.round(plan[2]*fit)),deep=Math.max(ry+5,Math.round(plan[3]*fit));
                int x=0,y=0;
                float best=Float.MAX_VALUE;
                // Headquarters overlooks the far approach. Other sites form a pair of
                // industrial districts with one or two isolated outposts.
                float ax=i==0?w*.79f:i%3==1?w*.36f:w*.59f;
                float ay=i==0?h*.47f:i%3==1?h*.33f:h*.69f;
                if((world.seed&1)==1)ay=h-ay;
                if(i==2)ay=h*.8f;
                if(i==3)ay=h*.18f;
                search:for(int j=0;j<700;j++){
                    int u=ZONE+3+layout.nextInt(w-ZONE-14),v=4+layout.nextInt(h-8);
                    if(u-wide<ZONE+3||u+wide>w-14||v-deep<4||v+deep>h-4)continue;
                    float score=dist(u,v,ax,ay)*.38f+layout.nextFloat()*350,nearest=Float.MAX_VALUE;
                    for(Base a:bases){
                        if(Math.abs(u-a.x)<wide+a.wide+5&&Math.abs(v-a.y)<deep+a.deep+5)continue search;
                        nearest=Math.min(nearest,dist(u,v,a.x,a.y));
                    }
                    if(i>0)score+=Math.abs(nearest-sq(i%4==0?48:38))*.36f;
                    if(score<best){best=score;x=u;y=v;}
                }
                if(x==0)break;
                bases.add(new Base(site,x,y,rx,ry,wide,deep));
            }
            if(bases.size()==n)break;
        }
        if(bases.size()!=n)throw new IllegalArgumentException("No safe industry layout");
        for(int i=0;i<n;i++){Base a=bases.get(i);stamp(a.x,a.y,a.w,a.h,i+1);}
        Terrain.populate(this,layout);
        for(Base a:bases)new FloorPlan(this,a.x,a.y,a.w,a.h);
        for(Feature a:features)if(!a.rocks)new FloorPlan(this,a.x,a.y,a.rx,a.ry);
        clearances();
        Field test=new Field(slot(5,h/2),true);
        for(Base b:bases)if(test.d[approach(b)]<0)throw new IllegalArgumentException("Unreachable "+b.site.id);
    }
    void clearances(){
        for(int i=plans.size()-1;i>=0;i--)if(blocks[plans.get(i).center]==0)collapse(plans.get(i));
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            boolean ok=x>0&&y>0&&x<w-1&&y<h-1;
            for(int j=-1;ok&&j<=1;j++)for(int i=-1;i<=1;i++)if(blocks[slot(x+i,y+j)]!=0){ok=false;break;}
            int p=slot(x,y);wide[p]=ok;foot[p]=(blocks[p]==0||inside[p]!=null&&furniture[p]==0)&&soft[p]==0;
            if(blocks[p]!=-1)rock[p]=false;
        }
        for(boolean big:new boolean[]{true,false}){
            // Sealed corners would swallow orders, so nobody can be sent there.
            boolean[] map=big?wide:foot;
            int[] d=new Field(slot(5,h/2),big).d;
            for(int i=0;i<d.length;i++)map[i]&=d[i]>=0;
        }
        fields.clear();
        for(Unit u:units)if(u!=null)u.field=null;
    }
    int approach(Base b){return slot(b.x-b.w-2,b.y);}
    boolean open(int p,boolean big){return big?wide[p]:foot[p];}
    int nearest(int p,boolean big){
        if(open(p,big))return p;
        int x=p%w,y=p/w;
        for(int r=1;r<Math.max(w,h);r++)
            for(int j=-r;j<=r;j++)for(int i=-r;i<=r;i++){
                if(Math.abs(i)!=r&&Math.abs(j)!=r)continue;
                int q=cell(x+i,y+j);if(open(q,big))return q;
            }
        return slot(4,h/2);
    }
    final int[] bfs=new int[65536];
    final class Field {
        final int[] d=new int[w*h];
        final int goal;
        Field(int target,boolean big){this(target,big,null);}
        Field(int target,boolean big,FloorPlan room){
            goal=nearest(target,big);
            Arrays.fill(d,-1);int end=0;
            int[] queue=d.length<=bfs.length?bfs:new int[d.length];
            queue[end++]=goal;d[goal]=0;
            for(int i=0;i<end;i++){
                int p=queue[i],x=p%w;
                for(int j=0;j<4;j++){
                    if((j==0&&x==0)||(j==1&&x==w-1))continue;
                    int q=p+(j==0?-1:j==1?1:j==2?-w:w);
                    if(q>=0&&q<d.length&&d[q]<0&&open(q,big)&&(room==null||inside[q]==room)&&(big||passage(p,q))){
                        d[q]=d[p]+1;queue[end++]=q;
                    }
                }
            }
        }
    }
    Field path(int goal,boolean big){
        int key=goal*2+(big?1:0);
        Field f=fields.get(key);
        if(f==null){f=new Field(goal,big);fields.put(key,f);}
        return f;
    }
    /** Rough fighting value of everything the fleet could land, in deployment points. */
    int strength(){
        int crew=(int)Math.min(men,food*10L),gear=guns,value=0;
        // Two assault mechs equal one heavy mech in crew, arms and DP. Tanks
        // give the same gain per armament but need more crew, so use them next.
        for(int type=3;type>=1;type--){
            int count=Math.min(crew/MEN[type],gear/GUNS[type]);
            crew-=count*MEN[type];
            gear-=count*GUNS[type];
            value+=count*DP[type];
        }
        return Math.max(0,value+crew*DP[0]+operationsBonus);
    }
    int defense(){return enemyPower+preparedness;}
    int strengthAdvantage(){
        int force=strength(),enemy=defense();
        return Math.round(65f*(force-enemy)/Math.max(1,force+enemy));
    }
    void updateShare(){
        int control=0;for(Base b:bases)control+=b.owner==0?1:b.owner==1?-1:0;
        share=Math.max(400,Math.min(600,500+strengthAdvantage()+Math.round(55f*control/bases.size())));
    }
    int limit(int team){return team==0?share:1000-share;}
    int count(){return active[0]+active[1];}
    int foodFor(int extra){return (landed+extra+9)/10-eaten;}
    /** Maximum armor DP for the next wave. Equal totals favor a balanced mix. */
    int[] armorPlan(){
        int[] plan=new int[MAX];
        int room=share-used[0],slots=CAP-count(),gear=guns-committed;
        int crew=(int)Math.min(men,food*10L)-landed;
        if(state!=RUNNING||shipCount==0||room<DP[2]||slots<=0||crew<=0||gear<GUNS[2]||withdrawal.active)return plan;
        int maxTanks=Math.min(Math.min(room/DP[2],slots),Math.min(gear/GUNS[2],crew/MEN[2]));
        int best=0,spread=Integer.MAX_VALUE;
        for(int tanks=0;tanks<=maxTanks;tanks++){
            int tankDP=tanks*DP[2],free=slots-tanks;
            // A heavy costs exactly two assault mechs but occupies only one slot.
            int mechs=Math.min(Math.min((room-tankDP)/DP[3],2*free),
                Math.min((gear-tanks*GUNS[2])/GUNS[3],(crew-tanks*MEN[2])/MEN[3]));
            int total=tankDP+mechs*DP[3];
            if(total<best)continue;
            // Split mech DP evenly, packing extra pairs into heavies if space is tight.
            int heavy=Math.max(mechs-free,(mechs+2)/4),assault=mechs-2*heavy;
            int assaultDP=assault*DP[3],heavyDP=heavy*DP[4];
            int score=tankDP*tankDP+assaultDP*assaultDP+heavyDP*heavyDP;
            if(total==best&&score>=spread)continue;
            plan[2]=tanks;plan[3]=assault;plan[4]=heavy;
            best=total;spread=score;
        }
        return plan;
    }
    int capacity(int team,int type){
        if(withdrawal.active)return 0;
        if(team==0&&shipCount==0)return 0;
        int size=Math.min(CAP-count(),Math.max(0,(limit(team)-used[team])/DP[type]));
        if(team==1)return Math.min(size,reserve[1][type]);
        size=Math.min(size,Math.min(men-landed,food*10-landed)/MEN[type]);
        if(GUNS[type]>0)size=Math.min(size,(guns-committed)/GUNS[type]);
        return Math.max(0,size);
    }
    int deploy(int team,int type,int amount){
        return deploy(team,type,amount,null);
    }
    // Forward drops use the same personnel, food, DP and casualty accounting.
    // They never move the pad cursors or change a normal reinforcement wave.
    int airdrop(int[] cells){
        return deploy(0,0,cells.length,cells);
    }
    private int deploy(int team,int type,int amount,int[] cells){
        if(state!=RUNNING)return 0;
        int n=Math.max(0,Math.min(capacity(team,type),amount)),requested=n;
        for(int i=0;i<CAP&&n>0;i++)if(units[i]==null||units[i].hp<=0){
            Unit u=units[i]=new Unit();
            u.team=team;u.type=type;u.hp=HP[type];u.id=++seq;u.arm=Weapon.main(type,u.id);u.extra=Weapon.extra(type,u.id);
            if(u.extra!=null)u.ordnance=u.extra.capacity;
            // Distribute local militia across waves, including single replacements.
            if(team==1&&type==0&&militia>0){
                militiaProgress+=militia;
                if(militiaProgress>=infantry){u.militia=true;militiaProgress-=infantry;}
            }
            if(type<2&&!u.militia&&++droneIssue[team][type]%ArmorDrone.issue(type)==0)u.drone=new ArmorDrone();
            u.delay=rng.nextInt(firePeriod(u));
            u.delay2=u.extra==null?0:type==0?u.id*17%HZ:rng.nextInt(u.extra.period);
            if(cells!=null){
                int p=cells[requested-n];
                u.x=u.px=p%w+.5f;u.y=u.py=p/w+.5f;
            }else if(team==0){
                // Only occupied pads unload. Enemy deployments never shift the next ship.
                int slot=waveUnits++%shipCount,rows=shipCount==1?34:22;
                int pos=(unloaded[slot]++*137+rows*9+9)%(18*rows);
                u.x=u.px=2.5f+pos%18;u.y=u.py=(int)padY(padForShip(slot))-(rows-1)*.5f+pos/18;
            }else{
                int pos=(seq*137)%(10*(h-8));
                u.x=u.px=w-2.5f-pos%10;u.y=u.py=4.5f+pos/10;
            }
            if(type>=2)ArmorTraffic.unload(this,u);
            u.hull=u.angle=u.phull=u.pangle=team==0?0:(float)Math.PI;
            u.begin(cell(u.x,u.y),HOLD,-1);
            active[team]++;used[team]+=DP[type];
            if(team==0){landed+=MEN[type];committed+=GUNS[type];eaten=(landed+9)/10;started=true;}
            else reserve[team][type]--;
            command.deploy(u);n--;
        }
        return requested-n;
    }
    void reinforce(){
        if(withdrawal.active)return;
        // A large reserve should bring a combined force even when armor alone fills the cap.
        int room=limit(1)-used[1],total=power(reserve[1]);
        if(room>0&&total>room)for(int k=MAX-1;k>=0;k--)
            deploy(1,k,(int)((long)reserve[1][k]*room/total));
        for(int k=MAX-1;k>=0;k--)deploy(1,k,reserve[1][k]);
        if(aiWaves==0)command.deployGarrison();
        aiWaves++;
    }
    void indexUnits(){
        Arrays.fill(head,-1);
        for(int i=0;i<CAP;i++){
            Unit u=units[i];if(u==null||u.hp<=0)continue;
            int c=cell(u.x,u.y);next[i]=head[c];head[c]=i;
        }
    }
    void index(){
        indexUnits();
        for(int i=0;i<flying.size();i++){
            Weapon.Round r=flying.get(i);
            if(r.w.kind==Weapon.MISSILE&&r.w.id!=2&&r.target>=0){
                Unit v=units[r.target];
                if(v!=null&&v.id==r.targetId&&v.hp>0){r.ex=v.x;r.ey=v.y;}
            }
            if(--r.left>0)continue;
            flying.set(i,flying.get(flying.size()-1));flying.remove(flying.size()-1);i--;
            strike(r);
        }
    }
    final List<Weapon.Round> flying=new ArrayList<>();
    final Weapon.Round[] tracers=new Weapon.Round[4096];
    int tracer;
    /** What there is to hear since the last frame. */
    final List<Weapon.Noise> noises=new ArrayList<>();
    void noise(int kind,float x,float y){if(noises.size()<96)noises.add(new Weapon.Noise(kind,x,y));}
    /** Traverse exactly the edges a ray crosses. A diagonal cannot see through a corner. */
    boolean sight(float x,float y,float ex,float ey){
        return sight(x,y,ex,ey,false);
    }
    /** An order to shell a building may target its walls but cannot bypass a ridge. */
    boolean sight(float x,float y,float ex,float ey,boolean demolition){
        int p=cell(x,y),end=cell(ex,ey);
        int dx=ex>x?1:-1,dy=ey>y?w:-w;
        float ax=Math.abs(ex-x),ay=Math.abs(ey-y);
        float tx=(dx>0?p%w+1-x:x-p%w)*ay,ty=(dy>0?p/w+1-y:y-p/w)*ax;
        while(p!=end){
            if(p%w==end%w||p/w!=end/w&&ty<tx){
                if(!demolition&&edge(p,p+dy)==FloorPlan.WALL)return false;
                p+=dy;ty+=ax;
            }else{
                if(tx==ty&&p/w!=end/w&&(rock[p+dy]||!demolition&&
                        (edge(p,p+dy)==FloorPlan.WALL||edge(p+dy,p+dy+dx)==FloorPlan.WALL)))return false;
                if(!demolition&&edge(p,p+dx)==FloorPlan.WALL)return false;
                p+=dx;tx+=ay;
            }
            if(demolition?rock[p]:blocks[p]!=0&&inside[p]==null)return false;
        }
        return true;
    }
    /** Axis-aligned footprint. Testing both sides of each seam also catches wall ends. */
    boolean fits(float x,float y,float r){
        int a=cell(x-r,y-r),b=cell(x+r,y-r),c=cell(x-r,y+r),d=cell(x+r,y+r);
        return foot[a]&&foot[b]&&foot[c]&&foot[d]&&
            (a==b||passage(a,b)&&passage(c,d))&&(a==c||passage(a,c)&&passage(b,d));
    }
    boolean clear(float x,float y,float ex,float ey,boolean big){
        float dx=ex-x,dy=ey-y;
        int n=(int)((big?2:4)*Math.sqrt(dx*dx+dy*dy))+1;
        for(int i=1;i<=n;i++){
            float px=x+dx*i/n,py=y+dy*i/n;
            if(big?!wide[cell(px,py)]:!fits(px,py,.19f))return false;
        }
        return true;
    }
    private final int[] trail=new int[10];
    /** Pick a point well ahead on the route, so units cut corners in one curve instead of cell by cell. */
    void guide(Unit u,int p,boolean big){
        if(u.leader!=null&&u.leader.hp>0&&u.leader.speed>.6f&&inside[p]==null&&u.field.d[p]>8){
            Unit lead=u.leader;
            float x=(float)Math.cos(lead.hull),y=(float)Math.sin(lead.hull);
            float reach=2.2f-u.trailOffset;
            float ax=lead.x+x*reach-y*u.flankOffset,ay=lead.y+y*reach+x*u.flankOffset;
            // Fall back to the shared path at corners, bottlenecks or when ahead of the leader.
            if(dist(u.x,u.y,ax,ay)<64&&(ax-u.x)*x+(ay-u.y)*y>.4f
                    &&inside[cell(ax,ay)]==null&&clear(u.x,u.y,ax,ay,big)){
                u.wx=ax;u.wy=ay;u.guided=true;return;
            }
        }
        int[] d=u.field.d;
        int goal=u.field.goal;
        float gx=goal%w+.5f,gy=goal/w+.5f,dx=gx-u.x,dy=gy-u.y,run=0;
        float far=(float)Math.sqrt(dx*dx+dy*dy),reach=Math.min(far,12);
        u.guided=true;
        for(float t=0;t<reach;run=t){
            t=Math.min(reach,t+.5f);
            int q=cell(u.x+dx/far*t,u.y+dy/far*t);
            if(d[q]<0||d[q]>d[p])break;
            p=q;
        }
        if(far>0&&run>=Math.min(reach,big?6:3)&&(big||clear(u.x,u.y,u.x+dx/far*run,u.y+dy/far*run,false))){u.wx=u.x+dx/far*run;u.wy=u.y+dy/far*run;return;}
        p=cell(u.x,u.y);
        // Break equal-cost detours consistently. A few pixels of motion
        // across the centerline mustn't flip the route around a barricade.
        if(p%w==goal%w)dx=0;
        if(p/w==goal/w)dy=0;
        int n=0;
        for(;n<trail.length&&d[p]>0;n++){
            int x=p%w,y=p/w,best=p;
            float line=0;
            for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++){
                if(x+i<0||y+j<0||x+i>=w||y+j>=h)continue;
                int q=p+i+j*w;
                if(d[q]<0||d[q]>d[best]||d[q]>=d[p])continue;
                if(i*j!=0&&(!open(p+i,big)||!open(p+j*w,big)))continue;
                if(!big&&(i*j==0?!passage(p,q):!passage(p,p+i)||!passage(p,p+j*w)||!passage(p+i,q)||!passage(p+j*w,q)))continue;
                float along=i*dx+j*dy;
                if(d[q]==d[best]&&along<=line)continue;
                best=q;line=along;
            }
            trail[n]=p=best;
        }
        for(n--;n>0;n=n*2/3)if(clear(u.x,u.y,trail[n]%w+.5f,trail[n]/w+.5f,big))break;
        int next=trail[Math.max(0,n)];
        if(!big&&n==0&&!clear(u.x,u.y,next%w+.5f,next/w+.5f,false)&&dist(u.x,u.y,(int)u.x+.5f,(int)u.y+.5f)>.06f)next=cell(u.x,u.y);
        u.wx=next%w+.5f;u.wy=next/w+.5f;
    }
    /** True when a wall, vehicle or other object stands right in front of a position, seen from a threat. */
    boolean covered(float x,float y,float fx,float fy){
        float dx=fx-x,dy=fy-y,d=(float)Math.sqrt(dx*dx+dy*dy);
        if(d<2.2f)return false;
        for(float t=.75f;t<1.6f;t+=.7f){
            int q=cell(x+dx/d*t,y+dy/d*t);
            if(soft[q]==1||furniture[q]!=0||blocks[q]!=0&&inside[q]==null)return true;
            int a=cell(x,y);
            if(inside[a]!=null&&inside[a]!=inside[q])return true;
        }
        return Terrain.shoulder(this,x,y,dx/d,dy/d);
    }
    /** Reward cover that still works if the threat shifts a cell to either side. */
    float coverScore(float x,float y,float tx,float ty){
        if(!covered(x,y,tx,ty))return 0;
        float d=(float)Math.sqrt(dist(x,y,tx,ty)),dx=(tx-x)/d,dy=(ty-y)/d;
        return 7+(covered(x,y,tx-dy,ty+dx)?2:0)+(covered(x,y,tx+dy,ty-dx)?2:0);
    }
    void seek(Unit u,Unit v){
        u.shielded=covered(u.x,u.y,v.x,v.y);
        if(u.garrison!=null||u.shielded||u.hide>=0)return;
        int span=u.order==HOLD?2:3,x=(int)u.x,y=(int)u.y;
        float best=0;
        for(int j=Math.max(0,y-span);j<=Math.min(h-1,y+span);j++)for(int i=Math.max(0,x-span);i<=Math.min(w-1,x+span);i++){
            int q=slot(i,j);
            float d=dist(u.x,u.y,i+.5f,j+.5f);
            if(d>=sq(span+.8f)||head[q]>=0||!open(q,false)||dist(i+.5f,j+.5f,v.x,v.y)>sq(u.arm.range-.4f))continue;
            float score=coverScore(i+.5f,j+.5f,v.x,v.y)-.55f*d;
            if(score<=best||!sight(i+.5f,j+.5f,v.x,v.y)||!clear(u.x,u.y,i+.5f,j+.5f,false))continue;
            best=score;u.hide=q;
        }
        u.stall=0;
    }
    /** Share one approach field, then fan out using only the interior subgraph. */
    Field route(Unit u,int p){
        if(u.via>=0)return path(u.via,u.type>=2);
        if(u.breach!=null&&(u.breach.stage==Breach.Stage.APPROACH||inside[p]!=u.garrison))return path(u.goal,false);
        if(u.garrison==null)return path(u.goal,u.type>=2);
        if(inside[p]!=u.garrison)return path(u.garrison.center,false);
        Field f=fields.get(~u.goal);
        if(f==null){f=new Field(u.goal,false,u.garrison);fields.put(~u.goal,f);}
        return f;
    }
    private final ArmorTraffic traffic=new ArmorTraffic();
    void move(Unit u,boolean walking){
        boolean big=u.type>=2;
        if(big&&walking&&!u.formationChecked&&u.order==MOVE&&u.via<0&&!withdrawal.active)
            ArmorFormation.spreadShared(this,u);
        int p=cell(u.x,u.y),x=p%w,y=p/w;
        // Soft separation, capped even when multiple waves share a landing cell.
        float sx=0,sy=0;int budget=16;
        // Has to cover the widest spacing below, or neighbours blink in and out at cell borders.
        int reach=big?6:2;
        if(big)traffic.reset();
        boolean parked=false,blocked=false;
        for(int j=Math.max(0,y-reach);j<=Math.min(h-1,y+reach)&&budget>0;j++)
            for(int i=Math.max(0,x-reach);i<=Math.min(w-1,x+reach)&&budget>0;i++)
                for(int k=head[slot(i,j)];k>=0&&budget>0;k=next[k]){
                    Unit v=units[k];
                    // Infantry gets out of the way of armor, never the reverse.
                    if(v==u||v.hp<=0||big&&v.type<2)continue;
                    float dx=u.x-v.x,dy=u.y-v.y,rr=dx*dx+dy*dy;
                    if(big&&rr<49)traffic.add(v);
                    float span=Math.min(reach,SPACE[u.type]+SPACE[v.type]);
                    if(rr>=span*span)continue;
                    budget--;
                    if(v.team==u.team&&v.order==HOLD){
                        blocked=true;
                        if(v.goal==u.goal)parked=true;
                    }
                    if(rr<.0001f){sx+=u.id<v.id?-.5f:.5f;continue;}
                    float strength=(span/(float)Math.sqrt(rr)-1)*4.8f;
                    sx+=dx*strength;sy+=dy*strength;
                }
        float push=(float)Math.sqrt(sx*sx+sy*sy);
        if(push>1){sx/=push;sy/=push;}
        u.sx+=(sx-u.sx)*.25f;u.sy+=(sy-u.sy)*.25f;
        if(u.hide>=0){
            // A short dash straight to cover. Give up when someone else is in the way.
            u.wx=u.hide%w+.5f;u.wy=u.hide/w+.5f;
            if(dist(u.x,u.y,u.wx,u.wy)<.05f||++u.stall>45){u.hide=-1;u.stall=0;u.guided=false;walking=false;}
        }else if(walking){
            if(u.field==null||u.garrison!=null&&u.via<0&&
                    (u.field.d[p]<0||inside[p]==u.garrison&&u.field.goal!=u.goal)){
                u.field=route(u,p);u.guided=false;
            }
            if(u.via>=0&&u.field.d[p]<=7){u.via=-1;u.guided=false;u.field=route(u,p);}
            int left=u.field.d[p];
            // A parked neighbor can block the last rank. Prefer reaching the
            // assigned slot, then accept a nearby stop after a sustained wait.
            int tolerance=!big||parked?24:blocked?10:7;
            u.stall=u.pace<.15f*SPEED[u.type]?u.stall+1:0;
            // The ground under this unit was only just cleared. Take a fresh look at the route.
            if(left<0&&u.stall<40){u.field=null;u.stall+=2;walking=false;}
            else if(left==0&&atStop(u,x,y,blocked)
                    ||u.garrison==null&&u.via<0&&left<=tolerance
                        &&(parked||u.stall>(big?90:40))&&(u.queue==null||u.queue.isEmpty())){
                u.stall=0;
                u.arrived();
                walking=u.order!=HOLD;
                if(walking){u.field=route(u,p);walking=u.field.d[p]>0;}
            }
        }
        float want=0;
        u.course=u.hull;
        boolean align=false;
        if(walking){
            if(u.hide<0&&p==u.field.goal){u.wx=x+.5f;u.wy=y+.5f;}
            else if(u.hide<0&&(!u.guided||(tick+u.id)%4==0||dist(u.x,u.y,u.wx,u.wy)<.36f))guide(u,p,big);
            // When a hull noses into a wall beside a gap, square up on the
            // next drivable cell. Pressure from the queue mustn't pin it here.
            if(big&&u.stall>10&&(!wide[cell(u.x+Math.signum(u.wx-u.x),u.y)]
                    ||!wide[cell(u.x,u.y+Math.signum(u.wy-u.y))])){
                int next=p;
                for(int i=0;i<4;i++){
                    int q=p+(i==0?-1:i==1?1:i==2?-w:w);
                    if(wide[q]&&u.field.d[q]>=0&&u.field.d[q]<u.field.d[next])next=q;
                }
                if(next!=p){
                    // Slide along the obstructing face, without turning back
                    // into the queue to recenter the other axis.
                    u.wx=next%w==x?u.x:next%w+.5f;
                    u.wy=next/w==y?u.y:next/w+.5f;
                    align=true;u.guided=false;
                }
            }
            float dx=u.wx-u.x,dy=u.wy-u.y,d=(float)Math.sqrt(dx*dx+dy*dy)+.0001f;
            float bend=big&&!align?traffic.steer(this,u,dx/d,dy/d):0;
            float pressure=align?0:big?.2f:.55f;
            float course=u.course=(float)Math.atan2((dy+dx*bend)/d+u.sy*pressure,
                (dx-dy*bend)/d+u.sx*pressure);
            if(u.reversing)course=u.course=wrap(course+(float)Math.PI);
            u.spin=steer(u.spin,wrap(course-u.hull),TURN[u.type]);
            u.hull=wrap(u.hull+u.spin);
            // Armor pivots until it roughly faces the way it wants to go.
            float face=Math.max(0,(float)Math.cos(wrap(course-u.hull)));
            boolean sidestep=!big&&(inside[p]!=null||threshold[p]||u.stall>8);
            want=SPEED[u.type]*Math.max(sidestep?.35f:0,face*face)*(u.hide>=0?1:u.march);
            if(big&&!align)want=Math.min(want,traffic.limit);
            float ahead=-(u.sx*(float)Math.cos(u.hull)+u.sy*(float)Math.sin(u.hull));
            if(ahead>0)want*=1-.65f*ahead;
            if(u.hide>=0)want=Math.min(want,.4f+4*d);
            else if(u.via<0&&(u.queue==null||u.queue.isEmpty())){
                int goal=u.field.goal;
                float rest=(float)Math.sqrt(dist(u.x,u.y,goal%w+.5f,goal/w+.5f));
                want=Math.min(want,.5f+(float)Math.sqrt(2*ACCEL[u.type]*rest));
            }
            if(u.reversing)want=-Math.max(0,want)*.6f;
        }else if(big){
            u.spin=steer(u.spin,0,TURN[u.type]);u.hull=wrap(u.hull+u.spin);
        }
        // Brake before changing gear. Reverse has the same acceleration
        // and stopping distance as forward travel at the same speed.
        if(want*u.speed<0)want=0;
        float rate=ACCEL[u.type]/HZ*(Math.abs(want)<Math.abs(u.speed)?2:1);
        u.speed=want>u.speed?Math.min(want,u.speed+rate):Math.max(want,u.speed-rate);
        // On foot at close quarters sidestep through the doorway while the torso turns.
        float heading=!big&&walking&&(inside[p]!=null||threshold[p]||u.stall>8)?u.course:u.hull;
        float cos=(float)Math.cos(heading),sin=(float)Math.sin(heading);
        // Neighbours only shove a unit once they properly overlap, so a parked formation stays still.
        push=(float)Math.sqrt(u.sx*u.sx+u.sy*u.sy);
        float shove=align||push<.3f?0:(push-.3f)/push*SPEED[u.type];
        float along=(u.sx*cos+u.sy*sin)*shove,across=(u.sy*cos-u.sx*sin)*shove;
        along*=big?.5f:.9f;across*=big?u.type==2?.08f:.3f:.9f;
        along+=u.speed;
        // Making room for neighbors consumes part of a stride. It cannot
        // launch the front rank down the street faster than its top speed.
        float speed2=along*along+across*across;
        if(speed2>sq(SPEED[u.type])){
            float scale=SPEED[u.type]/(float)Math.sqrt(speed2);
            along*=scale;across*=scale;
        }
        float vx=(along*cos-across*sin)/HZ,vy=(along*sin+across*cos)/HZ;
        float ox=u.x,oy=u.y,nx=ox+vx,ny=oy+vy;
        if(big){
            if(!wide[cell(nx,oy)]){vx=0;nx=ox;u.speed*=.8f;}
            if(!wide[cell(nx,ny)]||!wide[cell(ox,ny)]){vy=0;u.speed*=.8f;}
            float advance=traffic.fraction(u,vx,vy);
            u.x=ox+vx*advance;u.y=oy+vy*advance;
            if(advance<1)u.speed*=advance;
        }else{
            if(nx>.1f&&nx<w-.1f&&fits(nx,u.y,RADIUS[u.type]))u.x=nx;else u.speed*=.8f;
            if(ny>.1f&&ny<h-.1f&&fits(u.x,ny,RADIUS[u.type]))u.y=ny;else u.speed*=.8f;
        }
        stride(u,(float)Math.sqrt(dist(ox,oy,u.x,u.y)),(u.x-ox)*cos+(u.y-oy)*sin);
    }
    /** For a free move, start braking one stopping distance from the mark.
     * Pass through queued waypoints without stopping or crowding a parked hull. */
    private boolean atStop(Unit u,int x,int y,boolean blocked){
        float gap=dist(u.x,u.y,x+.5f,y+.5f);
        if(u.garrison!=null)return gap<.055f||u.stall>20;
        if(u.order!=MOVE||blocked||withdrawal.active||u.queue!=null&&!u.queue.isEmpty())return true;
        return u.stall>12||gap<=sq(.10f+sq(u.speed)/(4*ACCEL[u.type]));
    }
    /** Legs and treads advance with the ground actually covered, so feet do not skate. */
    private void stride(Unit u,float moved,float forward){
        u.pace+=(moved*HZ-u.pace)*.3f;
        if(u.type==2){
            u.pturn=u.turn;u.turn+=wrap(u.hull-u.phull);
            if(Math.abs(u.turn)>64){
                float reset=Math.copySign((float)(20*Math.PI),u.turn);
                u.turn-=reset;u.pturn-=reset;
            }
        }
        // A tank thrown sideways by a collision doesn't roll its treads.
        float step=(u.type==2?forward:moved)/STRIDE[u.type];
        if(u.type>2)step=Math.copySign(step+Math.abs(u.spin)*.22f,forward);
        if(u.type!=2&&Math.abs(step)<.006f){
            // Finish on a planted foot even when stopping in reverse.
            float planted=Math.round(u.ride*2)*.5f;
            step=Math.max(-.035f,Math.min(.035f,planted-u.ride));
        }
        u.ride+=step;
        if(u.ride<0){u.ride+=64;u.pride+=64;}
        if(u.ride>=64){u.ride-=64;u.pride-=64;}
    }
    /** Flank point for wing -1 or 1 between two places, or -1 when they are too close to bother. */
    int flank(float x,float y,float ex,float ey,int wing){
        float dx=ex-x,dy=ey-y,far=(float)Math.sqrt(dx*dx+dy*dy);
        if(wing==0||far<24)return -1;
        float wide=Math.min(h*.36f,far*.42f)*wing;
        // Follow the map edge when the bow would leave the map.
        float u=Math.max(5,Math.min(w-5,x+dx*.52f-dy/far*wide)),v=Math.max(5,Math.min(h-5,y+dy*.52f+dx/far*wide));
        return nearest(cell(u,v),true);
    }
    /** Turn the weapon. True once it bears on the target. */
    boolean aim(Unit u,float x,float y){
        float dx=x-u.x,dy=y-u.y;
        u.idle=0;
        turret(u,(float)Math.atan2(dy,dx));
        return Math.abs(wrap((float)Math.atan2(dy,dx)-u.angle))<(u.type<2?.3f:.13f)+.5f/(float)Math.sqrt(dx*dx+dy*dy+.01f);
    }
    void turret(Unit u,float to){
        u.swing=steer(u.swing,wrap(to-u.angle),AIM[u.type]);
        u.angle=wrap(u.angle+u.swing);
        if(u.type<2){u.hull=u.angle;u.spin=u.swing;}
    }
    /** Without a target, troops look where they walk. Gunners linger a moment, then face the way ahead. */
    void rest(Unit u){
        if(u.breach!=null&&u.order==HOLD){
            int q=u.breach.facing();
            turret(u,(float)Math.atan2(q/w+.5f-u.y,q%w+.5f-u.x));
        }else if(u.type<2&&u.order==HOLD&&u.garrison!=null){
            int q=u.post;
            float facing=east[q]==FloorPlan.WINDOW?0:east[q-1]==FloorPlan.WINDOW?3.14159f:
                south[q]==FloorPlan.WINDOW?1.5708f:south[q-w]==FloorPlan.WINDOW?-1.5708f:u.team==0?0:3.14159f;
            turret(u,facing);
        }else if(u.type<2){u.angle=u.hull;u.swing=u.spin;}
        // Gunners sweep the ground ahead, each at their own pace.
        else if(++u.idle>35)turret(u,u.course+.42f*(float)Math.sin(tick*(.021f+u.id%5*.003f)+u.id*1.7f));
        else{u.swing=steer(u.swing,0,AIM[u.type]);u.angle=wrap(u.angle+u.swing);}
    }
    void lock(Unit u,float x,float y,int target,Base base){
        u.tx=x;u.ty=y;u.mark=target;u.markId=target<0?0:units[target].id;u.markBase=base;
    }
    int firePeriod(Unit u){
        return u.militia?Math.max(1,Math.round(u.arm.period/militiaStrength)):u.arm.period;
    }
    void shoot(Unit u,float x,float y,int target,Base base){
        lock(u,x,y,target,base);
        if(u.arm.kind==Weapon.BEAM)u.beamRight=!u.beamRight;
        shots++;u.delay=firePeriod(u);u.burst=u.arm.burst-1;u.beat=u.arm.gap;
        emit(u,u.arm,u.burst);
    }
    void shootExtra(Unit u,int target){
        u.mark2=target;u.markId2=units[target].id;
        u.delay2=u.extra.period;u.burst2=u.extra.burst-1;u.beat2=u.extra.gap;
        emit(u,u.extra,u.burst2);
    }
    /** Reserve finite ordnance for armor outside the arming distance. A
     * launcher can engage armor beyond gun range or beside a softer target,
     * but it shares the gunner's facing and respects a manual focus order. */
    private int missileTarget(Unit u,Unit gun){
        if(u.extra==null||u.ordnance==0||u.delay2>0||u.type<2&&u.order==MOVE)return -1;
        float range=u.extra.range,best=range*range;
        if(u.manual>=0){
            if(u.manual>=CAP)return -1;
            Unit focus=units[u.manual];
            if(focus==null||focus.id!=u.focusId||focus.hp<=0||focus.type<2||focus.nextMissile>tick)return -1;
            float d=dist(u.x,u.y,focus.x,focus.y);
            return d>9&&d<=best&&sight(u.x,u.y,focus.x,focus.y)?u.manual:-1;
        }
        if(gun!=null&&gun.type>=2){
            float d=dist(u.x,u.y,gun.x,gun.y);
            if(d>9&&d<=best&&gun.nextMissile<=tick)return u.target;
        }
        int target=-1;
        for(int j=Math.max(0,(int)(u.y-range));j<=Math.min(h-1,(int)(u.y+range));j++)
            for(int i=Math.max(0,(int)(u.x-range));i<=Math.min(w-1,(int)(u.x+range));i++)
                for(int k=head[slot(i,j)];k>=0;k=next[k]){
                    Unit v=units[k];
                    if(v.team==u.team||v.type<2||v.hp<=0||v.nextMissile>tick)continue;
                    float d=dist(u.x,u.y,v.x,v.y);
                    if(d<=9||d>best||gun!=null&&!inArc(u,v)||!sight(u.x,u.y,v.x,v.y))continue;
                    target=k;best=d;
                }
        if(target<0)u.delay2=8;
        return target;
    }
    private boolean inArc(Unit u,Unit v){
        float bearing=(float)Math.atan2(v.y-u.y,v.x-u.x);
        return Math.abs(wrap(bearing-u.angle))<(u.type==0?.25f:.4f);
    }
    /** One update per tick. Starting another weapon must not advance the
     * other mount's burst or overwrite its target. */
    void volley(Unit u){
        if(u.burst>0&&--u.beat<=0){u.beat=u.arm.gap;u.burst--;emit(u,u.arm,u.burst);}
        if(u.burst2>0&&--u.beat2<=0){u.beat2=u.extra.gap;u.burst2--;emit(u,u.extra,u.burst2);}
    }
    void emit(Unit u,Weapon w,int left){
        boolean main=w==u.arm;
        int target=main?u.mark:u.mark2,id=main?u.markId:u.markId2;
        Unit v=target<0?null:units[target];
        if(target>=0&&(v==null||v.id!=id||v.hp<=0||!sight(u.x,u.y,v.x,v.y))){
            if(main)u.burst=0;else u.burst2=0;
            return;
        }
        if(w.capacity>0){
            if(u.ordnance==0)return;
            u.ordnance--;u.launched=tick;
        }
        if(main){u.rounds++;u.fired=tick;u.flash=3;}
        else u.fired2=tick;
        if(main||u.fired!=tick)u.lastWeapon=w;
        Weapon.Round r;
        if(w.flies())flying.add(r=new Weapon.Round());
        else{
            r=tracers[tracer++%tracers.length];
            if(r==null)r=tracers[(tracer-1)%tracers.length]=new Weapon.Round();
        }
        float size=RADIUS[u.type],cos=(float)Math.cos(u.angle),sin=(float)Math.sin(u.angle);
        float ahead=Weapon.ahead(u.type,main),side=Weapon.side(u,main);
        r.emitter=w.kind==Weapon.BEAM?u:null;
        r.w=w;r.team=u.team;r.type=u.type;r.born=tick;r.base=main?u.markBase:null;
        r.x=u.x+size*(ahead*cos-side*sin);r.y=u.y+size*((ahead*sin+side*cos)*.887f-Weapon.lift(u.type,main));
        r.target=target;r.targetId=id;
        // A fixed pattern, so that looks never touch the battle's random numbers.
        int seed=(u.id*31+u.rounds*17+left*7)%64;
        float x=v==null?u.tx:v.x,y=v==null?u.ty:v.y;
        float far=(float)Math.sqrt(dist(r.x,r.y,x,y)),stray=w.kind==Weapon.BULLET?(seed/32f-1)*.035f*far:0;
        r.ex=x-sin*stray;r.ey=y+cos*stray;
        r.lean=(w.kind==Weapon.MISSILE?Math.signum(side):(left&1)==0?-1:1)*(.10f+.012f*(seed%16));
        r.eta=r.left=Math.max(2,Math.round(far/w.speed()));
        if(w.capacity>0&&v!=null){
            // Give the incoming shot a chance to land before everyone else
            // spends a missile on the same hull. Shoulder rockets are unguided.
            v.nextMissile=tick+Math.max(HZ/2,r.eta);
            if(w.id==2){r.ex+=(v.x-v.px)*r.eta;r.ey+=(v.y-v.py)*r.eta;}
        }
        // One round of each salvo leaves a crater. A thousand guns would bury the map otherwise.
        r.blast=u.type>=2&&w.id!=8&&left==0;
        noise(w.id,u.x,u.y);
        if(!w.flies())strike(r);
    }
    void strike(Weapon.Round r){
        Weapon w=r.w;
        command.incoming(r);
        float share=1f/w.burst,damage=w.damage*share;
        Unit v=r.target<0?null:units[r.target];
        if(v!=null&&(v.id!=r.targetId||v.hp<=0))v=null;
        // Slow rounds miss whoever has run on. The blast may still catch them.
        if(v!=null&&w.flies()&&dist(v.x,v.y,r.ex,r.ey)>sq(RADIUS[v.type]+.8f))v=null;
        if(r.base!=null&&r.target<0){
            Base b=r.base;
            if(b.hp>0){
                int d=Math.min(b.hp,Math.max(1,Math.round(damage*w.hard)));
                b.hp-=d;b.damage+=d;
                if(raid!=null&&raid.sabotage)raid.check(bases.indexOf(b),b);
                if(b.hp==0){
                    collapse(inside[slot(b.x,b.y)]);
                    int id=bases.indexOf(b)+1;
                    for(int i=0;i<blocks.length;i++)if(blocks[i]==id)blocks[i]=0;
                    if(scenery!=null)scenery.collapse(b.x,b.y,b.w,b.h);
                    clearances();
                    ArmorFormation.cleared(this,slot(b.x,b.y));
                }
            }
        }else if(v!=null)wound(v,r,damage,share);
        if(w.splash>0){
            // Burning fuel and explosive fragments spread through the room
            // they struck. Interior partitions stop the additional reach.
            FloorPlan room=inside[cell(r.ex,r.ey)];
            float radius=w.splash;
            if(room!=null&&!w.orbital()){
                if(w.kind==Weapon.FLAME)radius+=1.4f;
                if(w.kind==Weapon.SHELL||w.kind==Weapon.MISSILE)radius+=.85f;
            }
            int k=(int)Math.ceil(radius),x=(int)r.ex,y=(int)r.ey;
            for(int j=Math.max(0,y-k);j<=Math.min(h-1,y+k);j++)for(int i=Math.max(0,x-k);i<=Math.min(this.w-1,x+k);i++)
                for(int q=head[slot(i,j)];q>=0;q=next[q]){
                    Unit u=units[q];
                    if(u==v||u.team==r.team||u.hp<=0)continue;
                    float d=dist(u.x,u.y,r.ex,r.ey);
                    if(d>=radius*radius)continue;
                    if(w.orbital()){
                        // The shell itself is the attack. Give the center full
                        // damage, with fragments fading out toward the rim.
                        // Test cover from the blast, not an imaginary gun on the street.
                        float falloff=1-Weapon.ORBITAL_FALLOFF*d/(radius*radius);
                        float protection=!sight(r.ex,r.ey,u.x,u.y)?.25f:
                            u.type<2&&covered(u.x,u.y,r.ex,r.ey)?COVER:1;
                        hit(u,damage*falloff*(u.type<2?w.soft:w.hard),protection,share);
                        continue;
                    }
                    float reach=room!=null&&inside[cell(u.x,u.y)]==room&&sight(r.ex,r.ey,u.x,u.y)?radius:w.splash;
                    if(d<reach*reach)wound(u,r,damage*.6f*(1-(float)Math.sqrt(d)/(1.4f*reach)),share);
                }
        }
        if(scenery==null)return;
        scenery.fireEffects.contact(this,r,v);
        if(r.blast||r.type<2&&r.target<0&&r.base==null&&inside[cell(r.ex,r.ey)]!=null)scenery.impact(r.ex,r.ey);
        else if(w.kind==Weapon.MISSILE||w.kind==Weapon.PLASMA&&r.type>=2)scenery.pop(r.ex,r.ey,.75f);
        else if(w.kind==Weapon.PLASMA)scenery.pop(r.ex,r.ey,.4f);
    }
    /** Turrets and direct fire use the better of hard cover and smoke. */
    float exposure(Unit v,float fx,float fy,Weapon w){
        if(v.type>=2||w!=null&&w.kind==Weapon.FLAME)return 1;
        boolean direct=w==null||w.splash==0;
        if((direct||inside[cell(v.x,v.y)]==null)&&covered(v.x,v.y,fx,fy))return COVER;
        return direct&&support.screened(this,v,fx,fy)?.7f:1;
    }
    void wound(Unit v,Weapon.Round r,float damage,float share){
        hit(v,damage*(v.type<2?r.w.soft:r.w.hard),exposure(v,r.x,r.y,r.w),share);
    }
    int nearestEnemy(float x,float y,int team,float range){
        int found=-1;float best=range*range;
        for(int j=Math.max(0,(int)(y-range));j<=Math.min(h-1,(int)(y+range));j++)
            for(int i=Math.max(0,(int)(x-range));i<=Math.min(w-1,(int)(x+range));i++)
                for(int k=head[slot(i,j)];k>=0;k=next[k]){
                    Unit v=units[k];if(v.team==team||v.hp<=0)continue;
                    float d=dist(x,y,v.x,v.y);if(d<=best&&sight(x,y,v.x,v.y)){found=k;best=d;}
                }
        return found;
    }
    void hit(Unit v,float damage){hit(v,damage,1,1);}
    /** Armor takes its share of every round in a burst. */
    void hit(Unit v,float damage,float exposure,float share){
        if(v.hp<=0)return;
        v.chip+=Math.max(share,(damage-ARM[v.type]*share)*exposure);
        int whole=(int)v.chip;
        v.chip-=whole;v.hp-=whole;
        if(v.hp>0)return;
        int t=v.team;
        active[t]--;used[t]-=DP[v.type];loss[t][v.type]++;kills[1-t]++;
        int wreck=cell(v.x,v.y);
        if(corpse[wreck]==0)debris[casualties++]=wreck;
        corpse[wreck]=Math.max(corpse[wreck],v.type+1);
        if(v.type>=2&&scenery!=null)scenery.destroyArmor(v);
        if(v.militia)militiaLost++;
        morale[t]-=70f*(v.militia?militiaStrength:DP[v.type])/Math.max(1,t==1?enemyPower:Math.max(share,used[0]+power(loss[0])));
    }
    /** Clear only the assigned building. Return to the reserved post when opposition is gone. */
    void sweep(Unit u){
        FloorPlan f=u.garrison;
        int dest=u.post;
        float best=Float.MAX_VALUE;
        for(int j=f.y;j<f.y+f.h;j++)for(int i=f.x;i<f.x+f.w;i++)
            for(int k=head[slot(i,j)];k>=0;k=next[k]){
                Unit v=units[k];
                if(v.team==u.team||v.hp<=0)continue;
                float d=dist(u.x,u.y,v.x,v.y);
                if(d<best){best=d;dest=slot(i,j);}
            }
        if(dest!=u.goal){
            u.goal=dest;u.field=null;u.guided=false;u.order=ATTACK_MOVE;
        }
    }
    void act(Unit u){
        u.px=u.x;u.py=u.y;u.phull=u.hull;u.pangle=u.angle;u.pride=u.ride;
        if(u.flash>0)u.flash--;if(u.delay>0)u.delay--;if(u.delay2>0)u.delay2--;
        if(u.drone!=null)u.drone.step(this,u);
        // Withdrawal has priority over garrison routines, bursts, cover and
        // independent vehicle turrets. Previously launched rounds stay live.
        if(withdrawal.active&&u.team==0){
            move(u,true);rest(u);return;
        }
        if(u.jammedUntil>tick){
            move(u,u.order!=HOLD);rest(u);return;
        }
        if(u.team==1&&OrbitalResponse.evade(this,u))return;
        if(u.manual==-2)startEntry(u,true);
        if(u.via<0){
            if(u.breach!=null)u.breach.advance(this);
            else if(u.garrison!=null&&(tick+u.id)%20==0&&inside[cell(u.x,u.y)]==u.garrison&&u.target<0)sweep(u);
        }
        if(u.team==1&&u.type<2&&command.holdingFire(u)){
            move(u,u.order!=HOLD);rest(u);return;
        }
        volley(u);
        float range=u.arm.range;
        int lot=CAP+bases.size();
        while(u.manual>=lot&&blocks[u.manual-lot]>=0)u.arrived();
        if(u.manual>=lot){
            float x=(u.manual-lot)%w+.5f,y=(u.manual-lot)/w+.5f;
            if(dist(u.x,u.y,x,y)>range*range){move(u,true);rest(u);return;}
            move(u,false);
            if(aim(u,x,y)&&u.delay==0)shoot(u,x,y,-1,null);
            return;
        }
        Base b=u.manual>=CAP?bases.get(u.manual-CAP):null;
        if(b!=null&&(b.hp<=0||b.owner==u.team)){u.arrived();b=null;}
        if(u.manual>=0&&u.manual<CAP){
            Unit v=units[u.manual];
            if(v==null||v.team==u.team||v.hp<=0||v.id!=u.focusId)u.arrived();
            else {
                if(dist(u.x,u.y,v.x,v.y)<=range*range)u.target=u.manual;
                if((tick+u.id)%20==0){
                    int next=u.type>=2?ArmorFormation.track(this,u,v):cell(v.x,v.y);
                    if(next!=u.goal){u.goal=next;u.field=null;u.guided=false;}
                }
            }
        }
        Unit v=u.target<0?null:units[u.target];
        boolean lost=v!=null&&(v.hp<=0||v.team==u.team||dist(u.x,u.y,v.x,v.y)>range*range||!sight(u.x,u.y,v.x,v.y));
        if(lost){u.target=-1;v=null;}
        // Look for the next target at once when one falls, instead of lurching forward in between.
        // Turrets and torsos engage whatever comes into range, even on the march.
        if((u.type>=2||u.order!=MOVE&&u.order!=FOCUS)&&v==null&&(lost||(tick+u.id)%8==0)){
            u.target=nearestEnemy(u.x,u.y,u.team,range);
            if(u.target>=0)v=units[u.target];
        }
        if(b!=null&&(dist(u.x,u.y,b.x,b.y)>sq(range+Math.min(b.w,b.h))||!sight(u.x,u.y,b.x,b.y,true)))b=null;
        if(b==null&&v==null){
            u.shielded=false;u.hide=-1;move(u,u.order!=HOLD);
            int missile=missileTarget(u,null);
            if(missile<0)rest(u);
            else if(aim(u,units[missile].x,units[missile].y))shootExtra(u,missile);
            return;
        }
        if(u.type<2&&v!=null&&(tick+u.id)%16==0)seek(u,v);
        if(u.hide>=0){move(u,true);rest(u);return;}
        // Infantry stops to shoot. Armor keeps rolling: all the way on a plain move or while hunting a
        // target further off, and on an attack until it is comfortably in range.
        // Move the lead rank into its firing arc so the following vehicles
        // can bring their guns to bear. Keep the demolition order until the
        // building actually falls, even with a queued follow-up capture.
        boolean roll=u.type>=2&&(b!=null?
            u.stall<30&&dist(u.x,u.y,u.goal%w+.5f,u.goal/w+.5f)>4&&
                dist(u.x,u.y,b.x,b.y)>sq(range*.68f+Math.min(b.w,b.h)):
            u.order==MOVE||u.order==FOCUS&&u.target!=u.manual
            ||u.order==ATTACK_MOVE&&dist(u.x,u.y,v.x,v.y)>sq(range*.68f));
        move(u,roll);
        float tx=b==null?v.x:b.x,ty=b==null?v.y:b.y;
        if(b!=null&&u.arm.splash>0){
            // Aim demolition fire through a reachable occupied window first.
            FloorPlan plan=inside[slot(b.x,b.y)];
            float best=range*range;
            if(plan!=null)for(int q:plan.windows){
                float x=q%w+.5f,y=q/w+.5f,d=dist(u.x,u.y,x,y);
                if(d>=best||head[q]<0||!sight(u.x,u.y,x,y))continue;
                for(int k=head[q];k>=0;k=next[k])if(units[k].team!=u.team&&units[k].hp>0){
                    tx=x;ty=y;best=d;break;
                }
            }
        }
        boolean bears=aim(u,tx,ty);
        // The coax shares the turret. Missile rails have a limited off-axis arc.
        if(b==null&&u.extra!=null&&u.delay2==0&&u.burst2==0){
            if(u.type==2){
                if(bears&&v.type<2&&dist(u.x,u.y,v.x,v.y)<sq(u.extra.range))shootExtra(u,u.target);
            }else{
                int missile=missileTarget(u,v);
                if(missile>=0&&inArc(u,units[missile]))shootExtra(u,missile);
            }
        }
        if(bears&&u.delay==0&&(b!=null||v.hp>0))shoot(u,tx,ty,b==null?u.target:-1,b);
    }
    int bleeding=-1;
    private void fireTurret(Base b){
        if(b.owner<0||b.hp<=0||b.site.defense<=0||b.site.damaged||b.owner==1&&b.jammedUntil>tick)return;
        int k=nearestEnemy(b.x,b.y,b.owner,17);
        if(k<0)return;
        Unit v=units[k];
        hit(v,b.site.defense*18,exposure(v,b.x,b.y,null),1);
        b.flash=tick+4;b.tx=v.x;b.ty=v.y;
    }
    void objectives(){
        if(withdrawal.active){
            // Passage through an objective can no longer flip ownership.
            for(Base b:bases)if(b.owner==1)fireTurret(b);
            return;
        }
        int friendly=0,enemy=0;
        for(int j=0;j<bases.size();j++){
            Base b=bases.get(j);int diff=0,mask=0,present=0;
            FloorPlan f=inside[slot(b.x,b.y)];
            for(Unit u:units)if(u!=null&&u.hp>0){
                boolean indoors=f!=null&&inside[cell(u.x,u.y)]==f;
                if(indoors&&u.type<2)mask|=1<<u.team;
                if(indoors||dist(u.x,u.y,b.x,b.y)<=sq(b.w+5)){
                    diff+=u.team==0?-1:1;
                    present|=1<<u.team;
                }
            }
            if(diff<0&&(mask&2)!=0||diff>0&&(mask&1)!=0)diff=0;
            b.contested=present==3;
            // First lower the opposing flag, then raise your own. Even an
            // overwhelming force spends one objective pulse at neutral.
            float progress=b.capture+Math.signum(diff)*Math.min(10,Math.abs(diff))*.045f;
            if(b.owner==1)progress=Math.max(0,progress);
            if(b.owner==0)progress=Math.min(0,progress);
            b.capture=Math.max(-1,Math.min(1,progress));
            int owner=b.capture<=-1?0:b.capture>=1?1:b.capture==0?-1:b.owner;
            if(owner!=b.owner){
                b.owner=owner;
                if(owner==0&&!b.taken){
                    b.taken=true;
                    if(raid==null)morale[1]-=j==0?35:Math.max(6,40f/bases.size());
                }
                updateShare();
            }
            if(raid!=null)raid.check(j,b);
            if(owner==0)friendly++;
            if(owner==1)enemy++;
            fireTurret(b);
        }
        if(raid!=null){bleeding=-1;return;}
        // Morale doubles as the conquest ticket pool. Allow the landing
        // force time to cross the map before applying majority pressure.
        int total=bases.size();
        bleeding=tick<60*HZ?-1:friendly*2>total?1:enemy*2>total?0:-1;
        if(bleeding>=0)morale[bleeding]-=.15f*Math.abs(friendly-enemy)/total;
        if(friendly==total)morale[1]=0;
    }
    void step(){
        if(!started||state!=RUNNING)return;
        tick++;
        if(tick==1||tick%150==0)reinforce();
        index();
        support.step(this);
        command.step();
        armorAssault.step(this);
        history.observe(this);
        if(tick==1||tick%15==0)objectives();
        for(Unit u:units)if(u!=null&&u.hp>0)act(u);
        if(scenery!=null)scenery.tick();
        if(withdrawal.active)withdrawal.evacuate(this);
        else if(morale[0]<=0||active[0]==0&&capacity(0,0)==0)state=LOST;
        else if(raid==null&&(morale[1]<=0||active[1]==0&&power(reserve[1])==0))state=WON;
    }
}
