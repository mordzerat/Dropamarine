package dropamarine;

import java.util.*;
import static dropamarine.Battle.Base;
import static dropamarine.Battle.Unit;
import static dropamarine.Battle.ATTACK_MOVE;
import static dropamarine.Battle.DP;
import static dropamarine.Battle.HP;
import static dropamarine.Battle.HZ;
import static dropamarine.Battle.MOVE;
import static dropamarine.Battle.PAD;
import static dropamarine.Battle.dist;
import static dropamarine.Battle.sq;
import static dropamarine.Command.Phase.*;

/** Operational orders live here. Battle still owns every path, shot and capture. */
final class Command {
    enum Phase { HOLD, GATHER, ASSAULT, SECURE, FALL_BACK, INTERCEPT }
    record Arrow(float x,float y,float tx,float ty,int team,int via){
        Arrow(float x,float y,float tx,float ty,int team){this(x,y,tx,ty,team,-1);}
    }
    record Alert(String message,int cell){}
    final Queue<Alert> alerts=new ArrayDeque<>();
    private final Interception interception=new Interception();
    final List<Arrow> arrows=new ArrayList<>();
    final Queue<String> messages=new ArrayDeque<>();
    final List<Squad> squads=new ArrayList<>();
    private final Battle b;
    private final Map<Unit,Squad> roster=new IdentityHashMap<>();
    private final List<Unit> recruits=new ArrayList<>();
    private final Map<String,Integer> reports=new HashMap<>();
    private final List<Base> fronts=new ArrayList<>();
    Commander commander;
    private int serial,nextReview;

    static final class Squad {
        final List<Unit> members=new ArrayList<>();
        final int team,id;
        final boolean armor;
        boolean reserve;
        Ambush ambush;
        int nextAmbush;
        Flank.Route flank;
        Phase phase;
        Base site,relief;
        FloorPlan post;
        int since,dest,health,strength,rank;
        float suppression,pressure;
        int impact,covering=-1,swapAt;
        Squad(Unit leader,int id){
            this.id=id;team=leader.team;armor=leader.type>=2;
        }
        Unit leader(){return members.get(0);}
        int health(){
            int hp=0;
            for(Unit u:members)hp+=Math.max(0,Math.min(u.hp,HP[u.type]));
            return hp;
        }
    }
    Command(Battle b){this.b=b;configure("");}
    void configure(String faction){commander=Commander.pick(b,faction);}
    boolean suppressed(Unit u){
        Squad s=roster.get(u);
        return s!=null&&(s.suppression>.25f||s.phase==FALL_BACK);
    }
    boolean extractionThreatened(){return interception.contested();}
    void deploy(Unit u){if(u.team==1)recruits.add(u);}
    void deployGarrison(){
        if(recruits.isEmpty()||b.tick>1)return;
        form(recruits);
        if(b.raid!=null||b.history.active())postGuards();
        Ambush.seed(b);
        if(b.raid!=null)interception.patrol(b,squads);
        b.history.screen(b,squads);
    }
    /** Raiders can beat the reaction force to a gate. Station a local watch
     * from the first wave at each target, without creating extra defenders. */
    private void postGuards(){
        var guards=squads.stream().filter(s->s.team==1&&!s.armor).iterator();
        var posts=new LinkedHashSet<Base>();
        if(b.raid!=null)for(int i=0;i<b.raid.total();i++)posts.add(b.bases.get(b.raid.site(i)));
        for(Base a:b.bases)if(b.history.priority(b,a))posts.add(a);
        for(Base a:posts){
            if(!guards.hasNext())break;
            FloorPlan building=b.building(b.slot(a.x,a.y));
            if(building==null||building.windows.length==0)continue;
            Squad s=guards.next();
            s.phase=HOLD;s.site=a;s.post=building;s.dest=b.approach(a);
            for(Unit u:s.members){
                int q=building.post(b,u);
                u.x=u.px=q%b.w+.5f;u.y=u.py=q/b.w+.5f;
                u.begin(q,Battle.HOLD,-1);u.garrison=building;u.post=q;
            }
        }
    }
    boolean advancing(Unit u){return u.team==0&&roster.containsKey(u);}
    void manual(Unit u){
        Squad s=roster.remove(u);
        if(s==null)return;
        s.members.remove(u);
        s.health-=Math.max(0,Math.min(u.hp,HP[u.type]));
        s.strength--;
        if(s.members.isEmpty())squads.remove(s);
    }
    void advance(){
        if(b.withdrawal.active)return;
        List<Unit> wave=new ArrayList<>();
        for(Unit u:b.units)if(u!=null&&u.hp>0&&u.team==0&&u.selected){
            manual(u);wave.add(u);
        }
        if(wave.isEmpty())return;
        form(wave);
        plan();
    }
    // Deployment slots are interleaved between landing pads. Group by distance, not slot ID.
    private void form(List<Unit> wave){
        wave.removeIf(u->u.hp<=0);
        while(!wave.isEmpty()){
            Unit lead=wave.remove(wave.size()-1);
            Squad s=new Squad(lead,++serial);
            s.members.add(lead);
            while(s.members.size()<(s.armor?3:8)){
                int k=-1;float best=Float.MAX_VALUE;
                for(int i=0;i<wave.size();i++){
                    Unit u=wave.get(i);
                    if((u.type>=2)!=s.armor)continue;
                    float d=dist(lead.x,lead.y,u.x,u.y);
                    if(d<best){k=i;best=d;}
                }
                if(k<0)break;
                s.members.add(wave.remove(k));
            }
            for(Unit u:s.members)roster.put(u,s);
            s.strength=s.members.size();s.health=s.health();
            squads.add(s);
        }
    }
    private void report(String text){
        if(b.tick-reports.getOrDefault(text,-500)<240)return;
        reports.put(text,b.tick);
        message(text);
    }
    void message(String text){
        if(messages.size()>=12)messages.remove();
        messages.add(text);
    }
    void alert(String text,int cell){
        if(alerts.size()>=5)alerts.remove();
        alerts.add(new Alert(text,cell));
    }
    boolean holdingFire(Unit u){
        Squad s=roster.get(u);
        return s!=null&&s.ambush!=null&&s.ambush.quiet;
    }

