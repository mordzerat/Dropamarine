package dropamarine;

import static dropamarine.InterfaceFont.Style.*;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.*;
import java.util.*;
import java.util.List;
import org.lwjgl.input.Keyboard;
import static dropamarine.Battle.*;
import static dropamarine.Canvas.*;

final class TacticalPanel implements CustomUIPanelPlugin {
    static final int TOP=65,BOTTOM=568;
    final Battle b;
    final SupportUI support=new SupportUI();
    final Theater theater;
    int roofMode;
    boolean interiors(){return roofMode==0?zoom>=40:roofMode==1;}
    void roofs(){
        for(FloorPlan plan:b.plans){
            plan.occupants[0]=plan.occupants[1]=0;
            plan.open=interiors();
        }
        for(Unit u:b.units)if(u!=null&&u.hp>0&&u.type<2){
            FloorPlan plan=b.building(b.cell(u.x,u.y));
            if(plan==null)continue;
            plan.occupants[u.team]++;
            if(roofMode==0&&zoom>=20)plan.open=true;
        }
    }
    boolean hidden(int cell){
        FloorPlan plan=b.building(cell);
        return plan!=null&&!plan.open;
    }
    void changeRoofs(){
        roofMode=(roofMode+1)%3;
        say(roofMode==0?"Automatic cutaway on close zoom":roofMode==1?"Interiors visible":"Roofs visible");
    }
    static final float MARK=1.1f;
    float markerX,markerY,markerTime;
    final Invasion session;
    final List<Dropship> ships;
    final int[] manifest=new int[MAX];
    final boolean[] keys=new boolean[256];
    final Batch batch=new Batch();
    CustomVisualDialogDelegate.DialogCallbacks callback;
    PositionAPI pos;
    boolean confirmed,grab,paused,fast,planning=true,drag,attack,ask,done,mapDrag,survey;
    int mx,my,ax,ay,recipient,priority,action=-1,summaryPage,frame,raidProgress;
    static final int TABS=1160;
    float zoom,cx,cy,elapsed,noticeTime;
    String notice="";
    int lastHot;
    // Interface time keeps running through a tactical pause. Battle time is b.tick.
    float clock,landedTime=-99,endAge,bannerTime=-99;
    float gx,gy,gz,glide;
    String bannerTitle="",bannerNote="";
    int bannerColor,markerColor=CYAN;
    float fromX,fromY;
    final int[] flanks={-1,-1};
    record Line(String text,int color,float born){}
    record Ping(float x,float y,int color,float born){}
    final ArrayDeque<Line> feed=new ArrayDeque<>();
    final ArrayDeque<Ping> pings=new ArrayDeque<>();
    final float[] shown={100,100},stage={100,100};
    int[] held;
    float[] alarm;
    boolean[] razed;
    boolean drained;
    /** Follow the battle for alerts. */
    void track(){
        int n=b.bases.size();
        held=new int[n];alarm=new float[n];razed=new boolean[n];drained=false;
        for(int i=0;i<n;i++){held[i]=b.bases.get(i).owner;razed[i]=b.bases.get(i).hp<=0;}
        for(int i=0;i<2;i++)shown[i]=stage[i]=b.morale[i];
        feed.clear();pings.clear();bannerTime=landedTime=-99;endAge=0;
    }
    TacticalPanel(Invasion i){this(i.battle,i);}
    TacticalPanel(Battle battle,Invasion i){
        session=i;ships=i==null?List.of():i.ships;
        b=battle;theater=new Theater(b);track();
        zoom=fit();cx=b.w*.5f;cy=b.h*.5f;
        if(i==null)manifest[0]=Math.min(100,b.capacity(0,0));
    }
    float fit(){return Math.min(800f/b.w,(BOTTOM-TOP)/(float)b.h);}
    float sx(float x){return 600+(x-cx)*zoom;}
    float sy(float y){return (BOTTOM+TOP)*.5f+(y-cy)*zoom;}
    float wx(float x){return cx+(x-600)/zoom;}
    float wy(float y){return cy+(y-(TOP+BOTTOM)*.5f)/zoom;}
    void camera(){
        float dx=Math.min(b.w*.5f,600/zoom),dy=Math.min(b.h*.5f,(BOTTOM-TOP)*.5f/zoom);
        cx=Math.max(dx,Math.min(b.w-dx,cx));cy=Math.max(dy,Math.min(b.h-dy,cy));
    }
    /** The panel owns every key and button. Separate because both interfaces declare advance(float). */
    final class Window implements CustomVisualDialogDelegate {
        public void init(CustomPanelAPI panel,DialogCallbacks callbacks){pos=panel.getPosition();callback=callbacks;}
        public CustomUIPanelPlugin getCustomPanelPlugin(){return TacticalPanel.this;}
        public float getNoiseAlpha(){return 0;}
        public void advance(float amount){}
        public void reportDismissed(int option){finish();}
    }
    void finish(){
        if(done)return;
        done=true;
        // Raids return to the native raid result rules in the original market dialog.
        boolean fought=session!=null&&b.started;
        try{
            // The host may dismiss a dialog without another advance(). A
            // committed withdrawal must still resolve movement and losses.
            while(b.withdrawal.active&&b.state==RUNNING&&b.withdrawal.remaining>0)b.step();
            if(session!=null)session.settle(confirmed?action:4,recipient,priority);
        }finally{
            if(callback!=null)callback.dismissDialog();
            if(fought&&b.raid==null&&session.dialog!=null)session.dialog.dismiss();
        }
    }
    void exit(int choice){
        action=choice;confirmed=true;finish();
    }
    int pickupWindow,raidPage;
    void leave(){
        if(extracting())return;
        support.close();
        if(!b.started){exit(4);return;}
        drag=grab=mapDrag=false;
        ask=true;
        pickupWindow=b.withdrawal.window(b);
    }
    void locateRear(){
        Unit rear=null;
        float longest=-1;
        for(Unit u:b.units)if(u!=null&&u.team==0&&u.hp>0){
            float time=b.withdrawal.travel(b,u,u.goal);
            if(time>longest){rear=u;longest=time;}
        }
        if(rear!=null){
            look(rear.x,rear.y,15);
            ping(rear.x,rear.y,GOLD);
        }
    }
    boolean extracting(){return b.withdrawal.active;}
    void extract(){
        if(extracting()||!b.started||b.state!=RUNNING)return;
        support.close();
        ask=paused=planning=attack=drag=grab=mapDrag=survey=false;
        Arrays.fill(manifest,0);
        markerTime=noticeTime=0;
        b.withdrawal.begin(b);
        overview();
        sound("ui_right_click_command_given");
        banner(b.raid==null?"Withdrawing":"Extracting","All units are returning to the ships.",CYAN);
    }
    void escape(){
        if(b.state!=RUNNING){
            if(endAge<END_DELAY)return;
            if(b.raid==null&&b.state==WON&&session!=null)action=-1;else exit(4);
        }
        else if(ask)ask=false;
        else if(support.open)support.close();
        else if(attack)attack=false;
        else if(planning&&b.started&&b.active[0]>0)backToFight();
        else leave();
    }
    /** Clicks meant for the battle must not land on the report that replaces it. */
    static final float END_DELAY=.7f;
    public void positionChanged(PositionAPI p){pos=p;}
    public void renderBelow(float a){}
    public void buttonPressed(Object id){}
    public void render(float a){
        if(pos!=null&&a>0)batch.draw(this,pos.getX(),pos.getY()+pos.getHeight(),pos.getWidth()/1200f,a);
    }
    void sound(String id){if(callback!=null)Global.getSoundPlayer().playUISound(id,1,.6f);}
    void say(String s){notice=s;noticeTime=3;}
    void refuse(String s){say(s);sound("ui_button_disabled_pressed");}
    void log(String s,int color){
        feed.addLast(new Line(s,color,clock));
        if(feed.size()>5)feed.removeFirst();
    }
    void ping(float x,float y,int color){
        pings.addLast(new Ping(x,y,color,clock));
        if(pings.size()>12)pings.removeFirst();
    }
    void banner(String title,String note,int color){
        bannerTitle=title;bannerNote=note;bannerColor=color;bannerTime=clock;
    }
    void watch(){
        while(!b.command.messages.isEmpty())log(b.command.messages.poll(),GOLD);
        if(b.raid!=null&&b.raid.done()>raidProgress){
            raidProgress=b.raid.done();
            boolean all=raidProgress==b.raid.total();
            banner(all?"All targets secured":"Target secured",all?
                "Press [X] to call the dropships.":"Continue the raid or press [X] to extract with what you have.",CYAN);
            sound("ui_objective_constructed");
        }
        for(int i=0;i<held.length;i++){
            Base base=b.bases.get(i);
            String name=cut(base.site.name(),18);
            boolean ours=base.owner==0;
            int color=Overlay.color(base);
            if(base.owner!=held[i]){
                held[i]=base.owner;alarm[i]=clock+8;
                log(name+(base.owner<0?" neutralized":ours?" secured":" lost"),color);
                ping(base.x,base.y,color);
                if(base.owner>=0)sound(ours?"ui_objective_constructed":"cr_playership_warning");
                if(b.raid==null&&i==0&&base.owner>=0)banner(ours?"Headquarters secured":"Headquarters lost",
                    ours?"Hold the site until the garrison surrenders.":"The garrison has retaken the headquarters.",color);
            }else if(ours&&base.capture>-1&&clock>alarm[i]){
                alarm[i]=clock+15;
                log(name+" under attack",GOLD);ping(base.x,base.y,GOLD);
            }
            if(base.hp<=0&&!razed[i]){razed[i]=true;log(name+" destroyed",GOLD);}
        }
        if(!drained&&b.aiWaves>0&&power(b.reserve[1])==0){
            drained=true;log("Garrison reserves exhausted",CYAN);
        }
        // Mark the location of contact without giving away a quiet ambush.
        while(!b.command.alerts.isEmpty()){
            var contact=b.command.alerts.remove();
            int q=contact.cell();
            log(cut(contact.message(),45),RED);
            ping(q%b.w+.5f,q/b.w+.5f,RED);
        }
        for(int team=0;team<2;team++)for(int mark:new int[]{50,25})
            if(b.morale[team]<=mark&&stage[team]>mark){
                stage[team]=mark;
                log(team==1?mark==50?"Garrison morale failing":"Garrison close to breaking"
                    :mark==50?"Our morale is slipping":"Our force is close to breaking",team==1?CYAN:RED);
                if(team==0)sound("cr_playership_warning");
            }
    }
    int selected(){
        int n=0;for(Unit u:b.units)if(u!=null&&u.hp>0&&u.selected)n++;return n;
    }
    int cost(int[] prices){return Invasion.cost(manifest,prices);}
    boolean legal(){return lacking(false)==null;}
    /** The first limit the manifest breaks, in words. Null when it can land. */
    String lacking(boolean compact){
        if(b.shipCount==0)return compact?"No landing ships":"No landing ships available";
        int crew=cost(MEN);
        if(b.landed+crew>b.men)return compact?"No marines":"No more marines in orbit";
        if(b.committed+cost(GUNS)>b.guns)return compact?"Low armaments":"Not enough heavy armaments in orbit";
        if(b.foodFor(crew)+b.eaten>b.food)return compact?"Out of food":"Not enough food. Each 10 personnel eat 1 unit";
        if(b.used[0]+cost(DP)>b.share)return compact?"Capture sites":"Deployment points full. Secure objectives to raise the limit";
        int count=b.count();
        for(int n:manifest)count+=n;
        if(count>CAP)return compact?"Unit cap reached":"Battlefield full. The unit cap is "+CAP;
        return null;
    }
    /** A marine is the least expensive unit, so this also tells us when no wave can land. */
    String dropStatus(){
        int free=Math.max(0,b.share-b.used[0]);
        int room=b.capacity(0,0);
        String detail=room==0?shortage(0,true):room==1?"1 marine":"Up to "+room+" marines";
        return free+" DP free / "+detail;
    }
    String shortage(int k){return shortage(k,false);}
    String shortage(int k,boolean compact){
        manifest[k]++;
        String reason=lacking(compact);
        manifest[k]--;
        return reason;
    }
    void change(int k,int n){
        if(n<0)manifest[k]=Math.max(0,manifest[k]+n);
        for(int i=0;i<n;i++){
            String reason=shortage(k);
            if(reason!=null){refuse(reason);break;}
            manifest[k]++;
        }
    }
    boolean armorSelected(){
        boolean armor=false;
        for(Unit u:b.units)if(u!=null&&u.hp>0&&u.selected&&u.team==0){
            if(u.type<2)return false;
            armor=true;
        }
        return armor;
    }
    void autofill(){autofill(false);}
    void autofill(boolean infantry){
        Arrays.fill(manifest,0);
        for(boolean added=true;added;){
            added=false;
            for(int k=infantry?1:MAX-1;k>=0;k--)for(int i=0;i<(k==0?12:k==1?4:k==2?2:1);i++)
                if(shortage(k)==null){manifest[k]++;added=true;}
        }
        if(cost(MEN)==0)refuse(shortage(0));else noticeTime=0;
    }
    void armor(){
        int[] next=b.armorPlan();
        if(power(next)==0){
            if(b.men<=b.landed||b.food*10<=b.landed)refuse("No crew or food left for armor");
            else if(b.guns-b.committed<GUNS[2])refuse("Armor needs at least five heavy armaments");
            else if(b.share-b.used[0]<DP[2])refuse("Armor needs at least 10 free DP. Secure another objective.");
            else if(b.count()>=CAP)refuse("Battlefield full");
            else refuse("A tank needs three crew. One pilot can land a mech with 10 armaments and 15 DP.");
            return;
        }
        System.arraycopy(next,0,manifest,0,MAX);
        noticeTime=0;
    }
    void deploy(){
        if(extracting())return;
        if(cost(MEN)==0){refuse(shortage(0)==null?"Choose units or a force preset first":shortage(0));return;}
        String reason=lacking(false);
        if(reason!=null){refuse(reason);return;}
        boolean first=!b.started;
        if(session!=null&&!session.shipsPresent()){
            refuse("Landing ships unavailable. Reopen the landing plan to assign your fleet.");
            return;
        }
        if(first&&session!=null&&!session.commitLanding()){
            refuse(b.raid==null?"Landing unavailable. Reopen military options to check the battle and fleet.":"Raid conditions changed. Return to the objective picker.");
            return;
        }
        landedTime=clock;
        b.waveUnits=0;
        int last=b.seq;
        for(int i=0;i<MAX;i++)b.deploy(0,i,manifest[i]);
        Arrays.fill(manifest,0);
        for(Unit u:b.units)if(u!=null)u.selected=u.team==0&&u.id>last;
        b.reinforce();
        b.indexUnits();
        planning=false;paused=true;attack=false;
        sound("ui_raid_prepared");sound("dropamarine_liftoff");
        if(first&&b.raid!=null)banner(b.raid.sabotage?"Sabotage":"Ground raid",b.raid.sabotage?
            "Capture the gold targets or damage them by 50%. Press [X] to extract.":
            "Capture the gold targets. Press [X] to extract when ready.",GOLD);
        else if(first&&armorSelected())
            banner("Armor deployed","Hold sites from outside. [A] + click demolishes occupied buildings.",CYAN);
        else if(first)banner("Landing complete","Troops selected. Give an order, then press [Space].",CYAN);
        else{log("Reinforcements down",CYAN);say("New troops selected. Give an order, then press [Space]");}
    }
    @Override public void advance(float dt){
        if(done)return;
        noticeTime-=dt;markerTime-=dt;frame++;clock+=dt;
        for(int i=0;i<2;i++)shown[i]+=(b.morale[i]-shown[i])*Math.min(1,dt*1.6f);
        if(b.state!=RUNNING)endAge+=dt;
        if(!b.started&&!ask){theater.district.time+=dt;b.scenery.idle(dt);}
        if(keys[Keyboard.KEY_RIGHT]||keys[Keyboard.KEY_LEFT]||keys[Keyboard.KEY_DOWN]||keys[Keyboard.KEY_UP])glide=0;
        if(glide>0){
            glide-=dt;
            float k=glide<=0?1:1-(float)Math.exp(-dt*9);
            zoom+=(gz-zoom)*k;cx+=(gx-cx)*k;cy+=(gy-cy)*k;
        }
        float pan=dt*460/zoom;
        cx+=pan*((keys[Keyboard.KEY_RIGHT]?1:0)-(keys[Keyboard.KEY_LEFT]?1:0));
        cy+=pan*((keys[Keyboard.KEY_DOWN]?1:0)-(keys[Keyboard.KEY_UP]?1:0));
        camera();
        if(paused||planning||ask||b.state!=RUNNING)return;
        elapsed+=Math.min(.15f,dt)*(fast?3:1);
        while(elapsed>=1f/HZ&&b.state==RUNNING){
            b.step();elapsed-=1f/HZ;
            if(!extracting()&&b.active[0]==0&&b.state==RUNNING){support.close();planning=true;attack=drag=false;refuse("No survivors on the ground. Send reinforcements or end the battle.");break;}
        }
        if(b.state==RUNNING)watch();
        hear(dt);
        if(b.state!=RUNNING)ended();
    }
    /** Time until each sound may play again, and how long the two continuous weapons keep humming. */
    final float[] quiet=new float[32];
    float beam,flame;
    static final String[] EFFECTS={"dropamarine_burst","dropamarine_blast","dropamarine_fuel","dropamarine_collapse"};
    static final float[] LOUD={.34f,.55f,.95f,.85f},PAUSE={.11f,.2f,.7f,.6f};
    /** Close to the camera is loud, off screen is distant. */
    float loudness(float x,float y){
        float u=sx(x)-600,v=sy(y)-(TOP+BOTTOM)*.5f,off=(float)Math.sqrt(sq(u/600)+sq(v/252));
        return Math.max(.12f,(.45f+.55f*Math.min(1,zoom/30))*(off<1?1-.3f*off:.7f/(off*off)));
    }
    void hear(float dt){
        for(int i=0;i<quiet.length;i++)quiet[i]-=dt;
        beam-=dt*3;flame-=dt*3;
        int played=0;
        // Explosions first. They are rarer and matter more than one more rifle.
        for(int pass=0;pass<2;pass++)for(Weapon.Noise n:b.noises){
            boolean effect=n.kind()>=Weapon.BURST;
            if(effect!=(pass==0))continue;
            float near=loudness(n.x(),n.y());
            if(!effect&&Weapon.ALL[n.kind()].kind==Weapon.BEAM){beam=Math.max(beam,near);continue;}
            if(!effect&&Weapon.ALL[n.kind()].kind==Weapon.FLAME){flame=Math.max(flame,near);continue;}
            if(callback==null||quiet[n.kind()]>0||played>=5)continue;
            int k=n.kind()-Weapon.BURST;
            Weapon w=effect?null:Weapon.ALL[n.kind()];
            quiet[n.kind()]=effect?PAUSE[k]:w.kind==Weapon.BULLET?.1f:.14f;
            Global.getSoundPlayer().playUISound(effect?EFFECTS[k]:w.sound,.92f+.16f*(float)Math.random(),near*(effect?LOUD[k]:w.volume));
            played++;
        }
        b.noises.clear();
        if(callback==null)return;
        if(beam>0)Global.getSoundPlayer().playUILoop("high_intensity_laser_loop",1,.4f*Math.min(1,beam*1.5f));
        if(flame>0)Global.getSoundPlayer().playUILoop("dropamarine_flame",1,.6f*Math.min(1,flame*1.5f));
    }
    void ended(){
        support.close();
        sound(b.state==LOST?"cr_playership_critical":"ui_raid_finished");
        drag=grab=attack=false;Arrays.fill(keys,false);endAge=0;
    }
    boolean railed(){return sx(0)>=195&&sx(b.w)<=1005;}
    boolean onMap(){return my>=TOP&&my<BOTTOM&&mx>=0&&mx<1200;}
    /** Side list with the whole map in view, small tabs on the right edge when zoomed in. */
    int row(){return Math.min(58,408/b.bases.size());}
    int tab(){return Math.min(28,(BOTTOM-TOP-16)/(b.bases.size()+1));}
    void look(float x,float y,float z){gx=x;gy=y;gz=z;glide=.8f;}
    void overview(){look(b.w*.5f,b.h*.5f,fit());}
    void locate(int i){Base base=b.bases.get(i);look(base.x,base.y,15);}
    /** Site under the pointer, or -1. */
    int site(){
        if(!onMap())return -1;
        float x=wx(mx),y=wy(my);
        for(int i=0;i<b.bases.size();i++){
            Base base=b.bases.get(i);
            if(Math.abs(x-base.x)<=base.w&&Math.abs(y-base.y)<=base.h)return i;
        }
        return -1;
    }
    boolean press(int x,int y,int w,int h){
        if(!in(x,y,w,h))return false;
        sound("ui_button_pressed");return true;
    }
    boolean in(int x,int y,int w,int h){return mx>=x&&my>=y&&mx<x+w&&my<y+h;}
    int pick(int team){
        float best=Float.MAX_VALUE;int hit=-1;
        for(int i=0;i<CAP;i++){
            Unit u=b.units[i];if(u==null||u.team!=team||u.hp<=0)continue;
            if(hidden(b.cell(u.x,u.y)))continue;
            float d=dist(wx(mx),wy(my),u.x,u.y);
            if(d<=sq(Math.max(u.type<2?.3f:0,RADIUS[u.type])+3/zoom)&&d<=best){best=d;hit=i;}
        }
        return hit;
    }
    void select(boolean add,boolean same){
        int one=pick(0);
        boolean box=Math.abs(mx-ax)+Math.abs(my-ay)>6;
        FloorPlan roof=b.building(b.cell(wx(mx),wy(my)));
        boolean group=one<0&&roof!=null&&!roof.open;
        for(int i=0;i<CAP;i++){
            Unit u=b.units[i];if(u==null||u.team!=0||u.hp<=0)continue;
            float x=sx(u.x),y=sy(u.y);
            boolean match=box?x>=Math.min(mx,ax)&&x<=Math.max(mx,ax)&&y>=Math.min(my,ay)&&y<=Math.max(my,ay)
                :group?b.building(b.cell(u.x,u.y))==roof:one==i||same&&one>=0&&u.type==b.units[one].type;
            u.selected=match||add&&u.selected;
        }
    }
    void order(boolean queued,boolean forceAttack){order(wx(mx),wy(my),pick(1),queued,forceAttack);}
    void order(float px,float py,int focus,boolean queued,boolean forceAttack){
        if(extracting())return;
        int dest=b.cell(px,py),mode=forceAttack?ATTACK_MOVE:MOVE;
        int building=b.blocks[dest]-1;
        FloorPlan plan=b.building(dest);
        boolean enter=plan!=null&&!forceAttack;
        if(plan!=null)focus=-1;
        if(enter)mode=ATTACK_MOVE;
        else if(focus>=0&&!(building>=0&&forceAttack))mode=FOCUS;
        else if(building>=0){
            focus=-1;
            Base base=b.bases.get(building);
            if(forceAttack&&base.owner!=0){focus=CAP+building;mode=FOCUS;}
            else mode=ATTACK_MOVE;
            dest=b.approach(base);
        }
        int n=selected(),index=0;
        boolean demolish=focus>=CAP,foot=false;
        int cols=(int)Math.ceil(Math.sqrt(n));
        if(n==0){attack=false;refuse("Select your troops first");return;}
        markerX=px;markerY=py;markerTime=MARK;fromX=fromY=0;
        var armor=ArmorFormation.manual(b,dest,plan,focus,queued);
        for(Unit u:b.units)if(u!=null&&u.selected&&u.hp>0){
            b.command.manual(u);
            int goal=dest;fromX+=u.x/n;fromY+=u.y/n;
            if(u.type>=2){
                boolean shell=forceAttack&&building==-2&&focus<0;
                demolish|=shell;
                armor.assign(u,shell?FOCUS:mode,shell?CAP+b.bases.size()+dest:focus,queued);
                continue;
            }
            if(enter){
                foot|=u.type<2;
                b.enter(u,plan,queued);
                continue;
            }
            // Reuse a small set of shared approach lanes even for large selections.
            if(n>12&&focus<0){
                int dx=(index%cols*3)/cols-1,dy=(index/cols*3)/cols-1;
                goal=b.cell(dest%b.w+dx*2,dest/b.w+dy*2);
            }
            int current=u.focusId;
            if(focus>=0&&focus<CAP)u.focusId=b.units[focus].id;
            if(forceAttack&&building==-2&&focus<0&&(plan!=null||u.type>=2)){
                demolish=true;
                u.assign(dest,FOCUS,CAP+b.bases.size()+dest,queued);
            }else u.assign(goal,mode,focus,queued);
            if(queued&&u.queue!=null&&!u.queue.isEmpty())u.focusId=current;
            index++;
        }
        flanks[0]=flanks[1]=-1;
        b.command.updateArrows();
        if(!enter&&n>12&&!queued&&(focus<0||focus>=CAP))wings(dest);
        attack=false;markerColor=mode==MOVE?CYAN:mode==FOCUS||demolish?RED:GOLD;
        sound("ui_right_click_command_given");
        if(enter&&!foot&&plan.occupants[1]>0&&building>=0&&b.bases.get(building).owner!=0)
            say("Garrison blocks capture. Send infantry or use [A] + click to demolish, then [Shift] + right-click to advance.");
        else say((queued?"Queued  /  ":"")+(enter?foot?"Clear and hold":"Support outside":demolish?"Demolish":mode==FOCUS?"Focus fire":mode==MOVE?"Move":"Attack move")+"  /  "+n+" units");
    }
    /** A large force advances as a centre and two wings. Troops keep to the side they already stand on. */
    void wings(int dest){
        List<Unit> force=new ArrayList<>();
        for(Unit u:b.units)if(u!=null&&u.selected&&u.hp>0)force.add(u);
        float ex=dest%b.w+.5f,ey=dest/b.w+.5f,dx=ex-fromX,dy=ey-fromY;
        force.sort(Comparator.comparingDouble(u->(u.y-fromY)*dx-(u.x-fromX)*dy));
        int left=flanks[0]=b.flank(fromX,fromY,ex,ey,-1),right=flanks[1]=b.flank(fromX,fromY,ex,ey,1),n=force.size();
        for(int i=0;i<n;i++)force.get(i).via=i*3<n?left:i*3>=2*n?right:-1;
    }
    void hold(){
        attack=false;
        if(selected()==0){refuse("Select your troops first");return;}
        for(Unit u:b.units)if(u!=null&&u.selected&&u.hp>0){
            b.command.manual(u);
            u.assign(b.cell(u.x,u.y),HOLD,-1,false);
        }
        markerTime=0;
        b.command.updateArrows();
        sound("ui_right_click_command_given");say("Hold position");
    }
    void advanceOrder(){
        attack=false;
        int n=selected();
        if(n==0){refuse("Select your troops first");return;}
        markerTime=0;
        b.command.advance();
        sound("ui_right_click_command_given");
        say(n+" units advancing. Right-click to redirect them.");
    }
    void aim(){
        if(!attack&&selected()==0)refuse("Select your troops first");
        else attack=!attack;
    }
    /** Pressing a group that is already selected moves the camera to it. */
    void group(int bit,int number){
        int n=0;boolean same=true;float x=0,y=0;
        for(Unit u:b.units)if(u!=null&&u.team==0&&u.hp>0){
            boolean member=(u.group&bit)!=0;
            if(member){n++;x+=u.x;y+=u.y;}
            if(member!=u.selected)same=false;
        }
        if(n==0){refuse("Group "+number+" is empty. [Ctrl+"+number+"] assigns the selection");return;}
        if(same)look(x/n,y/n,Math.max(zoom,24));
        for(Unit u:b.units)if(u!=null&&u.team==0&&u.hp>0)u.selected=(u.group&bit)!=0;
        say("Group "+number+"  /  "+n+" units");
    }
    void only(int type){
        boolean any=false;
        for(Unit u:b.units)if(u!=null&&u.team==0&&u.hp>0&&u.type==type)any=true;
        if(!any){refuse("No "+NAME[type].toLowerCase(Locale.ROOT)+" units on the ground");return;}
        for(Unit u:b.units)if(u!=null)u.selected=u.team==0&&u.hp>0&&u.type==type;
    }
    void reinforce(){
        if(!b.started||b.state!=RUNNING||extracting())return;
        support.close();
        planning=true;
        drag=attack=false;
        noticeTime=0;
    }
    void backToFight(){
        if(!b.started||b.active[0]==0){
            say(b.started?"Send reinforcements or withdraw":"Deploy troops to begin");
            return;
        }
        Arrays.fill(manifest,0);
        noticeTime=0;
        planning=false;
    }
    void plan(int k){
        switch(k){
            case Keyboard.KEY_1 -> {if(!b.started)leave();}
            case Keyboard.KEY_RETURN,Keyboard.KEY_NUMPADENTER -> deploy();
            case Keyboard.KEY_M -> autofill();
            case Keyboard.KEY_A -> armor();
            case Keyboard.KEY_N -> autofill(true);
            case Keyboard.KEY_C -> {Arrays.fill(manifest,0);noticeTime=0;}
            case Keyboard.KEY_SPACE,Keyboard.KEY_R -> backToFight();
        }
    }
    enum Tool {
        PAUSE(224,133,Keyboard.KEY_SPACE),SPEED(361,91,Keyboard.KEY_F),ROOFS(456,102,Keyboard.KEY_I),
        TERRAIN(562,106,Keyboard.KEY_T),OVERVIEW(672,146,Keyboard.KEY_HOME);
        final int x,w,key;
        Tool(int x,int w,int key){this.x=x;this.w=w;this.key=key;}
        String label(TacticalPanel p){
            return switch(this){
                case PAUSE -> p.paused?"Resume [Space]":"Pause [Space]";
                case SPEED -> p.fast?"3x [F]":"1x [F]";
                case ROOFS -> "Roofs [I]";
                case TERRAIN -> "Terrain [T]";
                case OVERVIEW -> "Overview [Home]";
            };
        }
        boolean active(TacticalPanel p){
            return switch(this){
                case PAUSE -> p.paused;
                case SPEED -> p.fast;
                case ROOFS -> p.roofMode!=0;
                case TERRAIN -> p.survey;
                case OVERVIEW -> p.railed();
            };
        }
    }
    static final Tool[] TOOLS=Tool.values();
    void key(int k,boolean ctrl){
        if(extracting())return;
        if(!ctrl&&k==Keyboard.KEY_B){support.toggle(this);return;}
        if(support.open&&k!=Keyboard.KEY_R&&k!=Keyboard.KEY_SPACE&&k!=Keyboard.KEY_F){
            if(!ctrl)support.key(this,k);
            return;
        }
        if(k>=Keyboard.KEY_1&&k<=Keyboard.KEY_9){
            int number=k-Keyboard.KEY_1+1,bit=1<<(number-1);
            if(!ctrl){group(bit,number);return;}
            int n=selected();
            for(Unit u:b.units)if(u!=null&&u.team==0&&u.hp>0)u.group=u.selected?u.group|bit:u.group&~bit;
            say(n==0?"Group "+number+" cleared":"Assigned "+n+" units to group "+number);return;
        }
        if(k==Keyboard.KEY_SPACE)paused=!paused;
        if(k==Keyboard.KEY_F)fast=!fast;
        if(k==Keyboard.KEY_H)hold();
        if(k==Keyboard.KEY_G)advanceOrder();
        if(k==Keyboard.KEY_R)reinforce();
        if(k==Keyboard.KEY_A&&ctrl){for(Unit u:b.units)if(u!=null&&u.team==0&&u.hp>0)u.selected=true;}
        if(k==Keyboard.KEY_A&&!ctrl)aim();
    }
    void click(boolean right,boolean shift,boolean ctrl){
        if(b.state!=RUNNING){
            if(endAge>=END_DELAY)clickReport(right);
            return;
        }
        if(ask){
            if(!right&&press(242,640,207,30))extract();
            else if(!right&&press(242,674,207,30))ask=false;
            return;
        }
        if(support.open&&right){support.close();return;}
        if(onMap()){
            int count=b.bases.size();
            if(railed()){
                if(mx>=1006){
                    if(b.raid!=null&&b.raid.total()>RaidUI.PER_PAGE){
                        if(raidPage>0&&press(1014,477,85,25)){raidPage--;return;}
                        if((raidPage+1)*RaidUI.PER_PAGE<b.raid.total()&&press(1105,477,87,25)){raidPage++;return;}
                    }
                    int i=b.raid!=null?RaidUI.targetAt(this):my<115?-1:(my-115)/row();
                    if(i>=0&&i<count){sound("ui_button_pressed");locate(i);}
                    return;
                }
                if(mx<194)return;
            }else if(mx>=TABS&&my>=TOP+8&&my<TOP+8+tab()*(count+1)){
                int i=(my-TOP-8)/tab()-1;
                sound("ui_button_pressed");
                if(i<0)overview();else locate(i);
                return;
            }
        }
        if(support.open&&!in(12,582,200,124)){
            support.click(this);return;
        }
        if(!planning&&!right){
            for(Tool t:TOOLS)if(press(t.x,690,t.w,26)){press(t.key,false,false);return;}
            if(!extracting()&&press(1001,624,186,38)){leave();return;}
        }
        if(in(12,582,200,124)){
            if(right&&!planning&&!extracting())order((mx-12)*b.w/200f,(my-582)*b.h/124f,-1,shift,attack);
            else{mapDrag=true;panMap();}
            return;
        }
        if(extracting()){
            if(!right&&press(844,675,328,31))locateRear();
            return;
        }
        if(planning){
            for(int k=0;k<MAX;k++)if(press(224+k*150,595,149,91)){
                int step=ctrl?50:shift?10:1;change(k,right?-step:step);
            }
            if(right)return;
            if(in(982,595,205,31))deploy();
            if(press(982,630,99,26))autofill();
            if(press(1088,630,99,26))armor();
            if(press(982,660,99,26))autofill(true);
            if(press(1088,660,99,26))plan(Keyboard.KEY_C);
            if(press(982,690,205,26)){
                if(b.started&&b.active[0]>0)backToFight();else leave();
            }
            if(onMap()){grab=true;ax=mx;ay=my;}
            return;
        }
        for(int k=0;k<MAX;k++)if(in(224+k*119,573,118,47)){only(k);sound("ui_button_pressed");return;}
        if(press(224,624,106,38)){aim();return;}
        if(press(334,624,115,38)){advanceOrder();return;}
        if(press(453,624,91,38)){hold();return;}
        if(press(548,624,270,38)){reinforce();return;}
        if(press(829,624,168,38)){support.toggle(this);return;}
        if(press(1076,573,111,19)){key(Keyboard.KEY_A,true);return;}
        int slot=0;
        for(int i=0;i<9;i++)if(members(i)>0&&press(829+40*slot++,687,38,28)){key(Keyboard.KEY_1+i,ctrl);return;}
        if(!onMap())return;
        if(right||attack)order(shift,attack);
        else {ax=mx;ay=my;drag=true;}
    }
    int members(int group){
        int n=0;for(Unit u:b.units)if(u!=null&&u.team==0&&u.hp>0&&(u.group&1<<group)!=0)n++;return n;
    }
    boolean allowed(int outcome){
        return outcome==1?canGive():outcome!=2||session.canLiberate();
    }
    void clickReport(boolean right){
        if(summaryPage>0&&press(342,452,82,28))summaryPage--;
        else if(biggerPage()&&press(779,452,82,28))summaryPage++;
        if(b.raid!=null||b.state!=WON||session==null){
            if(press(496,560,210,38))exit(4);
            return;
        }
        if(action==3&&press(367,494,470,31)){
            int n=Plunder.PRIORITY.length;
            priority=(priority+(right?n-1:1))%n;
        }else if(action!=3&&canGive()&&press(367,494,470,31)){
            int n=session.recipients.size();
            recipient=(recipient+(right?n-1:1))%n;action=1;
        }
        for(int i=0;i<5;i++)if(in(295+i*124,535,116,39)){
            if(allowed(i)){action=i;sound("ui_button_pressed");}
            else sound("ui_button_disabled_pressed");
        }
        if(action>=0&&press(496,640,210,38))exit(action);
    }
    void panMap(){glide=0;cx=(mx-12)*b.w/200f;cy=(my-582)*b.h/124f;camera();}
    void zoom(float factor,float x,float y){
        glide=0;
        float u=cx+(x-600)/zoom,v=cy+(y-(TOP+BOTTOM)*.5f)/zoom;
        zoom=Math.min(72,Math.max(fit(),zoom*factor));
        cx=u-(x-600)/zoom;cy=v-(y-(TOP+BOTTOM)*.5f)/zoom;camera();
    }
    void press(int k,boolean ctrl,boolean shift){
        if(k==Keyboard.KEY_ESCAPE){escape();return;}
        boolean enter=k==Keyboard.KEY_RETURN||k==Keyboard.KEY_NUMPADENTER;
        if(b.state!=RUNNING){
            if(endAge<END_DELAY)return;
            boolean decide=b.raid==null&&b.state==WON&&session!=null;
            if(k==Keyboard.KEY_P&&summaryPage>0)summaryPage--;
            if(k==Keyboard.KEY_N&&biggerPage())summaryPage++;
            if(!decide){
                if(enter||k==Keyboard.KEY_1)exit(4);
            }else if(enter&&action>=0)exit(action);
            else if(k>=Keyboard.KEY_1&&k<=Keyboard.KEY_5&&allowed(k-Keyboard.KEY_1))action=k-Keyboard.KEY_1;
            return;
        }
        if(ask){
            if(enter||!ctrl&&!shift&&k==Keyboard.KEY_1)extract();
            else if(k==Keyboard.KEY_2)ask=false;
            return;
        }
        if(k<keys.length)keys[k]=true;
        if(k==Keyboard.KEY_HOME)overview();
        if(b.raid!=null&&railed()&&b.raid.total()>RaidUI.PER_PAGE){
            if(k==Keyboard.KEY_P&&raidPage>0)raidPage--;
            if(k==Keyboard.KEY_E&&(raidPage+1)*RaidUI.PER_PAGE<b.raid.total())raidPage++;
        }
        if(k==Keyboard.KEY_EQUALS||k==Keyboard.KEY_ADD)zoom(1.3f,600,(TOP+BOTTOM)*.5f);
        if(k==Keyboard.KEY_MINUS||k==Keyboard.KEY_SUBTRACT)zoom(1/1.3f,600,(TOP+BOTTOM)*.5f);
        if(k==Keyboard.KEY_I)changeRoofs();
        if(k==Keyboard.KEY_T){survey=!survey;return;}
        if(extracting()){
            if(k==Keyboard.KEY_SPACE)paused=!paused;
            if(k==Keyboard.KEY_F)fast=!fast;
            if(k==Keyboard.KEY_L)locateRear();
            return;
        }
        if(b.raid!=null&&b.started&&k==Keyboard.KEY_X){leave();return;}
        if(planning){if(!ctrl&&!shift)plan(k);}else key(k,ctrl);
    }
    @Override public void processInput(List<InputEventAPI> events){
        if(pos==null||done)return;
        float scale=pos.getWidth()/1200;
        for(InputEventAPI e:events){
            if(e.isConsumed())continue;
            if(e.isKeyboardEvent()){
                int k=e.getEventValue();
                if(k>=0&&k<keys.length&&e.isKeyUpEvent())keys[k]=false;
                if(e.isKeyDownEvent()&&!e.isRepeat()&&k>=0)press(k,e.isCtrlDown(),e.isShiftDown());
                if(!e.isModifierKey())e.consume();
                if(done)return;
                continue;
            }
            if(!e.isMouseEvent())continue;
            int ox=mx,oy=my;
            mx=(int)Math.floor((e.getX()-pos.getX())/scale);
            my=(int)Math.floor((pos.getY()+pos.getHeight()-e.getY())/scale);
            if(grab&&(mx!=ox||my!=oy)){glide=0;cx-=(mx-ox)/zoom;cy-=(my-oy)/zoom;camera();}
            if(e.isMouseMoveEvent()){if(mapDrag)panMap();continue;}
            if(e.isLMBUpEvent()&&support.aiming){
                support.release(this);e.consume();continue;
            }
            if(e.isMouseUpEvent()&&grab){grab=false;e.consume();continue;}
            if(e.isLMBUpEvent()&&(drag||mapDrag)){
                if(drag)select(e.isShiftDown(),e.isDoubleClick());
                drag=false;mapDrag=false;e.consume();continue;
            }
            if(!in(0,0,1200,720))continue;
            if(e.isMouseScrollEvent()){
                if(onMap()&&!ask&&b.state==RUNNING)zoom(e.getEventValue()>0?1.2f:1/1.2f,mx,my);
            }else if(e.isLMBDownEvent()||e.isRMBDownEvent())click(e.isRMBDownEvent(),e.isShiftDown(),e.isCtrlDown());
            else if(e.isMouseDownEvent()&&onMap()&&!ask&&b.state==RUNNING)grab=true;
            e.consume();
            if(done)return;
        }
    }
    boolean biggerPage(){return (summaryPage+1)*5<(b.raid==null?b.bases.size():b.raid.total());}
    static final float NOTCH=(float)Math.PI/8;
    /** One of sixteen baked headings, rotated by whatever remains. */
    static void turned(Canvas g,float x,float y,float r,float angle,int u,int v,int size,int tint){
        g.quad(x-r,y-r,2*r,2*r,angle-Math.round(angle/NOTCH)*NOTCH,u,v,size,size,tint);
    }
    /** Tank parts. 0 is the hull, 1 the turret. */
    static void armor(Canvas g,float x,float y,float r,float angle,int part,int team,int tint){
        int cell=(Math.round(angle/NOTCH)&15)+team*32+part*16;
        turned(g,x,y,r,angle,cell%8*256,10240+cell/8*256,256,tint);
    }
    /** Phase 0 stands. 1 to 8 are one run cycle. */
    static void trooper(Canvas g,float x,float y,float r,float angle,int type,int phase,int team,int tint){
        turned(g,x,y,r,angle,(team*16+(Math.round(angle/NOTCH)&15))*64,4096+(type*9+phase)*64,64,tint);
    }
    static void legs(Canvas g,float x,float y,float r,float angle,int type,int phase,int team,int tint){
        turned(g,x,y,r,angle,(Math.round(angle/NOTCH)&15)*128,(type==3?14336:16384)+(team*8+phase)*128,128,tint);
    }
    static void torso(Canvas g,float x,float y,float r,float angle,int type,int team,int tint){
        int dir=Math.round(angle/NOTCH)&15;
        turned(g,x,y,r,angle,dir%8*256,18432+((team*2+type-3)*2+dir/8)*256,256,tint);
    }
    /** Battle time in ticks including the part of the step on screen. It stands still in a tactical pause. */
    float now;
    /** Battle time for lamps and smoke stacks. These also run before the landing. */
    float air(){return now+theater.district.time*HZ;}
    static float mix(float from,float to,float t){return from+(to-from)*t;}
    static float swing(float from,float to,float t){return from+wrap(to-from)*t;}
    private float tipX,tipY;
    /** Muzzle position on screen relative to the unit, using the same camera tilt as the Blender bakes. */
    void muzzle(Unit u,float angle,float r,float kick){
        float ahead,side,lift=0,scale=r;
        if(u.type==2){ahead=5.55f;side=0;lift=.46f*.462f;scale=3.1f*r/9.2f;}
        else if(u.type<2){ahead=1.37f;side=.2f;}
        else{ahead=u.type==3?.84f:.97f;side=(u.rounds&1)==0?-.54f:.54f;lift=.08f;}
        float facing=Math.round(angle/NOTCH)*NOTCH,rest=angle-facing;
        float cos=(float)Math.cos(facing),sin=(float)Math.sin(facing);
        float dx=ahead*cos-side*sin,dy=(ahead*sin+side*cos)*.887f-lift;
        float c=(float)Math.cos(rest),s=(float)Math.sin(rest);
        tipX=scale*(dx*c-dy*s)-kick*(float)Math.cos(angle);
        tipY=scale*(dx*s+dy*c)-kick*(float)Math.sin(angle);
    }
    /** Ticks since the last shot. */
    float since(Unit u,float blend){return u.rounds==0?999:b.tick-u.fired+blend;}
    void unit(Canvas g,Unit u,float x,float y,float r,float blend){
        float z=zoom,angle=swing(u.pangle,u.angle,blend),hull=swing(u.phull,u.hull,blend);
        float ride=mix(u.pride,u.ride,blend),age=since(u,blend);
        // Snap back on the shot, then ease forward again.
        float kick=age>12?0:age<1.2f?age/1.2f:sq(1-(age-1.2f)/10.8f);
        float size=r*(u.type<2?1.61f:u.type==2?1.55f:1.28f);
        float shade=z>=18?1:0,ox=r*(u.type<2?.94f:.36f),oy=r*(u.type<2?1.18f:.48f);
        int phase=(int)((ride-Math.floor(ride))*8)&7;
        if(u.type<2){
            int row=u.pace>.7f?1+phase:0;
            kick*=r*.12f;x-=kick*(float)Math.cos(angle);y-=kick*(float)Math.sin(angle);
            // Short, diffuse contact shadow inside, so it stays close to the feet at walls.
            if(b.building(b.cell(u.x,u.y))!=null){ox=r*.24f;oy=r*.34f;}
            if(shade>0)trooper(g,x+ox,y+oy,size,angle,u.type,row,u.team,0x89030b16);
            trooper(g,x,y,size,angle,u.type,row,u.team,WHITE);
        }else if(u.type==2){
            // The chassis rocks against the shot. The barrel travels further.
            float cos=(float)Math.cos(angle),sin=(float)Math.sin(angle),rock=kick*r*.035f,back=kick*r*.13f;
            x-=rock*cos;y-=rock*sin;
            if(shade>0)armor(g,x+ox,y+oy,size,hull,0,u.team,0x89030b16);
            armor(g,x,y,size,hull,0,u.team,WHITE);
            armor(g,x-back*cos,y-back*sin,size*12.3f/9.2f,angle,1,u.team,WHITE);
        }else{
            // The body dips on every footfall and leans over the planted leg.
            float beat=ride*2*(float)Math.PI,dip=(float)Math.cos(2*beat)*r*.022f,lean=(float)Math.sin(beat)*r*.045f;
            float bx=x-lean*(float)Math.sin(hull)-kick*r*.06f*(float)Math.cos(angle);
            float by=y+lean*(float)Math.cos(hull)+dip-kick*r*.06f*(float)Math.sin(angle);
            if(shade>0){
                legs(g,x+ox,y+oy,size,hull,u.type,phase,u.team,0x89030b16);
                torso(g,bx+ox,by+oy,size,angle,u.type,u.team,0x89030b16);
            }
            legs(g,x,y,size,hull,u.type,phase,u.team,WHITE);
            torso(g,bx,by,size,angle,u.type,u.team,WHITE);
        }
    }
    void shot(Canvas g,Unit u,float x,float y,float r,float blend){
        float age=since(u,blend);
        if(age>12||u.arm.kind==Weapon.FLAME)return;
        float angle=swing(u.pangle,u.angle,blend);
        muzzle(u,angle,r,0);
        float fx=x+tipX,fy=y+tipY;
        if(u.type>=2&&(u.arm.kind==Weapon.BULLET||u.arm.kind==Weapon.SHELL)){
            float t=age/12;
            Theater.effect(g,1,fx+t*r*.45f,fy-t*r,r*(.4f+t),((int)((1-t)*195)<<24)|0xffe4c5);
        }
        float flash=1-age/(u.type<2?1.8f:3.2f);
        if(flash<=0)return;
        int c=glow(u.arm,u.team);
        Theater.effect(g,0,fx,fy,r*(u.arm.kind==Weapon.BEAM?1.1f:1.7f)*(.6f+.4f*flash),fade(c,flash*1.5f));
        if(u.arm.kind==Weapon.PULSE||u.arm.kind==Weapon.PLASMA)Theater.effect(g,0,fx,fy,r*.5f,fade(WHITE,flash*1.5f));
        else if(u.type>=2&&u.arm.kind!=Weapon.BEAM)Theater.effect(g,2,fx,fy,r*.55f,fade(WHITE,flash*2));
    }
    /** Guns burn yellow on both sides. Energy weapons show whose they are. */
    static int glow(Weapon w,int team){
        return switch(w.kind){
            case Weapon.PULSE -> team==0?0xff58c8ff:0xffff5a6e;
            case Weapon.PLASMA -> team==0?0xff4fe8d0:0xffd06bff;
            case Weapon.BEAM -> team==0?0xff6fd2ff:0xffff4a3a;
            case Weapon.FLAME -> 0xffff8a2a;
            default -> 0xffffd27c;
        };
    }
    /** Bullets, beams and flames, which have already hit. */
    void tracer(Canvas g,Weapon.Round r){
        float z=zoom,age=now-r.born+1,x=sx(r.x),y=sy(r.y),ex=sx(r.ex),ey=sy(r.ey);
        int life=r.w.kind==Weapon.FLAME?11:r.w.kind==Weapon.BEAM?r.w.gap+1:3;
        if(age<0||age>=life||!Scenery.visible((x+ex)/2,(y+ey)/2,8*z))return;
        int c=glow(r.w,r.team);
        float dx=ex-x,dy=ey-y;
        if(r.w.kind==Weapon.BULLET){
            float t=age/3,tail=Math.max(0,t-(r.type<2?.3f:.42f));
            float w=r.type<2?Math.max(1,.05f*z):r.w.id==8?Math.max(1,.06f*z):r.w.id==9?Math.max(1.4f,.09f*z):Math.max(1.8f,.13f*z);
            if(z>=16&&r.type>=2)g.line(x+dx*tail,y+dy*tail,x+dx*t,y+dy*t,w*2.6f,0x50ff9a3c);
            g.line(x+dx*tail,y+dy*tail,x+dx*t,y+dy*t,w,r.w.id==7?0xffffb860:0xffffe3a0);
            if(age>2&&z>=13)Theater.effect(g,2,ex,ey,z*(r.type<2?.22f:.45f),fade(WHITE,3-age));
        }else if(r.w.kind==Weapon.BEAM){
            float beat=.85f+.15f*(float)Math.sin(now*2.9f+r.x);
            g.line(x,y,ex,ey,Math.max(4,.42f*z)*beat,fade(c,.22f));
            g.line(x,y,ex,ey,Math.max(2.4f,.2f*z)*beat,fade(c,.7f));
            g.line(x,y,ex,ey,Math.max(1,.07f*z),WHITE);
            Theater.effect(g,0,x,y,.6f*z,fade(c,.8f));
            Theater.effect(g,0,ex,ey,1.3f*z*beat,fade(c,.9f));Theater.effect(g,2,ex,ey,.6f*z*beat,WHITE);
        }else{
            // A jet of fire that spreads, slows and turns to smoke.
            for(int i=0;i<3;i++){
                float t=Math.min(1,(age+i*.9f)/life),reach=1-(1-t)*(1-t),sway=(float)Math.sin(r.born*1.7f+i*2.1f)*t*.16f;
                float px=x+dx*reach-dy*sway,py=y+dy*reach+dx*sway-.3f*z*t*t,size=z*(.14f+.62f*t);
                if(t>.55f)Theater.effect(g,1,px,py,size*1.2f,fade(0x70403a36,(1-t)*2.2f));
                Theater.effect(g,0,px,py,size*1.25f,fade(t<.35f?0xffffe08a:t<.7f?0xffff8a26:0xffd8401a,(1-t)*1.6f));
            }
        }
    }
    /** Bolts, plasma, shells and missiles on their way. */
    void flight(Canvas g,Weapon.Round r,float blend){
        float z=zoom,t=Math.min(1,(r.eta-r.left+blend)/r.eta),x=sx(r.x),y=sy(r.y),ex=sx(r.ex),ey=sy(r.ey);
        float dx=ex-x,dy=ey-y,d=(float)Math.sqrt(dx*dx+dy*dy)+.01f,ux=dx/d,uy=dy/d;
        float px=x+dx*t,py=y+dy*t;
        if(!Scenery.visible(px,py,3*z))return;
        int c=glow(r.w,r.team);
        boolean big=r.type>=2;
        switch(r.w.kind){
            case Weapon.PULSE -> {
                float n=z*(big?.55f:.32f),w=Math.max(1.2f,z*(big?.15f:.075f));
                if(z>=13)Theater.effect(g,0,px,py,n*1.3f,fade(c,.55f));
                g.line(px-ux*n,py-uy*n,px+ux*n,py+uy*n,w*2,fade(c,.6f));
                g.line(px-ux*n*.8f,py-uy*n*.8f,px+ux*n*.8f,py+uy*n*.8f,w*.8f,0xffeefaff);
            }
            case Weapon.PLASMA -> {
                float n=Math.max(2,z*(big?.5f:.28f))*(.92f+.08f*(float)Math.sin(now*3+r.lean*40));
                for(int i=3;i>0;i--)Theater.effect(g,0,px-ux*n*i*.75f,py-uy*n*i*.75f,n*(1.7f-i*.3f),fade(c,.5f-i*.1f));
                Theater.effect(g,0,px,py,n*2.1f,c);Theater.effect(g,0,px,py,n*1.1f,WHITE);Theater.effect(g,0,px,py,n*.8f,WHITE);
            }
            case Weapon.SHELL -> {
                float n=.75f*z;
                if(z>=13)for(int i=1;i<5;i++){
                    float q=Math.max(0,t-i*.07f);
                    Theater.effect(g,1,x+dx*q,y+dy*q,z*(.14f+.06f*i),fade(0x90e2d6c4,1-i*.2f));
                }
                g.line(px-ux*n,py-uy*n,px,py,Math.max(2.4f,.2f*z),0x90ff9b40);
                g.line(px-ux*n*.5f,py-uy*n*.5f,px,py,Math.max(1.4f,.1f*z),0xfffff0c8);
            }
            default -> {
                // Missiles swing out to one side and come in along a curve.
                float bow=r.lean*d*1.5f;
                int puffs=z>=11?Math.min(14,Math.round(d/z*1.4f)):0;
                for(int i=puffs;i>0;i--){
                    float q=t-i*.55f*z/d;
                    if(q<=0)continue;
                    float side=bow*q*(1-q)*2,sx=x+dx*q-uy*side,sy=y+dy*q+ux*side;
                    Theater.effect(g,1,sx,sy-z*.02f*i,z*(.3f+.04f*i),fade(0xffe8e4de,1.2f-i/(puffs+1f)));
                }
                float side=bow*t*(1-t)*2,slope=bow*(1-2*t)*2/d,n=z*(big?.26f:.18f);
                float vx=ux-uy*slope,vy=uy+ux*slope,len=(float)Math.sqrt(vx*vx+vy*vy);vx/=len;vy/=len;
                px+=-uy*side;py+=ux*side;
                Theater.effect(g,0,px-vx*n,py-vy*n,Math.max(2,z*.36f),0xffffb347);
                g.line(px-vx*n,py-vy*n,px+vx*n,py+vy*n,Math.max(1.6f,.11f*z),0xffe9e6de);
                g.line(px+vx*n*.4f,py+vy*n*.4f,px+vx*n,py+vy*n,Math.max(1.6f,.11f*z),r.team==0?0xff39c3c0:0xffe0533c);
            }
        }
    }
    void paint(Canvas g){
        boolean modal=ask||b.state!=RUNNING;
        g.hot=0;g.hx=modal?-9999:mx;g.hy=modal?-9999:my;
        g.fill(0,0,1200,720,INK);
        float z=zoom;
        // Units and effects are drawn between simulation steps. A pause holds the frame in place.
        float blend=Math.min(1,elapsed*HZ);
        now=Math.max(0,b.tick-1+blend);
        roofs();
        theater.ground(g,this);
        if(survey&&b.state==RUNNING)TerrainView.draw(g,this);
        Overlay.plan(g,this,false);
        for(int i=0;i<b.bases.size();i++){
            Base base=b.bases.get(i);float x=sx(base.x),y=sy(base.y),w=base.w*z,h=base.h*z;
            int c=Overlay.color(base);
            if(x+w<0||x-w>1200||y+h<TOP||y-h>BOTTOM)continue;
            int kind=Theater.kind(base,i);
            if(base.hp>0){
                boolean roof=hidden(b.slot(base.x,base.y));
                if(kind==1&&roof){
                    float angle=base.flash==0?0:(float)Math.atan2(base.y-base.ty,base.x-base.tx);
                    float radius=Math.min(w,h);
                    g.quad(x-radius,y-radius,radius*2,radius*2,angle,1408,160,128,128,WHITE);
                }
                Theater.effect(g,0,x+w*.76f,y-h*.65f,z*(1.1f+.45f*(float)Math.sin(air()*.12f+i)),c);
                if(roof&&kind==4&&base.hp*2>=base.max){
                    for(int j=0;j<4;j++){
                        float t=((air()+j*21+i*17)%84)/84f;
                        Theater.effect(g,1,x-w*.57f+t*3*z,y-h*.7f-t*5*z,(1+1.8f*t)*z,((int)(133*(1-t))<<24)|0xdad7d3);
                    }
                }
                if(roof&&base.hp*2<base.max)Theater.smoke(g,x,y,1.7f*z,air());
                if(base.flash>b.tick)g.line(x,y,sx(base.tx),sy(base.ty),2,GOLD);
            }
            else Theater.effect(g,4,x,y,Math.max(w,h)*1.6f,WHITE);
            Theater.corners(g,x-w,y-h,2*w,2*h,c);
            if(Theater.contested(base))Overlay.flag(g,base,x-w,y+h+2,2*w,3);
            if(base.hp<base.max)g.bar(x-w,y+h+7,2*w,base.hp/(float)base.max,GOLD);
            String label=z<7&&!in((int)(x-w),(int)(y-h),(int)(w*2),(int)(h*2))?
                (i==0?"HQ":""+(i+1)):(i+1)+" "+cut(base.site.name(),19);
            if(b.raid!=null&&b.raid.target(i)){
                boolean secured=b.raid.secured(i);
                c=secured?CYAN:GOLD;
                Theater.corners(g,x-w-3,y-h-3,2*w+6,2*h+6,c);
                label=(secured?"Secured ":"Raid ")+(i+1);
            }
            float lw=g.width(label,READOUT)+8;
            g.fill(x-lw/2,y-h-18,lw,18,INK);g.text(label,x-lw/2+3,y-h-18,READOUT,c);
        }
        support.smoke(g,this);
        // Group all unit draws. Even a thousand infantry share one texture bind.
        for(int pass=z<13?1:0;pass<4;pass++)
        for(Unit u:b.units){
            if(u==null||u.hp<=0||pass==1&&u.type==2||pass==2&&u.type!=2)continue;
            float x=sx(mix(u.px,u.x,blend)),y=sy(mix(u.py,u.y,blend));
            if(x<-120||x>1320||y<TOP-120||y>BOTTOM+120)continue;
            if(u.type<2&&hidden(b.cell(u.x,u.y)))continue;
            float r=Math.max(u.type<2?.9f:3.2f,z*RADIUS[u.type]);
            int color=u.team==0?CYAN:RED;
            if(pass==0){
                if(u.selected&&z>=13)Theater.effect(g,3,x,y,r*1.27f,CYAN);
                if(z>=17&&u.type>=2&&u.pace>.4f){
                    // Two puffs trade places behind the unit, thicker with speed.
                    float hull=swing(u.phull,u.hull,blend),strength=Math.min(1,u.pace/SPEED[u.type]);
                    for(int i=0;i<2;i++){
                        float t=((now+u.id*7)/17+i*.5f)%1;
                        float back=r*(.9f+t*.9f);
                        Theater.effect(g,1,x-(float)Math.cos(hull)*back,y-(float)Math.sin(hull)*back,
                            r*(.7f+t*.8f),fade(0x90fff1ca,strength*(1-t)*Math.min(1,t*6)));
                    }
                }
                continue;
            }
            if(pass==1||pass==2){unit(g,u,x,y,r,blend);continue;}
            if(z<16&&u.type<2)g.fill(x-.8f,y-.8f,1.6f,1.6f,u.selected?WHITE:color);
            if(u.hp<HP[u.type]&&z>=14){
                g.fill(x-r,y-r-3,2*r,2,INK);
                g.fill(x-r,y-r-3,2*r*u.hp/HP[u.type],2,color);
            }
            shot(g,u,x,y,r,blend);
        }
        for(Weapon.Round r:b.tracers)if(r!=null)tracer(g,r);
        for(Weapon.Round r:b.flying)flight(g,r,blend);
        b.scenery.fire(g,this);
        Overlay.orders(g,this);
        Overlay.leaders(g,this);
        Theater.atmosphere(g,this);
        Theater.flight(g,this);
        Theater.parked(g,this);
        support.paint(g,this);
        Overlay.occupants(g,this);
        Theater.margins(g,this);
        Overlay.map(g,this);
        if(drag){g.fill(Math.min(ax,mx),Math.min(ay,my),Math.abs(mx-ax),Math.abs(my-ay),0x234be3d2);
            g.edge(Math.min(ax,mx),Math.min(ay,my),Math.abs(mx-ax),Math.abs(my-ay),CYAN);}
        Overlay.hud(g,this);
        g.hx=mx;g.hy=my;
        if(ask)Overlay.ask(g,this);
        if(b.state!=RUNNING)Overlay.report(g,this);
        if(g.hot!=lastHot){
            lastHot=g.hot;
            if(lastHot!=0)sound("ui_button_mouseover");
        }
    }
    boolean canGive(){return session!=null&&!session.recipients.isEmpty();}
}
