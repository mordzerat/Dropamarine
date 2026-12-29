package dropamarine;

import org.lwjgl.input.Keyboard;
import static dropamarine.InterfaceFont.Style.*;

import static dropamarine.Battle.*;
import static dropamarine.Canvas.*;
import static dropamarine.TacticalPanel.TOP;
import static dropamarine.TacticalPanel.BOTTOM;

/** Raid orders, the extraction countdown and the handoff to the campaign's spoils screen. */
final class RaidUI {
    static final int PER_PAGE=5;
    static int row(Raid raid){
        return switch(raid.total()){case 1 -> 165;case 2 -> 80;case 3 -> 76;default -> 70;};
    }
    static int targetAt(TacticalPanel p){
        Raid r=p.b.raid;
        if(p.my<115||p.mx<1014||p.mx>=1192)return -1;
        int index=(p.my-115)/row(r),item=p.raidPage*PER_PAGE+index;
        return index<PER_PAGE&&item<r.total()?r.site(item):-1;
    }
    static void orders(Canvas g,TacticalPanel p){
        Battle b=p.b;Raid r=b.raid;
        g.header(8,474,178,b.withdrawal.active?"Pickup":r.sabotage?"Sabotage":"Raid orders");
        if(b.withdrawal.active){
            g.center("Units are returning",97,500,BODY,TEXT);
            g.center(b.shipCount==1?"to the marked pad.":"to the marked pads.",97,520,BODY,TEXT);
        }else if(r.done()==r.total()){
            g.center("All targets secured",97,498,BODY,CYAN);
            g.center("Extract to complete",97,520,BODY,TEXT);
            g.center("the raid.",97,538,BODY,TEXT);
        }else{
            g.center(r.sabotage?"Capture a target or":"Capture a marked",97,496,BODY,TEXT);
            g.center(r.sabotage?"deal 50% damage.":"site, then extract.",97,514,BODY,TEXT);
            g.center("One site is enough.",97,538,BODY,MUTED);
        }
        g.header(1014,75,178,"Raid objectives");
        g.center(r.done()+" of "+r.total()+" secured",1103,96,BODY,TEXT);
        int step=row(r);
        for(int n=0;n<PER_PAGE&&n+p.raidPage*PER_PAGE<r.total();n++){
            int i=n+p.raidPage*PER_PAGE;
            int index=r.site(i),y=115+n*step;
            Base base=b.bases.get(index);
            boolean done=r.completed(i),hover=g.over(1014,y,178,step);
            int color=done?CYAN:b.withdrawal.active?MUTED:GOLD;
            if(hover){g.fill(1014,y,178,step,fade(EDGE,.7f));g.hot=2000000+i;}
            int top=y+4;
            if(r.total()==1&&g.industry(base.site,index,1015,top,176,88)){
                g.edge(1015,top,176,88,hover?CYAN:EDGE);top+=93;
            }
            String name=r.objectiveName(i);
            String site=(index==0?"HQ":"#"+(index+1))+"   "+base.site.name();
            String status=done?"Secured":b.withdrawal.active?"Missed":r.sabotage?
                Math.min(49,(int)(100f*base.damage/base.max))+"% / 50% damage":base.contested?"Contested":"Capture site";
            g.text(g.fit(name,169,BODY),1018,top,BODY,TEXT);
            g.text(g.fit(site,169,BODY),1018,top+19,BODY,MUTED);
            g.text(status,1018,top+38,BODY,color);
            if(!done&&!b.withdrawal.active){
                if(r.sabotage)g.bar(1018,y+step-8,169,2f*base.damage/base.max,GOLD);
                else if(Theater.contested(base))Overlay.flag(g,base,1018,y+step-8,169,3);
            }
            g.fill(1014,y+step-1,178,1,fade(EDGE,.65f));
            if(hover)Overlay.hint(g,g.fit(name+"   /   "+site+"   /   "+status,740,BODY));
        }
        if(r.total()>PER_PAGE){
            g.btn(1014,477,85,25,"Previous",false,p.raidPage==0,0);
            g.btn(1105,477,87,25,"Next",false,(p.raidPage+1)*PER_PAGE>=r.total(),1);
            g.center((p.raidPage+1)+" / "+((r.total()+PER_PAGE-1)/PER_PAGE),1103,507,BODY,MUTED);
        }else if(r.total()<=3){
            int y=128+step*r.total();
            g.header(1014,y,178,b.shipCount==1?"Landing pad":"Landing pads");
            boolean danger=b.command.extractionThreatened(),clear=b.active[1]==0&&personnel(b.reserve[1])==0;
            String state=clear?"Clear for pickup":danger?"Route threatened":b.active[1]==0?"Stand by":"Defenders active";
            g.center(state,1103,y+23,BODY,danger?RED:clear?CYAN:GOLD);
            for(int i=0;i<p.ships.size();i++){
                Dropship ship=p.ships.get(i);
                int top=y+48+i*38;
                Theater.lander(g,p,i,1031,top+16,16,0,WHITE);
                g.text(g.fit(ship.name(),126,BODY),1053,top,BODY,TEXT);
                g.text(g.fit(ship.hull(),126,BODY),1053,top+16,BODY,MUTED);
            }
        }
        g.center("Click target to locate",1103,536,BODY,MUTED);
    }

