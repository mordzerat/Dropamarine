package dropamarine;

import static dropamarine.InterfaceFont.Style.*;

import static dropamarine.Battle.*;
import static dropamarine.Canvas.*;

/** Everything drawn above the battlefield. Hit areas live in TacticalPanel.click and must match. */
final class Overlay {
    static final int TOP=TacticalPanel.TOP,BOTTOM=TacticalPanel.BOTTOM,TABS=TacticalPanel.TABS;
    static final String[] ROLE={
        "Uses cover. One marine in five carries two anti-armor rockets alongside a machine gun.",
        "Escorts within 3 cells of a tank or mech can divert a drone pulse every 12s.",
        "Long range, thick hull. Demolishes buildings, flattens fences, cars and sandbags.",
        "Rapid fire against infantry. Four single-shot missiles for armored targets.",
        "Laser or plasma, with two anti-armor missiles. Slow and heavily protected."};

    // Battlefield
    static int color(Base site){return site.owner<0?MUTED:site.owner==0?CYAN:RED;}
    static void flag(Canvas g,Base site,float x,float y,float width,float height){
        float mid=x+width*.5f,span=width*.5f*site.capture;
        g.fill(x,y,width,height,EDGE);
        g.fill(mid+Math.min(0,span),y,Math.abs(span),height,span<0?CYAN:RED);
        g.fill(mid-1,y-1,2,height+2,site.contested?GOLD:WHITE);
    }
    static String control(Base site){
        int percent=Math.round(100*Math.abs(site.capture));
        return (site.contested?"Contested   ":site.owner<0?"Neutral   ":"")
            +(site.capture==0?"Flag down":(site.capture<0?"Force ":"Garrison ")+percent+"%");
    }

    static void leaders(Canvas g,TacticalPanel p){
        if(p.zoom<14)return;
        for(Command.Squad squad:p.b.command.squads){
            Unit u=squad.leader();
            if(u.team!=0||!u.selected||u.hp<=0||p.hidden(p.b.cell(u.x,u.y)))continue;
            float x=p.sx(u.x),y=p.sy(u.y)-p.zoom*RADIUS[u.type]-9;
            if(x<0||x>1200||y<TOP||y>BOTTOM)continue;
            int c=squad.phase==Command.Phase.FALL_BACK?RED:GOLD;
            g.line(x-5,y+3,x,y,2,c);g.line(x,y,x+5,y+3,2,c);
            if(squad.suppression>.05f){
                g.fill(x-8,y-5,16,2,INK);
                g.fill(x-8,y-5,16*Math.min(1,squad.suppression),2,RED);
            }
        }
    }

