package dropamarine;

import static dropamarine.InterfaceFont.Style.*;

import java.util.*;
import static dropamarine.Battle.*;
import static dropamarine.Canvas.*;

/** Battlefield artwork. Static structures use one draw per footprint. */
final class Theater {
    // Connect the colony's actual sites, with a branch to each approach.
    record Road(float x,float y,float ex,float ey,float width,int index){}
    final List<Road> roads=new ArrayList<>();
    final District district;
    final Landscape landscape;
    Theater(Battle b){
        new RoadNetwork(b,roads);
        // Clear incidental obstacles along the shoulders before any orders are issued.
        if(b.features.removeIf(f->{
            for(Road road:roads){
                float dx=Math.max(0,Math.abs(f.x()-road.x)-f.rx());
                float dy=Math.max(0,Math.abs(f.y()-road.y)-f.ry());
                if(dx*dx+dy*dy<sq(road.width*.5f+1.3f)){
                    b.collapse(b.building(b.slot(f.x(),f.y())));
                    b.stamp(f.x(),f.y(),f.rx(),f.ry(),0);
                    return true;
                }
            }
            return false;
        }))b.clearances();
        district=new District(b,roads);
        b.scenery=new Scenery(b,district);
        landscape=new Landscape(b);
    }
    void mini(Canvas g,Battle b){
        g.fill(12,582,200,124,PANEL);
        landscape.mini(g,b);
        for(District.Block a:district.blocks){
            float r=a.radius()*200f/b.w;g.fill(12+a.x()*200f/b.w-r,582+a.y()*124f/b.h-r,2*r,2*r,0xff3b4952);
        }
        for(Road road:roads)g.line(12+road.x*200/b.w,582+road.y*124/b.h,12+road.ex*200/b.w,582+road.ey*124/b.h,2,0xff455260);
    }
    static void effect(Canvas g,int kind,float x,float y,float radius,int color){
        g.quad(x-radius,y-radius,radius*2,radius*2,0,1024+128*kind,464,128,128,color);
    }
    static void corners(Canvas g,float x,float y,float w,float h,int c){
        float n=Math.min(9,Math.min(w,h)*.25f);
        for(int i=0;i<4;i++){
            float l=(i&1)==0?x:x+w-2,t=i<2?y:y+h-2;
            g.fill((i&1)==0?l:l-n+2,t,n,2,c);
            g.fill(l,i<2?t:t-n+2,2,n,c);
        }
    }
    static int kind(Base base,int i){return kind(base.site,i);}
    static int kind(Site site,int i){
        if(i==0)return 0;
        String id=site.id().toLowerCase(Locale.ROOT);
        return switch(id){
            case "population" -> 0;
            case "heavybatteries","grounddefenses" -> 1;
            case "mining","techmining" -> 2;
            case "spaceport","megaport" -> 3;
            case "heavyindustry","refining" -> 4;
            case "farming","aquaculture" -> 5;
            case "fuelprod","fuelproduction" -> 6;
            case "orbitalworks","waystation" -> 7;
            case "militarybase","patrolhq","highcommand" -> 8;
            case "commerce" -> 9;
            case "planetaryshield" -> 10;
            default -> site.defense()>0?1:id.contains("port")?3:11;
        };
    }
    static void lander(Canvas g,TacticalPanel p,int slot,float x,float y,float r,float angle,int tint){
        Dropship ship=p.ships.get(slot);
        // Starsector hull art points up. The tactical map faces east at angle zero.
        g.core(FLEET+slot,x,y,2*r*ship.width(),2*r*ship.height(),angle+1.5707963f,tint);
    }
    static void parked(Canvas g,TacticalPanel p){
        if(!p.extracting()&&(!p.planning||p.b.started&&p.clock-p.landedTime<FLIGHT+.32f))return;
        float z=p.zoom;
        for(int slot=0;slot<p.ships.size();slot++){
            int pad=p.b.padForShip(slot);
            float x=p.sx(PAD),y=p.sy(p.b.padY(pad)),angle=(1-pad)*.32f;
            lander(g,p,slot,x+1.1f*z,y+1.5f*z,7.5f*z,angle,0x90000000);
            lander(g,p,slot,x,y,7.5f*z,angle,WHITE);
            if(p.extracting())continue;
            if(x<0||x>1200||y<86||y>545)continue;
            Dropship ship=p.ships.get(slot);
            String name=g.fit(ship.name(),192,BODY),hull=g.fit(ship.hull(),192,BODY);
            float left=x+8.6f*z,w=16+Math.max(g.width(name,BODY),g.width(hull,BODY));
            if(left+w>(p.railed()?1006:1200))continue;
            g.fill(left,y-19,w,38,0xe609131d);g.fill(left,y-19,2,38,CYAN);
            g.text(name,left+8,y-18,BODY,TEXT);
            g.text(hull,left+8,y,BODY,CYAN);
        }
    }
    /** Paved ground of a compound with its service lanes, landing pads and bay markings. */
    static void apron(Canvas g,TacticalPanel p,Base a,int kind){
        float z=p.zoom,x=p.sx(a.x),y=p.sy(a.y),w=(a.wide+.6f)*z,h=(a.deep+.6f)*z;
        if(x+w<0||x-w>1200||y+h<65||y-h>568)return;
        g.fill(x-w-.5f*z,y-h-.5f*z,2*w+z,2*h+z,0x70352c24);
        g.fill(x-w,y-h,2*w,2*h,0xe5353b40);
        int tile=kind==2||kind==4||kind==6||kind==7||kind==11?1536:1024;
        int tint=switch(kind){
            case 1,8 -> 0xffa9b7b6;
            case 2,4,6,7,11 -> 0xffe0cbb5;
            case 5,9 -> 0xffbcd4b8;
            default -> 0xffd2dde7;
        };
        for(int v=-a.deep;v<a.deep;v+=8)for(int u=-a.wide;u<a.wide;u+=8){
            int n=Math.min(8,a.wide-u),m=Math.min(8,a.deep-v);
            g.quad(x+u*z,y+v*z,n*z,m*z,0,tile,Scenery.HANGAR+1536,n*64,m*64,tint);
        }
        for(int s=-1;s<=1;s+=2){
            float lx=x+s*(a.w+LANE)*z,ly=y+s*(a.h+LANE)*z;
            g.fill(lx-1.6f*z,y-h,3.2f*z,2*h,0xcb30343a);g.fill(x-w,ly-1.6f*z,2*w,3.2f*z,0xcb30343a);
            float line=Math.max(.11f*z,.7f);
            for(float v=-a.deep+.5f;v<a.deep;v+=2)g.fill(lx-.05f*z,y+v*z,line,z,0xbddaab5a);
            for(float u=-a.wide+.5f;u<a.wide;u+=2)g.fill(x+u*z,ly-.05f*z,z,line,0xbddaab5a);
        }
        // Keep-clear markings round the building.
        float bw=(a.w+.45f)*z,bh=(a.h+.45f)*z,t=Math.max(1,.12f*z);
        g.fill(x-bw,y-bh,2*bw,t,0xb0d9a94e);g.fill(x-bw,y+bh,2*bw,t,0xb0d9a94e);
        g.fill(x-bw,y-bh,t,2*bh,0xb0d9a94e);g.fill(x+bw,y-bh,t,2*bh,0xb0d9a94e);
        if(kind==3&&a.wide>=27)for(int s=-1;s<=1;s+=2)
            g.quad(x+(s*FIELD-8)*z,y-8*z,16*z,16*z,0,0,Scenery.HANGAR+1024,1024,1024,WHITE);
        else if(z>=7)for(int s=-1;s<=1;s+=2)for(int i=-2;i<=2;i++){
            // Striped loading bays.
            float u=x+(s*(a.w+a.wide+4.6f)*.5f-1)*z,v=y+(i*3.4f-.7f)*z;
            if(Math.abs(i*3.4f)+1.6f>a.deep||i==0)continue;
            for(int k=0;k<5;k++)g.line(u+k*.4f*z,v+1.4f*z,u+(k*.4f+.8f)*z,v,.13f*z,0x90d9a94e);
        }
    }
    /** Distance of the two landing fields from the terminal. */
    static final int FIELD=20;
    void ground(Canvas g,TacticalPanel p){
        Battle b=p.b;
        float z=p.zoom;
        landscape.surface(g,p);
        district.pavement(g,p);
        district.streets(g,p);
        landscape.highways(g,p,roads);
        for(Feature f:b.features)if(!f.rocks()){
            float x=p.sx(f.x()),y=p.sy(f.y());
            g.quad(x-2*f.rx()*z,y-1.75f*f.ry()*z,4*f.rx()*z,3.5f*f.ry()*z,(f.x()%7-3)*.14f,1536,3072,512,512,WHITE);
        }
        Landscape.pads(g,p);
        for(int i=0;i<b.bases.size();i++)apron(g,p,b.bases.get(i),kind(b.bases.get(i),i));
        landscape.outcrops(g,p);
        b.scenery.ground(g,p);
        district.footTraffic(g,p);
        district.structures(g,p);
        if(p.extracting()||p.ask)RaidUI.zone(g,p);
        for(int slot=0;slot<p.ships.size();slot++){
            int j=b.padForShip(slot);
            float x=p.sx(PAD),y=p.sy(b.padY(j)),r=6.6f*z;
            effect(g,3,x,y,r,0x4c76eedb);
            for(int i=0;i<12;i++){
                double a=(i+.5)*Math.PI/6;
                effect(g,0,x+(float)Math.cos(a)*7.15f*z,y+(float)Math.sin(a)*6.35f*z,z,fade(0xee63fff0,.55f+.45f*(float)Math.sin(p.clock*4-i)));
            }
        }
        for(int i=0;i<b.casualties;i++){
            int cell=b.debris[i];
            if(p.hidden(cell))continue;
            float x=p.sx(cell%b.w+.5f),y=p.sy(cell/b.w+.5f);
            if(x<0||x>1200||y<65||y>568)continue;
            if(b.corpse[cell]>2)effect(g,4,x,y,1.2f*z,WHITE);
            else g.fill(x,y,Math.max(1.4f,z*.4f),Math.max(.8f,z*.2f),0xbd3c2121);
        }
    }
    static void atmosphere(Canvas g,TacticalPanel p){
        Battle b=p.b;
        int k=b.world.biome();
        float left=Math.max(0,p.sx(0)),wide=Math.min(1200,p.sx(b.w))-left;
        if(k==3||k==4||k==1){
            for(int i=0;i<64;i++){
                float t=p.air()*(.72f+i%5*.27f);
                float x=left+(i*213.9f+t)%wide;
                float y=65+(i*71.3f+t*(k==4?1.3f:k==3?-.74f:.23f)+503000)%503;
                if(k==3)effect(g,0,x,y,4,0xcaff821c);
                else if(k==4)g.fill(x,y,2,2,0xbbffffff);
                else g.fill(x,y,7,1,0x65ffc079);
            }
        }
        // Dust from the landing. Runs on interface time so a tactical pause does not freeze it.
        float age=(p.clock-p.landedTime)/1.5f;
        if(b.started&&age<1){
            for(int slot=0;slot<Math.min(p.ships.size(),b.waveUnits);slot++){
                int j=b.padForShip(slot);
                float x=p.sx(PAD),y=p.sy(b.padY(j)),size=p.zoom*(8+age*12);
                effect(g,3,x,y,size,fade(0xcc99ffef,1-age));
                effect(g,1,x,y,size,fade(0x99fedbbf,1-age));
            }
        }
    }
    static final float FLIGHT=2.6f;
    /** Empty dropships climb out over the colony after each landing. */
    static void flight(Canvas g,TacticalPanel p){
        if(p.extracting())return;
        Battle b=p.b;
        float z=p.zoom;
        for(int slot=0;slot<Math.min(p.ships.size(),b.waveUnits);slot++){
            int j=b.padForShip(slot);
            float t=(p.clock-p.landedTime-slot*.16f)/FLIGHT;
            if(!b.started||t>=1)continue;
            t=Math.max(0,t);
            float angle=(1-j)*.32f,dx=(float)Math.cos(angle),dy=(float)Math.sin(angle);
            float run=130*t*t*t+9*t*t,x=p.sx(PAD+dx*run),y=p.sy(b.padY(j)+dy*run);
            float r=7.5f*z*(1+.45f*t),lift=z*(1.1f+12*t*t),alpha=Math.min(1,(1-t)*3.5f);
            lander(g,p,slot,x+lift,y+lift*1.3f,r,angle,fade(0x80000000,alpha*(1-.5f*t)));
            float glow=r*(.3f+.08f*(float)Math.sin(p.clock*47+j))*Math.min(1,.25f+t*3);
            for(int i=0;i<3;i++){
                float tail=r*(.94f*p.ships.get(slot).height()+i*.18f);
                effect(g,0,x-dx*tail,y-dy*tail,glow*(1-i*.24f),fade(i==0?0xffd8f6ff:0xcc58b8ff,alpha));
            }
            lander(g,p,slot,x,y,r,angle,fade(WHITE,alpha));
        }
    }
    static void smoke(Canvas g,float x,float y,float z,float tick){
        effect(g,0,x,y,2*z,0xcaff5e12);
        for(int j=0;j<5;j++){
            float t=((tick+j*16)%80)/80f;
            effect(g,1,x+t*2*z,y-t*5*z,(1+t)*2*z,((int)(235*(1-t))<<24)|0xffffff);
        }
    }
    static void garrisonRow(Canvas g,String name,int y,int count){
        int color=count>0?TEXT:MUTED;
        g.text(name,14,y,BODY,color);
        g.right(""+count,180,y,BODY,color);
    }
    static void margins(Canvas g,TacticalPanel p){
        Battle b=p.b;
        if(!p.railed())return;
        int k=b.world.biome();
        g.panel(0,65,194,503);g.panel(1006,65,194,503);
        if(b.world.station())g.industry(b.bases.get(0).site,0,8,75,178,89);
        else g.quad(8,75,178,89,0,k%4*384,608+k/4*192,384,192,WHITE);
        g.edge(8,75,178,89,EDGE);
        g.fill(9,142,176,21,0xbb000307);
        g.center(g.fit(p.session==null?b.world.name():p.session.old.getDisplayName(),170,BODY),97,144,BODY,TEXT);
        int total=b.defenders-personnel(b.loss[1]),militia=b.militia-b.militiaLost;
        if(total>0&&b.history.active()){
            g.fill(9,76,176,21,0xdd000307);
            g.center(g.fit(b.history.warning(),170,BODY),97,78,BODY,GOLD);
        }
        g.header(8,174,178,b.command.commander.title+" garrison");
        if(total==0){
            g.center("No defenders left",97,203,BODY,CYAN);
            g.center("Reserves depleted",97,226,BODY,MUTED);
        }else{
            garrisonRow(g,"Marines",196,total-militia);
            garrisonRow(g,"Militia",216,militia);
            g.fill(9,236,176,1,EDGE);
            g.text("Personnel",14,240,BODY,TEXT);
            g.right(""+total,180,239,HEADING,GOLD);
        }
        boolean friendly=p.extracting()||b.raid!=null&&total==0;
        int[] left=friendly?new int[MAX]:b.reserve[1].clone();
        for(Unit u:b.units)if(u!=null&&u.team==(friendly?0:1)&&u.hp>0)left[u.type]++;
        g.header(8,267,178,friendly?"Our units ashore":"Units remaining");
        for(int i=0;i<MAX;i++){
            int y=285+i*35,c=left[i]>0?TEXT:MUTED;
            if(i==0)g.core(MARINE,26,y+17,31,31,0,left[i]>0?WHITE:0x60ffffff);
            else g.quad(10,y+1,33,33,0,i*128,4096+1280,128,128,left[i]>0?WHITE:0x60ffffff);
            g.text(i==0&&!friendly&&militia>0?"Infantry":NAME[i],47,y+9,BODY,c);
            g.right(""+left[i],180,y+9,BODY,c);
            g.fill(8,y+34,178,1,fade(EDGE,.65f));
        }
        if(b.raid!=null){RaidUI.orders(g,p);return;}
        if(p.extracting()){
            g.header(8,474,178,"Withdrawal");
            g.center("Units are heading",97,498,BODY,TEXT);
            g.center("to the blue zone.",97,518,BODY,TEXT);
        }else if(!b.started){
            float odds=b.strength()/(float)Math.max(1,b.defense());
            g.header(8,474,178,"Force comparison");
            g.center(odds>1.6f?"Advantage":odds>.9f?"Evenly matched":odds>.5f?"Outnumbered":"Poor odds",
                97,498,BODY,odds>.9f?CYAN:RED);
            g.center("Includes all reserves",97,524,BODY,MUTED);
        }else{
            g.header(8,474,178,"Orders");
            g.center("Capture the HQ.",97,497,BODY,TEXT);
            g.center("Hold more sites to raise",97,517,BODY,TEXT);
            g.center("the deployment limit.",97,534,BODY,TEXT);
        }
        g.header(1014,75,178,"Objectives");
        int held=0;
        for(Base base:b.bases)if(base.owner==0)held++;
        g.center(held+" of "+b.bases.size()+" held",1103,96,BODY,MUTED);
        int row=p.row();
        for(int i=0;i<b.bases.size();i++){
            Base base=b.bases.get(i);
            int y=115+row*i,c=Overlay.color(base);
            boolean hover=g.over(1006,y,194,row);
            if(hover){
                g.fill(1014,y,178,row,fade(EDGE,.7f));g.hot=2000000+i;
                Overlay.hint(g,g.fit(base.site.name()+"     "+Overlay.control(base)+"     Integrity "+
                    Math.round(100f*base.hp/base.max)+"%",736,BODY));
            }
            int x=1018;
            String number=i==0?"HQ":""+(i+1);
            if(row>=34&&g.industry(base.site,i,1015,y+(row-24)/2,48,24)){
                g.edge(1015,y+(row-24)/2,48,24,hover?TEXT:EDGE);
                g.fill(1016,y+(row-24)/2+1,number.length()>1?23:13,14,0xd5000406);
                g.text(number,1018,y+(row-24)/2,BADGE,c);
                x=1068;
            }
            boolean busy=contested(base);
            int top=y+(row-(row>=39?34:16))/2;
            String name=x>1018||i==0?base.site.name():number+"  "+base.site.name();
            g.text(g.fit(name,1189-x,BODY),x,top,BODY,row>=39?TEXT:c);
            if(row>=39){
                String label=base.contested?"Contested":base.owner<0?"Neutral":base.owner==0?"Held":"Garrison";
                g.text(label,x,top+17,BODY,busy?GOLD:c);
                if(base.hp<=0)g.right("Ruins",1188,top+17,BODY,MUTED);
            }
            g.fill(1014,y+row-1,178,1,fade(EDGE,.65f));
            if(busy)Overlay.flag(g,base,x,y+row-4,1189-x,2);
        }
        g.center("Click to locate",1103,536,BODY,MUTED);
    }
    static boolean contested(Base base){return base.contested||Math.abs(base.capture)<1;}
}