    static void pickupMap(Canvas g,TacticalPanel p){
        Battle b=p.b;
        float dx=200f/b.w,dy=124f/b.h;
        int r=Withdrawal.PAD_HALF;
        if(p.ask)routes(g,p,true);
        for(int slot=0;slot<b.shipCount;slot++){
            float x=12+(PAD-r)*dx,y=582+(b.padY(b.padForShip(slot))-r)*dy;
            g.fill(x,y,2*r*dx,2*r*dy,fade(CYAN,.35f));
            g.edge(x,y,2*r*dx,2*r*dy,CYAN);
        }
    }

    static void click(TacticalPanel p){
        if(p.press(475,602,149,28))key(p,Keyboard.KEY_F);
        else if(p.press(631,602,149,28))key(p,Keyboard.KEY_D);
        else if(p.press(475,673,149,28))key(p,Keyboard.KEY_S);
    }
    static void key(TacticalPanel p,int k){
        ExtractionPlan plan=p.b.withdrawal.plan;
        if(!p.ask||p.extracting()||plan==null)return;
        if(k==Keyboard.KEY_F)plan.selected=plan.fast;
        if(k==Keyboard.KEY_D)plan.selected=plan.safer;
        if(plan.smokeBlock!=null||plan.selected.screen<0)plan.smoke=false;
        else if(k==Keyboard.KEY_S)plan.smoke=!plan.smoke;
        p.pickupWindow=plan.selected.window;
    }
    private static void routes(Canvas g,TacticalPanel p,boolean mini){
        Battle b=p.b;
        ExtractionPlan plan=b.withdrawal.plan;
        if(plan==null)return;
        float dx=mini?200f/b.w:p.zoom,dy=mini?124f/b.h:p.zoom;
        float ox=(mini?12:p.sx(0))+.5f*dx,oy=(mini?582:p.sy(0))+.5f*dy;
        float l=p.railed()?195:1,r=1200-l;
        for(int[] line:plan.selected.lines){
            for(int i=1;i<line.length;i++){
                int a=line[i-1],c=line[i];
                boolean exposed=plan.fire[c]>0;
                // Join consecutive samples within the same fire lane.
                int end=Math.min(line.length,i+(mini?5:p.zoom>7?2:4));
                while(i+1<end&&(plan.fire[line[i+1]]>0)==exposed)c=line[++i];
                if(a==c)continue;
                float x=ox+(a%b.w)*dx,y=oy+(a/b.w)*dy,u=ox+(c%b.w)*dx,v=oy+(c/b.w)*dy;
                if(!mini&&(x<l||x>r||u<l||u>r||y<TOP+1||y>BOTTOM-1||v<TOP+1||v>BOTTOM-1))continue;
                if(!mini)g.line(x,y,u,v,5,0x80000000);
                g.line(x,y,u,v,mini?1.5f:exposed?4:2.5f,exposed?RED:CYAN);
            }
        }
        if(plan.smoke){
            int q=plan.selected.screen;
            float x=ox+(q%b.w)*dx,y=oy+(q/b.w)*dy;
            int radius=FleetSupport.Task.SMOKE.radius;
            for(int i=0;i<32;i++){
                double a=Math.PI*i/16,c=Math.PI*(i+1)/16;
                float u=x+dx*radius*(float)Math.cos(a),v=y+dy*radius*(float)Math.sin(a);
                float m=x+dx*radius*(float)Math.cos(c),n=y+dy*radius*(float)Math.sin(c);
                if(mini?u>12&&u<212&&m>12&&m<212&&v>582&&v<706&&n>582&&n<706:
                        u>l&&u<r&&m>l&&m<r&&v>TOP&&v<BOTTOM&&n>TOP&&n<BOTTOM)
                    g.line(u,v,m,n,mini?1:2,GOLD);
            }
        }
    }