    static void occupants(Canvas g,TacticalPanel p){
        for(FloorPlan plan:p.b.plans){
            int a=plan.occupants[0],b=plan.occupants[1];
            if(plan.open||a+b==0)continue;
            float x=p.sx(plan.x+plan.w*.5f),y=p.sy(plan.y+plan.h*.5f);
            if(x<0||x>1200||y<TOP||y>BOTTOM)continue;
            String ours=""+a,theirs=""+b;
            float left=a==0?0:g.width(ours,READOUT)+9,right=b==0?0:g.width(theirs,READOUT)+9;
            x-=(left+right)/2;
            g.fill(x,y-10,left+right,19,INK);
            if(a>0){g.fill(x,y+7,left,2,CYAN);g.text(ours,x+3,y-10,READOUT,CYAN);}
            if(b>0){g.fill(x+left,y+7,right,2,RED);g.text(theirs,x+left+3,y-10,READOUT,RED);}
        }
    }
    /** Keep room-scale fighting clear. At close zoom the plan remains on the minimap. */
    static void plan(Canvas g,TacticalPanel p,boolean mini){
        if(!mini&&p.zoom>=20)return;
        for(Command.Arrow a:p.b.command.arrows){
            float x=mini?12+a.x()*200/p.b.w:p.sx(a.x()),y=mini?582+a.y()*124/p.b.h:p.sy(a.y());
            float u=mini?12+a.tx()*200/p.b.w:p.sx(a.tx()),v=mini?582+a.ty()*124/p.b.h:p.sy(a.ty());
            int color=a.team()==0?CYAN:RED;
            if(a.via()>=0){
                float vx=a.via()%p.b.w+.5f,vy=a.via()/p.b.w+.5f;
                float ox=mini?12+vx*200/p.b.w:p.sx(vx),oy=mini?582+vy*124/p.b.h:p.sy(vy);
                if(mini)g.line(x,y,ox,oy,1.5f,fade(color,.85f));
                else{
                    g.line(x,y,ox,oy,6,fade(INK,.55f));
                    dashes(g,x,y,ox,oy,p.now%22,color);
                    g.edge(ox-4,oy-4,8,8,color);
                }
                x=ox;y=oy;
            }
            float dx=u-x,dy=v-y,d=(float)Math.sqrt(dx*dx+dy*dy);
            if(d<(mini?8:22))continue;
            dx/=d;dy/=d;
            float head=mini?4:10,stroke=mini?1.5f:3;
            u-=dx*head;v-=dy*head;
            if(mini)g.line(x,y,u,v,stroke,fade(color,.85f));
            else{
                g.line(x,y,u,v,6,fade(INK,.55f));
                dashes(g,x,y,u,v,p.now%22,color);
            }
            for(int sign=-1;sign<=1;sign+=2)
                g.line(u,v,u-head*(dx+sign*.65f*dy),v-head*(dy-sign*.65f*dx),stroke,color);
        }
    }
    static void dashes(Canvas g,float x,float y,float ex,float ey,float phase,int color){
        float dx=ex-x,dy=ey-y,d=(float)Math.sqrt(dx*dx+dy*dy);
        for(float s=phase;s<d;s+=22){
            float e=Math.min(d,s+11);
            g.line(x+dx*s/d,y+dy*s/d,x+dx*e/d,y+dy*e/d,2,color);
        }
    }
    static void orders(Canvas g,TacticalPanel p){
        Battle b=p.b;
        // Destinations of the current selection. Large groups share a handful of lanes.
        int[] goals=new int[16];int n=0;
        for(Unit u:b.units){
            if(n==goals.length)break;
            if(u==null||!u.selected||u.hp<=0||u.order==HOLD||u.manual>=0||b.command.advancing(u)||b.building(u.goal)!=null)continue;
            boolean seen=false;
            for(int i=0;i<n&&!seen;i++)seen=goals[i]==u.goal;
            if(!seen)goals[n++]=u.goal;
        }
        float beat=.5f+.5f*(float)Math.sin(p.clock*4);
        for(int i=0;i<n;i++)
            Theater.effect(g,3,p.sx(goals[i]%b.w+.5f),p.sy(goals[i]/b.w+.5f),5+2*beat,fade(CYAN,.65f));
        if(p.markerTime>0){
            float t=p.markerTime/TacticalPanel.MARK,x=p.sx(p.markerX),y=p.sy(p.markerY);
            float fx=p.sx(p.fromX),fy=p.sy(p.fromY);
            int color=fade(p.markerColor,t*.8f);
            dashes(g,fx,fy,x,y,(1-t)*22,color);
            // The wings of a large force swing out before they close on the target.
            for(int via:p.flanks)if(via>=0){
                float u=p.sx(via%b.w+.5f),v=p.sy(via/b.w+.5f);
                dashes(g,fx,fy,u,v,(1-t)*22,color);dashes(g,u,v,x,y,(1-t)*22,color);
            }
            Theater.effect(g,3,x,y,10+t*29,p.markerColor);
        }
        for(TacticalPanel.Ping a:p.pings){
            float age=p.clock-a.born();
            if(age>2.4f)continue;
            for(int i=0;i<2;i++){
                float t=(age*.9f+i*.5f)%1;
                Theater.effect(g,3,p.sx(a.x()),p.sy(a.y()),18+t*70,fade(a.color(),(1-t)*(1-age/2.4f)));
            }
        }
    }
    static void map(Canvas g,TacticalPanel p){
        Battle b=p.b;
        boolean live=b.state==RUNNING&&!p.ask;
        if(!p.railed())tabs(g,p);
        float left=p.railed()?p.sx(0)+8:14;
        int i=0;
        for(TacticalPanel.Line a:p.feed){
            float age=p.clock-a.born(),alpha=Math.min(1,(7-age)*1.5f);
            if(age>=7)continue;
            float slide=14*Math.max(0,1-age*5),w=g.width(a.text(),BODY)+16;
            g.fill(left-slide,TOP+10+i*21,w,19,fade(0xd909131d,alpha));
            g.fill(left-slide,TOP+10+i*21,3,19,fade(a.color(),alpha));
            g.text(a.text(),left+9-slide,TOP+11+i*21,BODY,fade(a.color(),alpha));
            i++;
        }
        if(live&&p.paused&&!p.planning){
            float beat=.82f+.18f*(float)Math.sin(p.clock*3);
            g.edge(1,TOP+1,1198,BOTTOM-TOP-2,fade(GOLD,.5f));
            pill(g,"Paused     Resume [Space]",TOP+9,fade(TEXT,beat));
        }
        if(live&&p.planning&&p.cost(MEN)==0)
            pill(g,b.started?"Select reinforcements below":"Select a landing force below",TOP+9,TEXT);
        banner(g,p);
        if(p.support.open)return;
        if(live&&p.survey)TerrainView.legend(g,p);
        else if(live&&!p.drag&&!p.extracting())pointer(g,p);
    }
    static void pill(Canvas g,String s,float y,int color){
        float w=g.width(s,CONTROL)+28;
        g.panel(600-w/2,y,w,24);
        g.shortcut(s,600,y+3,color);
    }
    static void tabs(Canvas g,TacticalPanel p){
        Battle b=p.b;
        int h=p.tab(),n=b.bases.size();
        for(int i=-1;i<n;i++){
            int y=TOP+8+(i+1)*h;
            Base base=i<0?null:b.bases.get(i);
            int c=base==null?TEXT:Overlay.color(base);
            if(base!=null&&b.raid!=null&&b.raid.target(i))c=b.raid.secured(i)?CYAN:GOLD;
            boolean hover=g.over(TABS,y,40,h);
            g.fill(TABS,y,40,h-2,hover?STRIP:0xee01070c);g.edge(TABS,y,40,h-2,hover?CYAN:EDGE);
            g.center(base==null?"Map":i==0?"HQ":""+(i+1),TABS+20,y+(h-17)/2f,READOUT,c);
            if(base!=null&&Theater.contested(base)){
                flag(g,base,TABS+3,y+h-5,37,3);
            }
            if(hover){
                g.hot=3000000+i;
                String s=base==null?"Overview [Home]":cut(base.site.name(),24);
                float w=g.width(s,BODY)+16;
                g.fill(TABS-w-4,y,w,h-2,INK);g.keys(s,TABS-w+4,y+(h-21)/2f,BODY,c);
            }
        }
    }
    static void banner(Canvas g,TacticalPanel p){
        float age=p.clock-p.bannerTime,life=3.4f;
        if(age>=life||p.b.state!=RUNNING||p.ask)return;
        float alpha=Math.min(1,(life-age)*2);
        float w=Math.max(136,g.width(p.bannerNote,BODY)*.5f+14);
        g.fill(600-w,107,2*w,44,fade(0xec01070c,alpha));
        g.edge(600-w,107,2*w,44,fade(EDGE,alpha));
        g.fill(600-w,107,2*w,19,fade(STRIP,alpha));
        g.center(p.bannerTitle,600,108,CONTROL,fade(p.bannerColor,alpha));
        g.keys(p.bannerNote,600-g.width(p.bannerNote,BODY)*.5f,129,BODY,fade(TEXT,alpha));
    }
    /** Attack reticle and a card for whatever is under the pointer. */
    static void pointer(Canvas g,TacticalPanel p){
        Battle b=p.b;
        if(!p.onMap()||p.railed()&&(p.mx<194||p.mx>=1006)||!p.railed()&&p.mx>=TABS)return;
        int x=p.mx,y=p.my;
        if(p.attack||p.breaching){
            Theater.effect(g,3,x,y,17,RED);
            for(int i=-1;i<=1;i+=2){g.fill(x+(i<0?-20:9),y-1,11,2,RED);g.fill(x-1,y+(i<0?-20:9),2,11,RED);}
        }
        int cell=b.cell(p.wx(x),p.wy(y)),i=p.site(),enemy=p.zoom>=13?p.pick(1):-1;
        int friendly=enemy<0&&p.zoom>=22&&!p.attack&&!p.breaching&&!p.planning?p.pick(0):-1;
        FloorPlan plan=b.building(cell);
        if(plan!=null){
            Base a=b.blocks[cell]>0?b.bases.get(b.blocks[cell]-1):null;
            int color=a==null?GOLD:Overlay.color(a);
            Theater.corners(g,p.sx(plan.x),p.sy(plan.y),plan.w*p.zoom,plan.h*p.zoom,color);
            String status=plan.occupants[0]+" friendly / "+plan.occupants[1]+" enemy inside";
            if(a!=null)status+="   Integrity "+Math.round(100f*a.hp/a.max)+"%";
            if(a!=null&&Theater.contested(a))status+="   "+control(a);
            else if(a!=null&&a.site.defense()>0&&!a.site.damaged())status+="   Turrets "+a.site.defense();
            String hint=p.planning?"Infantry enter through doors. Armor stays outside."
                :p.breaching?a!=null&&a.owner!=0?"Demolish and occupy. Troops inside risk injury.":"Target an enemy facility."
                :p.selected()==0?plan.occupants[0]>0&&!plan.open?"Click to select the garrison":"Select infantry to enter"
                :p.attack&& (a==null||a.owner!=0)?"Click to demolish. Troops inside risk injury."
                :p.armorSelected()?plan.occupants[1]>0&&a!=null&&a.owner!=0?
                    "Garrison blocks capture. Send infantry or [A] + click to demolish.":"Right-click to hold the perimeter"
                :a!=null&&a.owner==0?"Right-click to clear and hold":"Right-click to enter   [A] + click to demolish";
            card(g,x,y,color,a==null?"Civilian building":a.site.name(),status,hint);
        }else if(enemy>=0||friendly>=0&&(p.paused||b.units[friendly].selected)){
            Unit u=b.units[enemy>=0?enemy:friendly];
            int tint=u.team==0?CYAN:RED;
            float r=Math.max(7,p.zoom*RADIUS[u.type]*1.2f);
            Theater.corners(g,p.sx(u.x)-r,p.sy(u.y)-r,2*r,2*r,tint);
            String status="Armor "+ARM[u.type]+"    "+loadout(u);
            if(u.drone!=null&&u.drone.jammedUntil>b.tick)
                status+="  (jammed "+FleetSupport.seconds(u.drone.jammedUntil-b.tick)+"s)";
            String hint=enemy>=0&&p.selected()>0?"Right-click to focus fire":null;
            if(u.team==0&&u.type>=1&&!b.withdrawal.active)hint=decoyHint(b,u);
            card(g,x,y,tint,(u.militia?"Militia":NAME[u.type])+"   "+u.hp+" / "+HP[u.type]+" HP",status,hint);
        }else if(i>=0){
            Base a=b.bases.get(i);
            boolean ours=a.owner==0;
            String status=a.hp<=0?"Destroyed":"Integrity "+Math.round(100f*a.hp/a.max)+"%"+(a.site.defense()>0&&!a.site.damaged()?"   Turrets "+a.site.defense():"");
            String hint=!b.started?ours?null:"Hold more troops nearby to take it"
                :Theater.contested(a)?control(a)
                :ours?"Secured":p.selected()==0?"Garrison control":p.attack?"Click to demolish":"Right-click to capture, [A] + click to demolish";
            card(g,x,y,Overlay.color(a),a.site.name(),status,hint);
        }
    }
    static String decoyHint(Battle b,Unit u){
        if(u.decoyReady>b.tick)return "Drone decoy recharging   "+FleetSupport.seconds(u.decoyReady-b.tick)+"s";
        if(u.type==1)return "Keep within 3 cells of armor to divert drone fire";
        return ArmorDrone.escort(b,u)!=null?"Drone decoy ready   /   Heavy infantry nearby":
            "For drone protection, station heavy infantry within 3 cells";
    }
    static String loadout(Unit u){
        String guns=u.arm.name;
        if(u.extra!=null){
            guns+="  /  "+u.extra.name;
            if(u.extra.capacity>0)guns+="  "+u.ordnance+" / "+u.extra.capacity;
        }
        if(u.drone!=null)guns+="  /  AT drone  "+u.drone.charges+" / "+ArmorDrone.CHARGES;
        return guns;
    }
    static String unitHint(Battle b,int type,int chosen,int alive){
        if(alive==0)return "None on the ground";
        int left=0,capacity=0,drones=0,charges=0;
        for(Unit u:b.units)if(u!=null&&u.hp>0&&u.team==0&&u.type==type){
            if(u.extra!=null){left+=u.ordnance;capacity+=u.extra.capacity;}
            if(u.drone!=null){drones++;charges+=u.drone.charges;}
        }
        String ammo=capacity==0?"":(type==0?"Rockets":"Missiles")+" left  "+left+" / "+capacity+".  ";
        if(drones>0)ammo+="Drone charges  "+charges+" / "+(drones*ArmorDrone.CHARGES)+".  ";
        return ammo+chosen+" of "+alive+" selected. Click to select all units of this type.";
    }
    static void card(Canvas g,int x,int y,int color,String title,String line,String hint){
        float w=Math.max(g.width(title,CONTROL),Math.max(g.width(line,BODY),hint==null?0:g.width(hint,BODY)))+20;
        int h=hint==null?46:64;
        float u=x+22+w>1150?x-w-18:x+22,v=Math.min(y+14,BOTTOM-h-6);
        u=Math.max(3,Math.min(1197-w,u));
        g.panel(u,v,w,h);g.fill(u+1,v+1,w-2,19,STRIP);
        g.text(title,u+11,v+3,CONTROL,color);g.text(line,u+11,v+24,BODY,TEXT);
        if(hint!=null)g.keys(hint,u+11,v+42,BODY,TEXT);
    }

