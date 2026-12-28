package dropamarine;

import static dropamarine.InterfaceFont.Style.*;

import static dropamarine.Battle.*;
import static dropamarine.Canvas.*;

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
        for(int slot=0;slot<b.shipCount;slot++){
            float x=12+(PAD-r)*dx,y=582+(b.padY(b.padForShip(slot))-r)*dy;
            g.fill(x,y,2*r*dx,2*r*dy,fade(CYAN,.35f));
            g.edge(x,y,2*r*dx,2*r*dy,CYAN);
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