    static void confirm(Canvas g,TacticalPanel p){
        Battle b=p.b;Raid raid=b.raid;
        if(b.withdrawal.plan==null)p.pickupWindow=b.withdrawal.preview(b);
        ExtractionPlan plan=b.withdrawal.plan;
        int alive=b.withdrawal.left(b);
        boolean none=alive==0;
        g.fill(0,TOP,1200,BOTTOM-TOP,0x48000004);
        routes(g,p,false);
        g.fill(218,569,980,150,INK);g.scan(218,569,980,150);
        g.panel(224,575,965,138);
        g.fill(458,585,1,117,EDGE);g.fill(797,585,1,117,EDGE);
        g.text(raid==null?"Withdraw?":none?"End the raid?":"Extract?",244,584,TITLE,TEXT);
        g.text(none?"No survivors":"Orders will be locked.",245,611,BODY,GOLD);
        Overlay.choice(g,640,raid==null?"1. Withdraw [Enter]":none?"1. End raid [Enter]":"1. Extract [Enter]");
        Overlay.choice(g,674,p.planning?"2. Keep planning [Esc]":"2. Keep fighting [Esc]");
        if(none){
            g.text("No troops remain on the ground.",475,594,BODY,TEXT);
            g.text("You can still send reinforcements.",475,620,BODY,TEXT);
        }else{
            boolean safer=plan.selected==plan.safer;
            g.text("Pickup route",475,581,HEADING,TEXT);
            g.right("Liftoff in "+Overlay.time(p.pickupWindow+HZ-1),780,582,BODY,GOLD);
            g.btn(475,602,149,28,"Fastest [F]",!safer,false);
            g.btn(631,602,149,28,"Safer [D]",safer,false);
            int risk=plan.selected.risk;
            g.text(risk>0?"Marines crossing fire lanes   "+plan.selected.exposed:"No known fire lanes on route",
                475,634,BODY,risk>0?RED:CYAN);
            int saved=plan.fast.risk-plan.safer.risk;
            if(saved>0)g.text("Safer route   ~"+Math.round(100f*saved/plan.fast.risk)+"% less exposure",475,651,BODY,TEXT);
            else g.text("Both routes have the same risk.",475,651,BODY,MUTED);
            String reason=plan.selected.screen<0?"No infantry en route":plan.smokeBlock;
            g.btn(475,673,149,28,"Smoke [S]",plan.smoke,reason!=null);
            g.text(g.fit(reason!=null?reason:FleetSupport.Task.SMOKE.cost(),151,BODY),633,679,BODY,reason!=null?MUTED:plan.smoke?GOLD:TEXT);
        }
        g.text("Surviving marines",815,585,BODY,TEXT);
        g.right(""+alive,1170,585,HEADING,none?RED:CYAN);
        g.text(raid==null?"Marines lost":"Objectives secured",815,609,BODY,TEXT);
        g.right(raid==null?""+personnel(b.loss[0]):raid.done()+" / "+raid.total(),1170,609,HEADING,raid==null||raid.done()==0?GOLD:CYAN);
        String progress=raid==null?"Colony ownership will stay unchanged.":
            none||raid.done()==0?"You will return empty-handed.":raid.done()<raid.total()?
            "Unsecured objectives will be forfeited.":"One survivor must board to claim the spoils.";
        g.text(progress,815,637,BODY,raid!=null&&(none||raid.done()<raid.total())?GOLD:TEXT);
        if(!none){
            g.text(b.command.extractionThreatened()?"Enemy troops are closing in.":"All units will stop fighting and return.",815,659,BODY,b.command.extractionThreatened()?RED:TEXT);
            g.text("Anyone left behind will be lost.",815,681,BODY,GOLD);
        }
    }
    static void zone(Canvas g,TacticalPanel p){
        Battle b=p.b;
        float x=p.sx(PAD),r=Withdrawal.PAD_HALF*p.zoom;
        if(x+r<0||x-r>1200)return;
        String label=2*r>=g.width("Pickup",READOUT)+12?"Pickup":"Evac";
        float w=g.width(label,READOUT)+10;
        for(int slot=0;slot<b.shipCount;slot++){
            float y=p.sy(b.padY(b.padForShip(slot)));
            g.fill(x-r,y-r,2*r,2*r,fade(CYAN,.18f));
            g.edge(x-r,y-r,2*r,2*r,fade(CYAN,.8f));
            Theater.corners(g,x-r,y-r,2*r,2*r,CYAN);
            g.panel(x-w/2,y-r-22,w,20);
            g.center(label,x,y-r-20,READOUT,CYAN);
        }
    }