    // Command bars

    static void morale(Canvas g,TacticalPanel p,int team,String label,int x,int color){
        float value=Math.max(0,p.b.morale[team]);
        int c=value<=25&&p.b.started?RED:color;
        g.text(label,x,5,CONTROL,TEXT);
        g.right((p.b.bleeding==team&&value>0?"- ":"")+(int)Math.ceil(value)+"%",x+198,5,CONTROL,p.b.bleeding==team?RED:GOLD);
        g.edge(x,24,198,10,EDGE);
        g.fill(x+2,26,value*1.94f,6,c);
        g.fill(x+2,26,value*1.94f,2,fade(WHITE,.5f));
        float lost=(p.shown[team]-value)*1.94f;
        if(lost>.5f)g.fill(x+2+value*1.94f,26,lost,6,WHITE);
        for(int i=1;i<20;i++)g.fill(x+2+i*9.7f,26,1,6,0x9a000408);
    }
    static String time(int tick){
        int s=tick/HZ;
        return s/60+":"+(s%60<10?"0":"")+s%60;
    }
    static void location(Canvas g,String name,int size){
        g.text(g.fit(name,177,TITLE),12,7,TITLE,TEXT);
        g.text("Size "+size,12,36,BODY,MUTED);
    }
    static void hud(Canvas g,TacticalPanel p){
        Battle b=p.b;
        g.panel(0,0,1200,TOP);g.panel(0,BOTTOM,1200,720-BOTTOM);
        g.fill(194,6,1,53,EDGE);g.fill(422,6,1,53,EDGE);g.fill(650,6,1,53,EDGE);
        location(g,p.session==null?b.world.name():p.session.planetName,b.world.size());
        g.right(b.raid==null?"Invasion":b.world.station()?"Station raid":"Raid",183,36,BODY,TEXT);
        morale(g,p,0,"Force morale",209,CYAN);morale(g,p,1,"Garrison morale",437,RED);
        g.text((p.extracting()?b.withdrawal.left(b):b.landed-personnel(b.loss[0]))+" active",209,39,BODY,TEXT);
        g.right(p.extracting()?b.withdrawal.recovered+" aboard":b.used[0]+" / "+b.share+" DP",407,39,BODY,TEXT);
        int reserve=personnel(b.reserve[1]),active=b.defenders-personnel(b.loss[1])-reserve;
        g.text(active+" active",437,39,BODY,TEXT);
        g.right(reserve+" reserve",635,39,BODY,TEXT);
        int held=0;for(Base base:b.bases)if(base.owner==0)held++;
        g.text(b.raid==null?held+" / "+b.bases.size()+" objectives":b.raid.done()+" / "+b.raid.total()+" targets",665,7,BODY,TEXT);
        String status=p.ask?"Paused":p.planning?b.started?"Reinforcing":"Deployment":p.paused?"Paused":
            p.extracting()?b.raid==null?"Withdrawing":"Extracting":b.raid!=null?b.raid.done()==b.raid.total()?"Return to ships":"Raid in progress":
            b.bleeding==0?"Losing ground":b.bleeding==1?"Holding majority":"In combat";
        g.text(g.fit(status,149,HEADING),665,32,HEADING,GOLD);
        g.fill(820,6,1,53,EDGE);g.fill(936,6,1,53,EDGE);g.fill(1066,6,1,53,EDGE);
        g.center("Elapsed",878,7,BODY,TEXT);
        g.center(time(b.tick),878,32,HEADING,TEXT);
        g.center("Friendly losses",1001,7,BODY,TEXT);
        g.center(""+personnel(b.loss[0]),1001,32,HEADING,CYAN);
        g.center("Enemy losses",1133,7,BODY,TEXT);
        g.center(""+personnel(b.loss[1]),1133,32,HEADING,RED);
        minimap(g,p);
        if(p.extracting())RaidUI.evacuation(g,p);
        else if(p.planning)planning(g,p);
        else if(p.support.open)p.support.menu(g,p);
        else command(g,p);
        if(!p.ask&&(g.over(425,6,222,53)||p.railed()&&g.over(8,174,178,20))){
            String text=b.command.commander.description;
            if(b.history.active())text+="  "+g.fit(b.history.warning(),260,BODY)+".";
            hint(g,text);
        }
        if(!p.ask&&p.noticeTime>0){
            // Leave four pixels between the notice and the card or command hint.
            float bottom=530;
            if(p.planning&&(g.over(224,595,755,91)||g.over(785,569,403,24)))bottom=506-28-4;
            else if(g.hy>=BOTTOM)bottom=539-28-4;
            float alpha=Math.min(1,p.noticeTime*3),w=g.width(p.notice,BODY)+32;
            g.fill(600-w/2,bottom,w,28,fade(0xf009131d,alpha));g.fill(600-w/2,bottom,3,28,fade(GOLD,alpha));
            g.keys(p.notice,616-w/2,bottom+4,BODY,fade(TEXT,alpha));
        }
    }
    static void minimap(Canvas g,TacticalPanel p){
        Battle b=p.b;
        p.theater.mini(g,b);
        plan(g,p,true);
        int site=0;
        for(Base base:b.bases){
            boolean blink=Theater.contested(base)&&p.clock%.8f<.4f;
            g.fill(9+base.x*200f/b.w,579+base.y*124f/b.h,7,7,blink?GOLD:Overlay.color(base));
            if(b.raid!=null&&b.raid.target(site))
                g.edge(6+base.x*200f/b.w,576+base.y*124f/b.h,13,13,b.raid.secured(site)?CYAN:GOLD);
            site++;
        }
        if(p.extracting()||p.ask)RaidUI.pickupMap(g,p);
        for(Unit u:b.units)if(u!=null&&u.hp>0){
            float d=u.type<2?1.6f:u.type+1;
            g.fill(12+u.x*200/b.w-d*.5f,582+u.y*124/b.h-d*.5f,d,d,u.team==0?u.selected?WHITE:CYAN:RED);
        }
        for(TacticalPanel.Ping a:p.pings){
            float age=p.clock-a.born();
            if(age<2.4f)Theater.effect(g,3,12+a.x()*200/b.w,582+a.y()*124/b.h,5+(age*1.5f%1)*12,fade(a.color(),1-age/2.4f));
        }
        g.edge(12,582,200,124,EDGE);
        float l=Math.max(0,p.wx(0)),t=Math.max(0,p.wy(TOP));
        g.edge(12+l*200/b.w,582+t*124/b.h,(Math.min(b.w,p.wx(1200))-l)*200/b.w,(Math.min(b.h,p.wy(BOTTOM))-t)*124/b.h,TEXT);
    }
    /** The same manifest columns are used before and after a landing. */
    static void stores(Canvas g,int x,int y,int w,int men,int guns,int food){
        int marines=w*38/100,arms=w*36/100;
        g.panel(x,y,w,22);
        stock(g,x,y,marines,SQUAD,"Marines",men);
        stock(g,x+marines,y,arms,ARMS,w>400?"Armaments":"Arms",guns);
        stock(g,x+marines+arms,y,w-marines-arms,FOOD,"Food",food);
        g.fill(x+marines,y,1,22,EDGE);
        g.fill(x+marines+arms,y,1,22,EDGE);
    }
    static void stock(Canvas g,int x,int y,int w,int icon,String label,int n){
        String count=String.valueOf(n);
        float space=w-12-g.width(count,BODY);
        if(space>=g.width(label,BODY)+22){
            g.core(icon,x+12,y+11,20,20,0,WHITE);
            x+=20;w-=20;space-=20;
        }
        g.text(g.fit(label,space,BODY),x+5,y+2,BODY,MUTED);
        g.right(count,x+w-5,y+2,BODY,n<=0?GOLD:TEXT);
    }
    /** The entire inventory cell is clickable, including the title strip. */
    static void unitCell(Canvas g,int k,int x,int y,int w,int h,boolean plan,boolean on,boolean off){
        boolean hover=g.over(x,y,w,h);
        if(hover&&!off)g.hot=x*1000+y+1;
        g.panel(x,y,w,h);
        if(on||hover)g.fill(x+1,y+18,w-2,h-19,fade(CYAN,hover?.21f:.09f));
        g.header(x,y,w,NAME[k]);
        if(hover||on)g.edge(x,y,w,h,hover?CYAN:EDGE);
        int size=plan?66:30,tint=off?0x66ffffff:WHITE;
        float cx=x+size*.5f+3,cy=y+9+h*.5f;
        if(k==0)g.core(MARINE,cx,cy,size*.92f,size*.92f,0,tint);
        else g.quad(cx-size*.5f,cy-size*.5f,size,size,0,k*128,4096+1280,128,128,tint);
    }
    static void planning(Canvas g,TacticalPanel p){
        Battle b=p.b;
        int crew=p.cost(MEN),wave=p.cost(DP),load=wave+b.used[0],free=Math.max(0,b.share-load);
        g.header(224,574,92,"In orbit");
        stores(g,316,572,458,b.men-b.landed-crew,b.guns-b.committed-p.cost(GUNS),b.food-b.eaten-b.foodFor(crew));
        g.panel(785,572,189,22);
        g.text("DP used",792,574,BODY,MUTED);
        g.right(load+" / "+b.share,967,574,BODY,free==0?GOLD:TEXT);
        // The dark segment is already on the ground. The brighter one is the pending wave.
        g.panel(982,572,205,22);
        float unit=203f/b.share,active=Math.min(b.used[0],b.share)*unit;
        g.fill(983,573,active,20,fade(CYAN,.2f));
        g.fill(983+active,573,Math.min(203-active,wave*unit),20,fade(CYAN,.4f));
        g.center(free+" DP free",1084,574,BODY,free==0?GOLD:TEXT);
        for(int k=0;k<MAX;k++){
            int x=224+k*150,n=p.manifest[k];
            boolean full=p.shortage(k)!=null,off=full&&n==0;
            unitCell(g,k,x,595,149,91,true,n>0,off);
            g.right("x"+n,x+141,616,HEADING,n==0?MUTED:GOLD);
            g.right(DP[k]+" DP each",x+141,640,BODY,MUTED);
            g.fill(x+70,662,72,1,EDGE);
            g.right((n*DP[k])+" DP",x+141,664,BODY,n==0?MUTED:CYAN);
        }
        g.btn(982,595,205,31,b.started?"Drop troops [Enter]":"Deploy [Enter]",true,crew==0||!p.legal());
        g.btn(982,630,99,26,"Mixed",false,false,0);
        g.btn(1088,630,99,26,"Armor",false,false,0);
        g.btn(982,660,99,26,"Infantry",false,false,1);
        g.btn(1088,660,99,26,"Clear",false,false,0);
        g.btn(982,690,205,26,!b.started?"1. Leave [Esc]":b.active[0]>0?"Back to fight [R]":
            b.raid==null?"Withdraw [Esc]":"End raid [X]",false,false);
        g.panel(224,690,750,26);
        if(b.started&&b.capacity(0,0)==0)g.text(p.shortage(0),232,694,BODY,GOLD);
        else{
            g.shortcut("Left-click to add",310,694,TEXT);
            g.shortcut("Right-click to remove",483,694,TEXT);
            g.shortcut("[Shift] x10",625,694,TEXT);
            g.shortcut("[Ctrl] x50",734,694,TEXT);
            g.fill(796,691,1,24,EDGE);
            g.text("This wave",804,694,BODY,MUTED);
            g.right(wave+" DP",966,694,BODY,CYAN);
        }
        if(g.over(982,630,99,26))hint(g,"Fill this wave with infantry, tanks and mechs as equipment allows.");
        if(g.over(1088,630,99,26))hint(g,"Send only tanks and mechs. They can capture sites from outside.");
        if(g.over(982,660,99,26))hint(g,"Send marines and heavy infantry to clear buildings intact.");
        if(g.over(1088,660,99,26))hint(g,"Remove every unit from this wave.");
        if(b.started&&b.active[0]>0&&g.over(982,690,205,26))hint(g,"Discard this wave and return to the battle.");
        if(g.over(224,572,550,22))hint(g,"Fleet reserves after this drop. Every 10 marines need one unit of food.");
        if(g.over(785,569,403,24)){
            int control=0;
            for(Base site:b.bases)control+=site.owner==0?1:site.owner==1?-1:0;
            int territory=Math.round(55f*control/b.bases.size());
            g.panel(224,506,750,60);
            g.text("Deployment points",232,508,CONTROL,TEXT);
            g.right(b.used[0]+" on the ground  +  "+wave+" in this wave  /  "+b.share+" maximum",966,508,BODY,TEXT);
            g.text("500 base DP     "+signed(b.strengthAdvantage())+" force balance     "+signed(territory)+" objective control     (400 to 600 DP)",232,527,BODY,GOLD);
            g.text("Force balance includes "+signed(b.operationsBonus)+" fleet operations and "+signed(b.preparedness)+" defender readiness.",232,546,BODY,MUTED);
        }
        if(g.over(224,595,750,91)&&(p.mx-224)%150<149){
            int k=(p.mx-224)/150;
            String cost=MEN[k]+(MEN[k]>1?" marines":" marine")+(GUNS[k]>0?" + "+GUNS[k]+(GUNS[k]>1?" armaments":" armament"):"");
            g.panel(224,506,750,60);
            g.text(NAME[k]+"     "+cost,232,508,CONTROL,TEXT);
            g.right("HP "+HP[k]+"     Armor "+ARM[k]+"     Speed "+SPEED[k],966,508,BODY,TEXT);
            g.text(Weapon.kit(k),232,527,BODY,GOLD);
            String limit=p.shortage(k),role=limit==null?ROLE[k]:limit;
            g.text(g.fit(role,734,BODY),232,546,BODY,limit==null?MUTED:GOLD);
        }
    }
    static String signed(int n){return n>=0?"+"+n:String.valueOf(n);}
    static void command(Canvas g,TacticalPanel p){
        Battle b=p.b;
        int[] alive=new int[MAX],chosen=new int[MAX],groups=new int[9];
        boolean advancing=false;
        for(Unit u:b.units)if(u!=null&&u.team==0&&u.hp>0){
            alive[u.type]++;if(u.selected)chosen[u.type]++;
            if(u.selected&&b.command.advancing(u))advancing=true;
            for(int i=0;i<9;i++)if((u.group&1<<i)!=0)groups[i]++;
        }
        for(int k=0;k<MAX;k++){
            int x=224+k*119;
            boolean none=alive[k]==0;
            unitCell(g,k,x,573,118,47,false,chosen[k]>0,none);
            g.right(chosen[k]+" / "+alive[k],x+112,596,CONTROL,none?MUTED:chosen[k]>0?CYAN:TEXT);
            if(g.over(x,573,118,47))hint(g,unitHint(b,k,chosen[k],alive[k]));
        }
        g.btn(224,624,106,38,"Attack [A]",p.attack,false);
        g.btn(334,624,115,38,"Advance [G]",advancing,false);
        g.btn(453,624,91,38,"Hold [H]",false,false);
        boolean room=b.capacity(0,0)>0;
        g.btn(548,624,270,38,"",room,false);
        g.shortcut("Drop more troops [R]",683,625,TEXT);
        g.center(p.dropStatus(),683,643,BODY,room?TEXT:GOLD);
        g.btn(1076,573,111,19,"All [Ctrl+A]",false,false);
        if(g.over(548,624,270,38))hint(g,room?"Pause and choose reinforcements from your fleet. Press [Enter] to land them.":p.shortage(0));
        if(g.over(334,624,115,38))hint(g,"Squads take and hold sites in sequence. Give a manual order to take control.");
        if(g.over(224,624,106,38))hint(g,"Click a target to attack, a building to demolish or open ground to attack while moving.");
        if(g.over(453,624,91,38))hint(g,"Stop the selected units and hold their positions.");
        if(g.over(1076,573,111,19))hint(g,"Select every friendly unit on the ground.");
        g.panel(224,666,594,22);
        if(ArmorAssault.selected(b)){
            g.btn(224,666,125,22,"Breach [V]",p.breaching,false);
            g.text(p.breaching?"Click a facility to demolish and occupy. Right-click to cancel.":
                "Tanks and mechs demolish the target and move onto the ruins.",357,669,BODY,p.breaching?GOLD:TEXT);
            if(g.over(224,666,125,22))hint(g,"Only selected armor will fire. Demolition can injure troops inside and disrupt industry.");
        }else if(advancing){
            int[] count=new int[Command.Phase.values().length];
            for(Command.Squad squad:b.command.squads)if(squad.team==0&&squad.phase!=null){
                for(Unit member:squad.members)if(member.selected&&member.hp>0){count[squad.phase.ordinal()]++;break;}
            }
            g.text("Squads    Hold "+count[Command.Phase.HOLD.ordinal()]+"    Gather "+count[Command.Phase.GATHER.ordinal()]
                +"    Assault "+count[Command.Phase.ASSAULT.ordinal()]+"    Secure "+count[Command.Phase.SECURE.ordinal()]
                +"    Fall back "+count[Command.Phase.FALL_BACK.ordinal()],232,669,BODY,CYAN);
        }else{
            g.text("Right-click to move or enter",232,669,BODY,TEXT);
            g.shortcut("Queue orders [Shift]",533,669,TEXT);
            g.right("Middle-drag to pan",810,669,BODY,TEXT);
        }
        tools(g,p);
        g.header(829,573,243,"In orbit");
        stores(g,829,594,358,b.men-b.landed,b.guns-b.committed,b.food-b.eaten);
        p.support.button(g,p);
        g.btn(1001,624,186,38,b.raid==null?"Withdraw [Esc]":"Extract [X]",b.raid!=null&&b.raid.done()>0,false);
        if(g.over(1001,624,186,38))hint(g,"Review the withdrawal. Once confirmed, all units stop fighting and return to the ships.");
        g.header(829,666,358,"Control groups");
        int slot=0;
        for(int i=0;i<9;i++)if(groups[i]>0){
            int x=829+40*slot++;
            g.btn(x,687,38,28,""+(i+1),false,false,0);
            if(g.over(x,687,38,28))hint(g,"Group "+(i+1)+"  /  "+groups[i]+" units");
        }
        if(slot==0)g.shortcut("Save the selection with [Ctrl+1-9]",1008,692,TEXT);
    }
    static void tools(Canvas g,TacticalPanel p){
        for(TacticalPanel.Tool tool:TacticalPanel.TOOLS)
            g.btn(tool.x,690,tool.w,26,tool.label(p),tool.active(p),false);
    }
    static void hint(Canvas g,String s){
        float w=g.width(s,BODY)+22;
        g.panel(224,539,w,25);
        g.keys(s,235,542,BODY,TEXT);
    }