    // Influence falls to zero four grid squares out. A force behind the front cannot
    // tug an entire army across the map just by being the nearest visible target.
    private static final int TILE=8;
    private int cols,rows;
    private float[][] power;
    private void influence(){
        if(power==null){
            cols=(b.w+TILE-1)/TILE;rows=(b.h+TILE-1)/TILE;
            power=new float[2][cols*rows];
        }
        for(float[] a:power)Arrays.fill(a,0);
        for(Unit u:b.units)if(u!=null&&u.hp>0){
            int x=(int)u.x/TILE,y=(int)u.y/TILE;
            float weight=Math.min(10,DP[u.type])*.0625f*Math.min(1f,(float)u.hp/HP[u.type]);
            if(u.militia)weight*=b.militiaStrength;
            Squad squad=roster.get(u);
            if(squad!=null&&squad.phase==FALL_BACK)weight*=.25f;
            for(int j=Math.max(0,y-3);j<=Math.min(rows-1,y+3);j++)
                for(int i=Math.max(0,x-3);i<=Math.min(cols-1,x+3);i++)
                    power[u.team][i+j*cols]+=weight*Math.max(0,16-sq(i-x)-sq(j-y));
        }
    }
    private float at(int team,int x,int y){
        return power[team][Math.max(0,Math.min(cols-1,x/TILE))+Math.max(0,Math.min(rows-1,y/TILE))*cols];
    }
    private float at(int team,Base a){return at(team,a.x,a.y);}
    private int count(int team,Base a,boolean infantry){
        int n=0;
        for(Squad s:squads)if(s.team==team&&s.site==a&&s.phase!=FALL_BACK&&(!infantry||!s.armor))n++;
        return n;
    }
    private Base nearestFriendly(Squad s){
        Unit u=s.leader();
        Base target=null;float best=Float.MAX_VALUE;
        for(Base a:b.bases)if(a.owner==s.team&&a!=s.site&&at(1-s.team,a)<at(s.team,a)+4){
            float d=dist(u.x,u.y,a.x,a.y)+40*at(1-s.team,a);
            if(d<best){target=a;best=d;}
        }
        return target;
    }
    private boolean raidTarget(Base a){
        if(b.raid==null||b.withdrawal.active)return false;
        int i=b.bases.indexOf(a);
        return b.raid.target(i)&&!b.raid.secured(i);
    }
    private void fronts(int attacking){
        fronts.removeIf(a->a.owner==0||count(0,a,false)==0||b.raid!=null&&!raidTarget(a));
        if(attacking==0&&squads.stream().noneMatch(s->s.team==0))return;
        int limit=Math.min(3,1+attacking/9);
        // Reconsider stalled axes periodically. A small preference for the current
        // front keeps a passing patrol from pulling an assault off its objective.
        Set<Base> prior=new HashSet<>(fronts);
        if(b.tick>=nextReview||fronts.size()>limit){
            fronts.clear();
            nextReview=b.tick+12*HZ;
        }
        while(fronts.size()<limit){
            Base target=null;float best=Float.MAX_VALUE;
            for(Base a:b.bases)if(a.owner!=0&&!fronts.contains(a)){
                if(b.raid!=null&&!raidTarget(a))continue;
                float d=Float.MAX_VALUE;
                for(Squad s:squads)if(s.team==0&&(attacking==0||s.phase!=HOLD&&s.phase!=FALL_BACK)){
                    Unit u=s.leader();d=Math.min(d,dist(u.x,u.y,a.x,a.y));
                }
                float score=(float)Math.sqrt(d)+Math.max(-15,Math.min(48,(at(1,a)-at(0,a))*.85f));
                if(prior.contains(a))score-=9;
                if(a.owner<0)score-=14;
                if(a.hp>0)score+=a.site.defense()*3;
                if(a==b.bases.get(0))score-=10;
                if(score<best){best=score;target=a;}
            }
            if(target==null)break;
            fronts.add(target);
        }
    }
    private Base objective(Squad s){
        Unit u=s.leader();
        Base target=null;float best=Float.MAX_VALUE;
        for(Base a:fronts){
            float score=(float)Math.sqrt(dist(u.x,u.y,a.x,a.y))+count(0,a,false)*7;
            if(score<best){best=score;target=a;}
        }
        return target;
    }
    private Base defend(Squad s){
        Base target=null;float best=Float.MAX_VALUE;
        for(Base a:b.bases)if(a.owner==1){
            int n=count(1,a,!s.armor);
            float score=12*n+a.x*.1f-Math.min(32,at(0,a)*.8f);
            if(a==b.bases.get(0))score-=commander==Commander.DEFENSIVE?18:9;
            if(commander==Commander.DEFENSIVE)score-=a.site.defense()*3;
            if(b.history.priority(b,a))score-=12;
            if(raidTarget(a))score-=24;
            if(n==0)score-=60;
            if(score<best){best=score;target=a;}
        }
        return target;
    }
    private static final class Sector {
        final Base site;
        final float priority;
        int assigned;
        Sector(Base site,float priority){this.site=site;this.priority=priority;}
    }
    // React to flags and the local balance of forces. A massed attack can pin
    // down a sector, but it cannot draw every reserve off a second contested flag.
    private float urgency(Base a){
        float pressure=at(0,a)-at(1,a);
        boolean attacked=a.contested||a.capture<1;
        if(a.owner==1&&!attacked&&pressure<=commander.reaction)return 0;
        float score;
        if(a.owner==1){
            if(pressure<-10)return 0;
            score=Math.min(30,pressure)+(attacked?15:0);
        }else{
            float risk=commander==Commander.ATTRITIONAL?1:commander==Commander.AGGRESSIVE?.25f:.6f;
            score=(a.owner<0?29:22)-Math.max(0,pressure)*risk;
            // Always respond to two separate breaches when manpower allows.
            if(a.owner<0)score=Math.max(8,score);
        }
        if(a==b.bases.get(0))score+=commander==Commander.DEFENSIVE?22:14;
        if(raidTarget(a))score+=18;
        if(b.history.priority(b,a))score+=8;
        return score;
    }
    private Base reserve(){
        var sectors=new ArrayList<Sector>();
        for(Base a:b.bases){
            float score=urgency(a);
            if(score>0)sectors.add(new Sector(a,score));
        }
        var ready=new ArrayList<Squad>();
        for(Squad s:squads)if(s.team==1){
            s.relief=null;
            if(s.reserve&&s.phase!=FALL_BACK&&s.phase!=INTERCEPT&&s.ambush==null)ready.add(s);
        }
        // When the only breach just fell to overwhelming force, let the
        // responders finish a short approach. Never send fresh squads into it.
        if(sectors.isEmpty()){
            for(Squad s:ready)if(s.phase==ASSAULT&&s.site.owner==0&&b.tick-s.since<10*HZ)s.relief=s.site;
            return null;
        }
        sectors.sort(Comparator.comparingDouble(sector->-sector.priority));
        // Give each front a responder first. Remaining squads reinforce the
        // largest outstanding need. Keep a marching squad on its current axis
        // unless the front shifts substantially or its objective is secure.
        for(int i=0;!ready.isEmpty();i++){
            Sector next=sectors.get(i<sectors.size()?i:0);
            if(i>=sectors.size())for(Sector sector:sectors)
                if(sector.priority/(1+sector.assigned)>next.priority/(1+next.assigned))next=sector;
            Base a=next.site;
            Squad closest=null;float best=Float.MAX_VALUE;
            for(Squad s:ready){
                Unit lead=s.leader();
                float eta=(float)Math.sqrt(dist(lead.x,lead.y,a.x,a.y))/Battle.SPEED[lead.type];
                if(s.phase==ASSAULT&&s.site==a)eta-=b.tick-s.since<8*HZ?24:8;
                if(eta<best){closest=s;best=eta;}
            }
            closest.relief=a;
            ready.remove(closest);next.assigned++;
        }
        return sectors.get(0).site;
    }
    // Screen the approaches on four sides. Stay near supporting units and
    // avoid marching through hostile influence to gather on the far side.
    private int staging(Squad s,Base a){
        Unit lead=s.leader();
        float best=Float.MAX_VALUE;int goal=b.approach(a);
        for(int i=0;i<4;i++){
            int dx=i<2?2*i-1:0,dy=i>=2?2*i-5:0;
            int side=(s.id%5-2)*3;
            int x=a.x+dx*(a.w+14)+dy*side,y=a.y+dy*(a.h+14)+dx*side;
            if(x<3||x>=b.w-3||y<3||y>=b.h-3)continue;
            int q=b.nearest(b.cell(x,y),true);
            x=q%b.w;y=q/b.w;
            float score=(float)Math.sqrt(dist(x,y,lead.x,lead.y))
                +Math.min(32,at(1-s.team,x,y)*1.5f)-Math.min(10,at(s.team,x,y)*.45f);
            // Rally on the sheltered side of a ridge or block, out of direct fire.
            int k=b.nearestEnemy(x+.5f,y+.5f,s.team,13);
            if(k>=0){
                Unit enemy=b.units[k];
                score+=!s.armor&&b.covered(x+.5f,y+.5f,enemy.x,enemy.y)?5:13;
            }
            if(score<best){best=score;goal=q;}
        }
        return goal;
    }
    // Pick the exposed face of a compound by sampling the enemy influence gradient.
    private int perimeter(Base a,int rank,int enemy,int depth){
        int dx=enemy==0?-1:1,dy=0;
        float best=at(enemy,a.x+dx*16,a.y);
        for(int i=0;i<4;i++){
            int x=i<2?2*i-1:0,y=i>=2?2*i-5:0;
            float score=at(enemy,a.x+x*16,a.y+y*16);
            if(score>best){best=score;dx=x;dy=y;}
        }
        int side=(rank%5-2)*2;
        return b.cell(a.x+dx*(a.w+depth)+dy*side,a.y+dy*(a.h+depth)+dx*side);
    }
    private FloorPlan outpost(Base a,int dest){
        FloorPlan best=null;float score=18*18;
        for(FloorPlan p:b.plans){
            if(b.blocks[b.slot(p.x,p.y)]>0||p.windows.length==0)continue;
            float d=dist(p.x+p.w*.5f,p.y+p.h*.5f,dest%b.w,dest/b.w);
            if(d>=score||dist(p.x+p.w*.5f,p.y+p.h*.5f,a.x,a.y)>sq(28))continue;
            for(Squad s:squads)if(s.post==p){d=Float.MAX_VALUE;break;}
            if(d<score){score=d;best=p;}
        }
        return best;
    }
    // A compact two-rank formation. Deviate from the leader's axis only for cover.
    private int slot(Squad s,int i,Unit threat){
        int spacing=s.armor?3:1;
        int x=s.dest%b.w+(s.team==0?-1:1)*(i/4)*spacing;
        int y=s.dest/b.w+((i%4+1)/2)*(i%2==0?1:-1)*spacing;
        int goal=b.nearest(b.cell(x,y),s.armor);
        if(s.armor||s.phase==FALL_BACK)return goal;
        float best=0;
        float tx=x+(s.team==0?8:-8),ty=y;
        if(threat!=null){tx=threat.x;ty=threat.y;}
        else if(s.site!=null&&s.phase==ASSAULT){tx=s.site.x;ty=s.site.y;}
        for(int j=y-2;j<=y+2;j++)for(int k=x-2;k<=x+2;k++){
            int q=b.cell(k,j);
            if(!b.foot[q]||b.head[q]>=0||b.building(q)!=null)continue;
            float score=b.coverScore(k+.5f,j+.5f,tx,ty)-dist(k,j,x,y);
            if(score<=best)continue;
            // A firing position must allow a shot back. At the rally point the
            // same obstruction can screen infantry as they form up instead.
            if(threat!=null&&s.phase!=GATHER&&!b.sight(k+.5f,j+.5f,tx,ty))continue;
            for(int m=0;m<i;m++)if(s.members.get(m).goal==q)score-=12;
            if(score>best){best=score;goal=q;}
        }
        return goal;
    }
    private void order(Squad s,Phase phase,Base site){
        s.ambush=null;s.flank=null;
        s.phase=phase;s.since=b.tick;s.site=site;s.post=null;
        if(phase==FALL_BACK){
            report((s.team==0?"Marines":"Defenders")+" falling back");
            s.dest=site==null?b.cell(s.team==0?PAD:b.w-6,s.leader().y)
                :b.cell(site.x+(s.team==0?-1:1)*(site.w+3),site.y);
        }else if(phase==GATHER){
            s.dest=staging(s,site);
        }else if(s.reserve&&phase==HOLD){
            s.dest=b.cell(site.x+site.w+5,site.y+(s.id%3-1)*3);
        }else{
            if(phase==ASSAULT)report((s.team==0?"Assault on ":"Counterattack at ")+site.site.name());
            if(phase==SECURE)report("Securing "+site.site.name());
            s.dest=perimeter(site,s.id,s.team==1?0:1,s.team==1?commander.depth:3);
            if(phase==ASSAULT){
                Unit lead=s.leader();
                int lane=(s.id%5-2)*2;
                s.dest=Math.abs(lead.x-site.x)>=Math.abs(lead.y-site.y)
                    ?b.cell(site.x+(lead.x<site.x?-1:1)*(site.w+3),site.y+lane)
                    :b.cell(site.x+lane,site.y+(lead.y<site.y?-1:1)*(site.h+3));
            }
            if(!s.armor){
                if(phase==HOLD&&s.team==1&&s.rank%3==2)s.post=outpost(site,s.dest);
                if(s.post==null&&(s.rank<2||phase!=HOLD||s.team==0)){
                    FloorPlan building=b.building(b.slot(site.x,site.y));
                    if(building!=null){
                        int assigned=0;
                        for(Squad other:squads)if(other.team==s.team&&other.post==building)assigned+=other.members.size();
                        if(assigned<building.windows.length)s.post=building;
                    }
                }
            }
        }
        if(phase==GATHER||phase==ASSAULT||phase==HOLD&&s.team==1&&!s.reserve)
            s.flank=Flank.choose(b,s,s.dest);
        int flank=s.flank==null?-1:s.flank.via();
        int contact=s.armor||s.post!=null||phase==FALL_BACK?-1:
            b.nearestEnemy(s.dest%b.w+.5f,s.dest/b.w+.5f,s.team,14);
        var armor=s.armor?ArmorFormation.squad(b,s):null;
        for(int i=0;i<s.members.size();i++){
            Unit u=s.members.get(i);
            if(s.post!=null&&u.garrison==s.post){
                if(u.order==MOVE)u.order=ATTACK_MOVE;
                continue;
            }
            if(s.armor){
                boolean fire=s.team==0&&phase==ASSAULT&&b.raid!=null&&b.raid.sabotage&&raidTarget(site);
                armor.assign(u,fire?Battle.FOCUS:phase==FALL_BACK?MOVE:ATTACK_MOVE,
                    fire?Battle.CAP+b.bases.indexOf(site):-1,false);
            }
            else if(s.post!=null)b.enter(u,s.post,false,flank);
            else{
                u.assign(slot(s,i,contact<0?null:b.units[contact]),phase==FALL_BACK?MOVE:ATTACK_MOVE,-1,false);
                // Follow the leader's flow field on the march. Battle resolves the
                // individual firing positions for the final seven cells only.
                if(i>0&&dist(u.x,u.y,s.dest%b.w,s.dest/b.w)>100)u.via=s.leader().goal;
            }
            if(flank>=0)u.via=flank;
        }
    }
    private void reviewFlank(Squad s){
        if(s.flank==null)return;
        int via=s.flank.via();
        boolean obsolete=!b.rock[s.flank.ridge()]||!b.open(via,s.armor);
        boolean moving=false;
        for(Unit u:s.members)if(u.via==via){
            if(obsolete){u.via=-1;u.guided=false;u.field=null;}
            else moving=true;
        }
        if(!moving)s.flank=null;
    }
    private void withdraw(Squad s){
        order(s,FALL_BACK,nearestFriendly(s));
    }
    private void defense(Squad s,Base primary){
        if(s.ambush!=null){
            if(s.ambush.watch(b,s))return;
            s.ambush=null;s.phase=null;
        }
        // A quiet sector can lend its outer screen when the reserve is depleted.
        Base counter=s.reserve?s.relief:primary;
        boolean spare=s.phase==HOLD&&s.site!=counter&&s.post==null&&s.site.owner==1
            &&at(0,s.site)<2&&count(1,s.site,false)>1&&b.tick-s.since>=commander.release*HZ;
        if(counter!=null&&(s.reserve||s.phase==ASSAULT&&s.site==counter
                ||spare&&count(1,counter,false)<3)){
            if(s.phase!=ASSAULT||s.site!=counter)order(s,ASSAULT,counter);
        }else if(s.phase==null||s.phase==ASSAULT){
            Base a=s.reserve?commander.rally(b):defend(s);
            if(a==null){
                if(counter!=null)order(s,ASSAULT,counter);
                return;
            }
            s.rank=count(1,a,true);
            if(!s.reserve&&Ambush.assign(b,s,a))return;
            order(s,HOLD,a);
        }else if(s.site.owner!=1){
            if(at(1,s.site)+5>=at(0,s.site))order(s,ASSAULT,s.site);
            else withdraw(s);
        }
        else if(s.post!=null&&b.building(b.slot(s.post.x,s.post.y))!=s.post)order(s,HOLD,s.site);
        else if(!s.reserve&&s.post==null&&b.tick-s.since>=12*HZ&&at(0,s.site)>4){
            // Swing the screen around the compound only if pressure has changed sides.
            int q=perimeter(s.site,s.id,0,commander.depth);
            if(dist(q%b.w,q/b.w,s.dest%b.w,s.dest/b.w)>64)order(s,HOLD,s.site);
        }
    }
    private void launchWaves(){
        // Commit the entire wave in one planning pass. A squad already in
        // contact counts as ready, and stragglers cannot veto a launch forever.
        for(Base a:fronts){
            int waiting=0,ready=0,oldest=0;
            boolean engaged=false;
            for(Squad s:squads)if(s.team==0&&s.site==a){
                if(s.phase==ASSAULT)engaged=true;
                if(s.phase!=GATHER)continue;
                waiting++;
                oldest=Math.max(oldest,b.tick-s.since);
                int formed=0;
                for(Unit u:s.members)if(dist(u.x,u.y,s.dest%b.w,s.dest/b.w)<64||u.target>=0)formed++;
                if(formed*2>=s.members.size())ready++;
            }
            if(waiting>0&&oldest>=2*HZ&&(engaged||ready*3>=waiting*2||oldest>=20*HZ))
                for(Squad s:squads)if(s.team==0&&s.site==a&&s.phase==GATHER)order(s,ASSAULT,a);
        }
    }
    private void offense(Squad s){
        Base a=s.site;
        int age=b.tick-s.since;
        if(b.raid!=null&&a!=null&&!raidTarget(a)){
            // The objective stays complete even if the defenders recapture it.
            Base next=objective(s);
            if(next!=null)order(s,GATHER,next);
            else if(s.phase!=HOLD){
                s.phase=HOLD;s.post=null;
                for(Unit u:s.members)u.assign(b.cell(u.x,u.y),Battle.HOLD,-1,false);
            }
            return;
        }
        if(s.phase==HOLD){
            if(a.owner!=0)order(s,ASSAULT,a);
            else if(s.post!=null&&b.building(s.post.center)!=s.post)order(s,HOLD,a);
            else if(age>=8*HZ&&at(1,a)<2&&fronts.size()>0){
                boolean mobile=false;
                for(Squad other:squads)if(other.team==0&&other.phase!=HOLD&&other.phase!=FALL_BACK)mobile=true;
                if(!mobile)order(s,GATHER,objective(s));
            }
            return;
        }
        if(s.phase==null){
            Base next=objective(s);
            if(next!=null)order(s,GATHER,next);
        }else if(a.owner==0){
            if(s.phase!=SECURE)order(s,SECURE,a);
            else if(age>=3*HZ){
                boolean guard=false;
                for(Squad other:squads)if(other.team==0&&other.site==a&&other.phase==HOLD)guard=true;
                if(!s.armor&&!guard&&count(0,a,false)>1)order(s,HOLD,a);
                else{
                    Base next=objective(s);
                    if(next!=null)order(s,GATHER,next);
                }
            }
        }else if(!fronts.contains(a)&&!fronts.isEmpty()&&s.leader().target<0){
            order(s,GATHER,objective(s));
        }else if(s.phase==SECURE)order(s,ASSAULT,a);
    }
    // One pressure impulse per squad per impact, even for tightly stacked troops.
    private int impact;
    void incoming(Weapon.Round round){
        if(roster.isEmpty())return;
        impact++;
        Weapon w=round.w;
        float reach=1+w.splash;
        float force=(w.splash>0?.13f:w.kind==Weapon.BULLET?.075f:.05f)/w.burst;
        int budget=32;
        for(int j=Math.max(0,(int)(round.ey-reach));j<=Math.min(b.h-1,(int)(round.ey+reach));j++)
            for(int i=Math.max(0,(int)(round.ex-reach));i<=Math.min(b.w-1,(int)(round.ex+reach));i++)
                for(int k=b.head[b.slot(i,j)];k>=0;k=b.next[k]){
                    if(--budget<0)return;
                    Unit u=b.units[k];
                    if(u.team==round.team||u.hp<=0||u.type>=2||dist(u.x,u.y,round.ex,round.ey)>sq(reach))continue;
                    Squad s=roster.get(u);
                    if(s==null||s.impact==impact||!b.sight(round.ex,round.ey,u.x,u.y))continue;
                    s.impact=impact;
                    s.pressure+=force*(b.covered(u.x,u.y,round.x,round.y)?.5f:1);
                }
    }
    // Alternate only when the relieving team can actually cover the next bound.
    private void bound(Squad s){
        if(s.phase==FALL_BACK||s.ambush!=null)return;
        Unit lead=s.leader();
        int ready=0;
        boolean contact=false;
        for(int i=0;i<s.members.size();i++){
            Unit u=s.members.get(i);
            if(u.target>=0||b.tick-u.fired<HZ)contact=true;
            if(!s.armor&&s.phase==ASSAULT&&s.members.size()>1&&s.site!=null&&
                    b.building(b.cell(u.x,u.y))==null&&dist(u.x,u.y,s.site.x,s.site.y)>sq(s.site.w+2)
                    &&(u.target>=0||u.order==MOVE&&b.nearestEnemy(u.x,u.y,u.team,u.arm.range)>=0))
                ready|=1<<(i%2);
        }
        if(ready==0||s.suppression>=.32f)s.covering=-1;
        else if(s.covering<0||(ready&(1<<s.covering))==0||ready==3&&b.tick>=s.swapAt){
            s.covering=ready==3?(s.covering==0?1:0):ready-1;
            s.swapAt=b.tick+45;
        }
        boolean march=!contact&&s.members.size()>1&&lead.order==ATTACK_MOVE&&
            dist(lead.x,lead.y,s.dest%b.w,s.dest/b.w)>100;
        for(int i=0;i<s.members.size();i++){
            Unit u=s.members.get(i);
            u.leader=null;u.march=1;
            if(u.order!=ATTACK_MOVE&&u.order!=MOVE)continue;
            if(march&&s.covering<0){
                if(i==0)u.march=.87f;
                else{
                    float spacing=s.armor?3:1;
                    u.leader=lead;
                    u.flankOffset=((i%4+1)/2)*(i%2==0?1:-1)*spacing;
                    u.trailOffset=(i/4+1)*spacing;
                    if(dist(u.x,u.y,lead.x,lead.y)>64)lead.march=.7f;
                    else if(lead.speed>.6f){
                        float behind=(lead.x-u.x)*(float)Math.cos(lead.hull)+(lead.y-u.y)*(float)Math.sin(lead.hull);
                        u.march=Math.max(.4f,Math.min(1,(lead.speed+behind-u.trailOffset)/Battle.SPEED[u.type]));
                    }
                }
            }
            boolean dash=s.covering>=0&&i%2!=s.covering
                &&b.building(b.cell(u.x,u.y))==null&&dist(u.x,u.y,s.site.x,s.site.y)>sq(s.site.w+2);
            if(dash&&u.order==ATTACK_MOVE){u.target=-1;u.hide=-1;u.burst=0;u.order=MOVE;}
            else if(!dash&&u.order==MOVE){
                u.order=ATTACK_MOVE;
                u.target=b.nearestEnemy(u.x,u.y,u.team,u.arm.range);
            }
        }
    }
    private void plan(){
        influence();
        int attacking=0,defending=0,heldBack=0;
        for(Squad s:squads){
            if(s.team==0){
                if(s.phase!=HOLD&&s.phase!=FALL_BACK)attacking++;
            }else{
                defending++;
                if(s.reserve)heldBack++;
            }
        }
        // Rebuild the mobile reserve from reinforcements or unengaged screens.
        int desired=(defending+2)/5;
        // Mobile commanders keep armor free to respond from the center.
        if(commander==Commander.MOBILE)for(Squad s:squads)
            if(heldBack<desired&&s.team==1&&s.armor&&s.phase==null&&!s.reserve){
                s.reserve=true;heldBack++;
            }
        for(Squad s:squads)if(s.team==1&&s.phase!=FALL_BACK&&s.phase!=INTERCEPT&&s.ambush==null){
            if(heldBack<desired&&!s.reserve&&(s.phase==null||s.phase==HOLD&&s.post==null&&at(0,s.site)<2)){
                s.reserve=true;heldBack++;s.phase=null;
            }else if(heldBack>desired&&s.reserve){
                s.reserve=false;heldBack--;s.phase=null;
            }
        }
        if(b.raid!=null)interception.review(b,squads);
        fronts(attacking);
        for(Squad s:squads){
            reviewFlank(s);
            if(s.phase==FALL_BACK){
                if(b.tick-s.since<8*HZ)continue;
                s.strength=s.members.size();s.suppression=0;s.phase=null;
            }else if(s.members.size()*2<=s.strength||s.suppression>.52f){
                withdraw(s);continue;
            }
            if(s.team==1&&b.raid!=null)interception.order(b,s);
        }
        Base primary=reserve();
        for(Squad s:squads){
            if(s.phase==FALL_BACK||s.phase==INTERCEPT)continue;
            if(s.team==1)defense(s,primary);
            else offense(s);
        }
        launchWaves();
        for(Squad s:squads)bound(s);
        updateArrows();
    }
    void updateArrows(){
        arrows.clear();
        // Group by approach. A straight line through the ridge would hide a split.
        for(Base a:b.bases)for(int team=0;team<=1;team++){
            float x=0,y=0;int n=0,lanes=0;
            for(Squad s:squads)if(s.team==team&&s.site==a&&(s.phase==GATHER||s.phase==ASSAULT)){
                if(s.flank!=null&&s.leader().via==s.flank.via()){
                    int via=s.flank.via();
                    int bit=via/b.w<s.flank.ridge()/b.w?1:2;
                    if((lanes&bit)==0){
                        arrows.add(new Arrow(s.leader().x,s.leader().y,a.x,a.y,team,via));
                        lanes|=bit;
                    }
                    continue;
                }
                x+=s.leader().x;y+=s.leader().y;n++;
            }
            if(n>0)arrows.add(new Arrow(x/n,y/n,a.x,a.y,team));
        }
        if(b.raid!=null)interception.arrows(squads,arrows);
    }
    void step(){
        if(b.tick!=1&&b.tick%15!=0)return;
        for(Iterator<Squad> it=squads.iterator();it.hasNext();){
            Squad s=it.next();
            s.members.removeIf(u->{
                if(u.hp>0)return false;
                roster.remove(u);return true;
            });
            if(s.members.isEmpty()){it.remove();continue;}
            int hp=s.health();
            s.suppression=Math.min(1,s.suppression*.82f+Math.max(0,s.health-hp)/(float)Math.max(1,s.health)
                +s.pressure/(float)Math.sqrt(s.members.size()));
            s.pressure=0;
            s.health=hp;
        }
        form(recruits);
        plan();
    }
}