    static void evacuation(Canvas g,TacticalPanel p){
        Battle b=p.b;Withdrawal r=b.withdrawal;
        int left=r.left(b),lost=personnel(b.loss[0]);
        boolean danger=b.command.extractionThreatened();
        g.panel(224,575,594,108);
        g.header(225,576,592,b.raid==null?"Withdrawal":"Extraction");
        g.text("Aboard",240,603,BODY,TEXT);
        g.right(""+r.recovered,392,603,HEADING,CYAN);
        g.text("Returning",424,603,BODY,TEXT);
        g.right(""+left,590,603,HEADING,TEXT);
        g.text("Lost",622,603,BODY,TEXT);
        g.right(""+lost,799,603,HEADING,lost>0?RED:MUTED);
        g.bar(240,630,558,r.recovered/(float)Math.max(1,left+r.recovered),CYAN);
        g.center(danger?"Enemy troops are cutting off the pickup route.":"All units are returning to the ships. Orders are locked.",
            521,647,BODY,danger?RED:TEXT);
        Overlay.tools(g,p);
        g.panel(829,575,358,141);
        g.header(830,576,356,"Time to liftoff");
        g.center(Overlay.time(r.remaining+HZ-1),1008,603,TIMER,r.remaining<=10*HZ?RED:TEXT);
        g.center("Anyone still ashore will be lost.",1008,642,BODY,GOLD);
        g.btn(844,675,328,31,"Locate last unit [L]",false,false);
    }
    static String title(Battle b){
        if(b.state!=WON)return b.state==RETREAT?"Raid called off":"Raid repelled";
        return b.raid.done()==b.raid.total()?"Raid complete":"Partial success";
    }
    static String summary(Battle b){
        Raid r=b.raid;
        return b.withdrawal.recovered+" extracted     "+b.withdrawal.stranded+" left behind     "+
            (b.state==WON?r.done():0)+" of "+r.total()+" secured";
    }
    static void results(Canvas g,TacticalPanel p){
        Battle b=p.b;Raid r=b.raid;
        Overlay.table(g,304,141,545,764,"Objective","Facility","Result");
        for(int j=0;j<5&&j+5*p.summaryPage<r.total();j++){
            int i=j+5*p.summaryPage,y=324+j*24;
            boolean secured=r.completed(i),success=secured&&b.state==WON;
            if(j%2==1)g.fill(289,y,622,24,fade(EDGE,.14f));
            g.text(g.fit(r.objectiveName(i),232,BODY),300,y+3,BODY,TEXT);
            g.text(g.fit(b.bases.get(r.site(i)).site.name(),195,BODY),557,y+3,BODY,TEXT);
            String result=success?r.sabotage?"Sabotaged":"Recovered":secured?"Lost":"Missed";
            g.center(result,838,y+3,BODY,success?CYAN:secured?RED:MUTED);
        }
        Overlay.pages(g,p,r.total());
        g.center(b.state==WON?"Continue to the raid results.":"No objectives recovered.",600,504,BODY,TEXT);
        g.center("The colony remains under its current owner.",600,527,BODY,MUTED);
        g.btn(496,560,210,38,b.state==WON?"1. Raid results [Enter]":"1. Return to fleet [Enter]",true,false);
    }
}