    // Windows

    static void choice(Canvas g,int y,String text){
        boolean hover=g.over(242,y,207,30);
        if(hover){
            g.fill(242,y,207,30,STRIP);
            g.hot=4000000+y;
        }
        g.keys(text,247,y+6,CONTROL,hover?WHITE:TEXT);
    }
    static String outcome(Canvas g,TacticalPanel p,int k){
        Invasion s=p.session;
        return switch(k){
            case 0 -> "Take control of the colony and pay its upkeep.";
            case 1 -> p.canGive()?"Transfer control to "+g.fit(s.recipients.get(p.recipient).getDisplayName(),412,BODY)+"."
                :"No eligible faction can take control of this colony.";
            case 2 -> s.canLiberate()?"Restore the colony to "+g.fit(s.original.getDisplayName(),400,BODY)+"."
                :"The colony has no eligible former owner.";
            case 3 -> "Seize available stockpiles and withdraw. This adds 2 unrest.";
            default -> "Return to orbit and leave the colony with its current owner.";
        };
    }

    // Both result screens use the same columns and five-row page controls.
    static void table(Canvas g,int y,int h,int mid,int end,String left,String middle,String last){
        g.panel(288,y,624,h);
        g.header(289,y+1,mid-290,left);
        g.header(mid,y+1,end-mid-1,middle);
        g.header(end,y+1,911-end,last);
        g.fill(mid-1,y+19,1,h-20,fade(EDGE,.6f));
        g.fill(end-1,y+19,1,h-20,fade(EDGE,.6f));
    }
    static void pages(Canvas g,TacticalPanel p,int rows){
        if(rows<=5)return;
        g.btn(342,452,82,28,"Previous",false,p.summaryPage==0,0);
        g.center("Page "+(p.summaryPage+1)+" of "+((rows+4)/5),600,458,BODY,MUTED);
        g.btn(779,452,82,28,"Next",false,!p.biggerPage(),0);
    }
    private static void losses(Canvas g,Battle b){
        table(g,134,136,558,733,"Unit type","Friendly losses","Garrison losses");
        int rows=MAX+(b.militia>0?1:0),step=114/rows;
        for(int k=0;k<rows;k++){
            boolean militia=k==MAX;
            int y=154+k*step,enemy=militia?b.militiaLost:b.loss[1][k]-(k==0?b.militiaLost:0);
            if(k%2==1)g.fill(289,y,622,step,fade(EDGE,.14f));
            if(k==0||militia)g.core(MARINE,308,y+step*.5f,18,18,0,militia?MUTED:WHITE);
            else g.quad(299,y+(step-18)*.5f,18,18,0,k*128,4096+1280,128,128,WHITE);
            int baseline=y+(step-16)/2;
            g.text(militia?"Militia":NAME[k],325,baseline,BODY,TEXT);
            g.right(militia?"-":""+b.loss[0][k],721,baseline,BODY,!militia&&b.loss[0][k]>0?CYAN:MUTED);
            g.right(""+enemy,899,baseline,BODY,enemy>0?RED:MUTED);
        }
        g.text("Marines lost",295,278,BODY,TEXT);
        g.right(""+personnel(b.loss[0]),432,278,BODY,GOLD);
        g.text("Arms lost",450,278,BODY,TEXT);
        g.right(""+Invasion.cost(b.loss[0],GUNS),567,278,BODY,GOLD);
        g.text("Food",587,278,BODY,TEXT);
        g.right(""+b.eaten,666,278,BODY,GOLD);
        g.text("Fuel",685,278,BODY,TEXT);
        g.right(""+b.support.fuelUsed,762,278,BODY,GOLD);
        g.text("Supplies",782,278,BODY,TEXT);
        g.right(""+b.support.suppliesUsed,899,278,BODY,GOLD);
    }
    static void report(Canvas g,TacticalPanel p){
        Battle b=p.b;
        Invasion s=p.session;
        boolean decide=b.raid==null&&b.state==WON&&s!=null;
        float open=Math.min(1,p.endAge/TacticalPanel.END_DELAY),in=1-(1-open)*(1-open)*(1-open);
        g.fill(0,0,1200,720,fade(0xb500060c,open));
        float extent=(decide?620:548)*.5f;
        g.panel(268,70+extent*(1-in),664,extent*2*in);
        if(open<1)return;
        String title=b.raid!=null?RaidUI.title(b):b.state==WON?"Garrison surrendered":
            b.state==RETREAT?"Forces withdrawn":"Assault repelled";
        String planet=s==null?b.world.name():s.planetName;
        g.text(g.fit(planet,290,TITLE),290,80,TITLE,TEXT);
        g.right(title,909,80,HEADING,b.state==WON?CYAN:b.state==RETREAT?GOLD:RED);
        String summary=b.raid!=null?RaidUI.summary(b):
            b.withdrawal.active?b.withdrawal.recovered+" extracted     "+b.withdrawal.stranded+" left behind":
            (b.landed-personnel(b.loss[0]))+" of "+b.landed+" marines returned to the fleet.";
        g.text(summary,291,107,BODY,TEXT);
        g.right("Duration "+time(b.tick),909,107,BODY,MUTED);
        losses(g,b);
        if(b.raid!=null){RaidUI.results(g,p);return;}
        table(g,304,141,594,719,"Facility","Damage","Est. disruption");
        for(int j=0;j<5&&j+p.summaryPage*5<b.bases.size();j++){
            Base base=b.bases.get(j+p.summaryPage*5);
            int y=324+j*24,damage=Math.round(100*base.damage/base.max),days=base.disruption();
            if(j%2==1)g.fill(289,y,622,24,fade(EDGE,.14f));
            g.text(g.fit(base.site.name(),281,BODY),300,y+3,BODY,TEXT);
            g.right(damage+"%",706,y+3,BODY,damage>0?GOLD:MUTED);
            g.right(days==0?"None":days+" days",899,y+3,BODY,days>0?GOLD:MUTED);
        }
        pages(g,p,b.bases.size());
        if(!decide){
            if(b.state!=WON)g.center("The colony remains under its current owner.",600,510,BODY,TEXT);
            g.btn(496,560,210,38,"1. Return to fleet [Enter]",true,false);
            return;
        }
        if(p.action==3)g.btn(367,494,470,31,"<   Plunder priority   "+Plunder.PRIORITY[p.priority]+"   >",true,false);
        else if(p.canGive())g.btn(367,494,470,31,"<   Transfer to "+g.fit(s.recipients.get(p.recipient).getDisplayName(),302,CONTROL)+"   >",p.action==1,false);
        else g.header(289,501,622,"Colony control");
        int show=p.action;
        for(int k=0;k<5;k++){
            g.btn(295+k*124,535,116,39,(k+1)+". "+Invasion.ACTION[k],p.action==k,!p.allowed(k));
            if(g.over(295+k*124,535,116,39))show=k;
        }
        g.center(show<0?"Choose what happens to the colony.":outcome(g,p,show),600,585,BODY,show<0?GOLD:TEXT);
        if(g.over(367,494,470,31)&&(p.action==3||p.canGive()))
            g.center("Click for the next option or right-click for the previous one.",600,609,BODY,MUTED);
        else if(p.action>=0)g.shortcut("Clear selection [Esc]",600,609,TEXT);
        g.btn(496,640,210,38,p.action<0?"Confirm":"Confirm [Enter]",p.action>=0,p.action<0);
    }
}
