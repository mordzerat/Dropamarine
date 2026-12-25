package dropamarine;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import com.fs.starfarer.api.input.InputEventAPI;
import org.lwjgl.input.Keyboard;
import javax.imageio.ImageIO;
import static dropamarine.Battle.*;

public class PanelTest extends Canvas {
    BufferedImage atlas,port,forces,colony,decks,armor,blast,strider,colossus,torsos,props,yard,lander,screen=new BufferedImage(1200,720,BufferedImage.TYPE_INT_RGB);
    Graphics2D g=screen.createGraphics();
    final BufferedImage[] fonts=new BufferedImage[InterfaceFont.FACES.length],icons=new BufferedImage[FLEET];
    final java.util.Map<String,BufferedImage> industries=new java.util.HashMap<>();
    @Override boolean industry(Battle.Site site,int index,int x,int y,int w,int h){
        var icon=industries.get(site.id());
        return icon!=null&&g.drawImage(icon,x,y,w,h,null);
    }
    final java.util.Map<Long,BufferedImage> glyphs=new java.util.HashMap<>();
    public void quad(float x,float y,float w,float h,float a,int u,int v,int sw,int sh,int c){
        if(v>=InterfaceFont.ROW){
            int page=(v-InterfaceFont.ROW)/2048;
            int row=v%2048;
            long key=((long)c<<32)|(v<<12)|u;
            var glyph=glyphs.computeIfAbsent(key,k->{
                var img=new BufferedImage(sw,sh,BufferedImage.TYPE_INT_ARGB);
                Graphics2D cg=img.createGraphics();
                cg.drawImage(fonts[page],0,0,sw,sh,u,row,u+sw,row+sh,null);
                cg.setComposite(AlphaComposite.SrcIn);cg.setColor(new Color(c,true));cg.fillRect(0,0,sw,sh);cg.dispose();
                return img;
            });
            g.drawImage(glyph,Math.round(x),Math.round(y),Math.round(w),Math.round(h),null);
            return;
        }
        if(v<0){
            if(-v<icons.length&&icons[-v]!=null){
                g.setComposite(AlphaComposite.SrcOver.derive((c>>>24)/255f));
                g.drawImage(icons[-v],Math.round(x),Math.round(y),Math.round(w),Math.round(h),null);
                g.setComposite(AlphaComposite.SrcOver);
            }
            return;
        }
        AffineTransform old=g.getTransform();
        g.translate(x+w/2,y+h/2);if(a!=0)g.rotate(a);
        g.translate(-w/2,-h/2);
        if(sw==4||sw==24) {
            g.setColor(new Color(c,true));
            if(sw==4)g.fillRect(0,0,Math.round(w),Math.round(h));
            else{
                BufferedImage glyph=new BufferedImage(sw,sh,BufferedImage.TYPE_INT_ARGB);
                Graphics2D cg=glyph.createGraphics();
                cg.drawImage(atlas,0,0,sw,sh,u,v,u+sw,v+sh,null);
                cg.setComposite(AlphaComposite.SrcIn);cg.setColor(g.getColor());cg.fillRect(0,0,sw,sh);cg.dispose();
                g.drawImage(glyph,0,0,Math.round(w),Math.round(h),null);
            }
        }else{
            BufferedImage texture=v>=24576?lander:v>=22528?yard:v>=20480?props:v>=18432?torsos:v>=16384?colossus:v>=14336?strider:v>=12288?blast:v>=10240?armor:v>=8192?decks:v>=6144?colony:v>=4096?forces:v>=2048?port:atlas;
            v%=2048;
            int tw=Math.round(w),th=Math.round(h);
            if((c&0xffffff)==0xffffff){
                if(c!=WHITE)g.setComposite(AlphaComposite.SrcOver.derive((c>>>24)/255f));
                g.drawImage(texture,0,0,tw,th,u,v,u+sw,v+sh,null);
                if(c!=WHITE)g.setComposite(AlphaComposite.SrcOver);
            }else if(tw>0&&th>0){
                // Match the game's multiplicative sprite tint, including translucent ground detail.
                var patch=new BufferedImage(Math.min(sw,tw),Math.min(sh,th),BufferedImage.TYPE_INT_ARGB);
                var cg=patch.createGraphics();
                cg.drawImage(texture,0,0,patch.getWidth(),patch.getHeight(),u,v,u+sw,v+sh,null);cg.dispose();
                float[] scale={(c>>16&255)/255f,(c>>8&255)/255f,(c&255)/255f,(c>>>24)/255f};
                new java.awt.image.RescaleOp(scale,new float[4],null).filter(patch,patch);
                g.drawImage(patch,0,0,tw,th,null);
            }
        }
        g.setTransform(old);
    }
    static com.fs.starfarer.api.ui.PositionAPI frame(){
        return CampaignTest.mock(com.fs.starfarer.api.ui.PositionAPI.class,(n,a)->switch(n){
            case "getWidth" -> 1200f;
            case "getHeight" -> 720f;
            default -> 0f;
        });
    }
    static void send(TacticalPanel p,java.util.function.BiFunction<String,Object[],Object> values){
        boolean[] used={false};
        p.processInput(List.of(CampaignTest.mock(InputEventAPI.class,(n,a)->{
            if(n.equals("consume"))return used[0]=true;
            if(n.equals("isConsumed"))return used[0];
            Object value=values.apply(n,a);
            return value!=null?value:n.equals("getX")||n.equals("getY")||n.equals("getEventValue")?(Object)0:false;
        })));
        // An event left alone reaches the game's own dialog.
        assert used[0]||p.done;
    }
    static void key(TacticalPanel p,int code){
        for(String edge:new String[]{"isKeyDownEvent","isKeyUpEvent"})
            send(p,(n,a)->n.equals("isKeyboardEvent")||n.equals(edge)?true:n.equals("getEventValue")?code:null);
    }
    static void click(TacticalPanel p,int x,int y){
        for(String edge:new String[]{"isLMBDownEvent","isLMBUpEvent"}){
            if(edge.equals("isLMBUpEvent")&&!p.drag&&!p.mapDrag&&!p.grab)return;
            send(p,(n,a)->switch(n){
                case "getX" -> Math.round(p.pos.getX()+x*p.pos.getWidth()/1200f);
                case "getY" -> Math.round(p.pos.getY()+(720-y)*p.pos.getHeight()/720f);
                case "isMouseEvent" -> true;
                case "isMouseUpEvent" -> edge.equals("isLMBUpEvent");
                default -> n.equals(edge)?true:null;
            });
        }
    }
    static void scaled(){
        for(int[] screen:new int[][]{{1280,720},{1366,768},{1920,1080},{2560,1440}}){
            float scale=Math.min((screen[0]-64)/1200f,(screen[1]-64)/720f);
            TacticalPanel p=Scenarios.panel(0,0);
            p.pos=CampaignTest.mock(com.fs.starfarer.api.ui.PositionAPI.class,(name,args)->switch(name){
                case "getX" -> (screen[0]-1200*scale)*.5f;
                case "getY" -> (screen[1]-720*scale)*.5f;
                case "getWidth" -> 1200*scale;
                case "getHeight" -> 720*scale;
                default -> 0f;
            });
            click(p,1080,609);assert p.b.started&&!p.planning&&p.paused;
            click(p,930,30);assert p.paused;
            click(p,289,702);assert !p.paused;
            click(p,683,643);assert p.planning;
            click(p,595,640);assert p.manifest[2]==1;
            click(p,1084,703);assert !p.planning&&!p.paused&&p.manifest[2]==0;
            click(p,1110,115+p.row()*2+p.row()/2);assert p.gx==p.b.bases.get(2).x;
        }
    }
    static void checkNotice(TacticalPanel p,int x,int y,int hintTop){
        class Probe extends Canvas {
            float bottom;
            public void quad(float x,float y,float w,float h,float a,int u,int v,int sw,int sh,int c){
                if(h==28&&w==3)bottom=y+h;
            }
        }
        Probe probe=new Probe();
        probe.hx=p.mx=x;probe.hy=p.my=y;
        p.say("Order received");
        Overlay.hud(probe,p);
        assert probe.bottom>0&&probe.bottom<hintTop:"Notice obscured the tooltip";
    }
    static void location(){
        class Title extends Canvas {
            String title,subtitle;
            void quad(float x,float y,float w,float h,float a,int u,int v,int sw,int sh,int c){}
            void text(String s,float x,float y,InterfaceFont.Style style,int color){
                assert x+width(s,style)<200&&style.line>=13;
                if(y<25)title=s;else subtitle=s;
            }
        }
        Title g=new Title();
        Overlay.location(g,"Garnir",3);
        assert g.title.equals("Garnir")&&g.subtitle.equals("Size 3");
        Overlay.location(g,"A very long planetary designation",5);
        assert g.title.endsWith("..")&&g.subtitle.equals("Size 5");
    }
    static void input(){
        location();
        TacticalPanel armor=Scenarios.panel(0,0);armor.pos=frame();
        click(armor,1030,672);
        assert armor.legal()&&armor.manifest[0]>0&&armor.manifest[1]>0;
        assert armor.manifest[2]+armor.manifest[3]+armor.manifest[4]==0;
        click(armor,1030,640);
        assert armor.legal()&&armor.manifest[0]>0&&armor.manifest[2]>0;
        click(armor,1130,640);
        assert armor.legal()&&armor.manifest[0]+armor.manifest[1]==0;
        assert armor.manifest[2]>0&&armor.manifest[3]>0&&armor.manifest[4]>0;
        int crews=armor.cost(MEN),gear=armor.cost(GUNS),dp=armor.cost(DP);
        click(armor,1030,610);
        assert armor.b.started&&armor.armorSelected()&&armor.b.landed==crews&&armor.b.committed==gear;
        assert armor.b.used[0]==dp&&armor.b.eaten==(crews+9)/10;
        TacticalPanel light=Scenarios.panel(3,0);light.pos=frame();
        int original=light.manifest[0];
        click(light,1130,640);
        assert light.manifest[0]==original&&light.notice.contains("armaments");
        TacticalPanel p=Scenarios.panel(0,0);p.pos=frame();
        checkNotice(p,280,620,506);
        key(p,Keyboard.KEY_SPACE);assert !p.done&&p.planning&&!p.b.started;
        int marines=p.manifest[0];
        key(p,Keyboard.KEY_3);assert p.manifest[0]==marines&&p.manifest[2]==10;
        click(p,270,630);assert p.manifest[0]==marines+1;
        TacticalPanel quit=Scenarios.panel(0,0);quit.pos=frame();
        key(quit,Keyboard.KEY_C);assert quit.cost(MEN)==0;
        key(quit,Keyboard.KEY_N);assert quit.cost(MEN)>0&&quit.manifest[2]==0;
        key(quit,Keyboard.KEY_A);assert quit.manifest[0]==0&&quit.manifest[2]>0;
        key(quit,Keyboard.KEY_M);assert quit.manifest[0]>0&&quit.manifest[2]>0;
        key(quit,Keyboard.KEY_1);assert quit.done&&!quit.b.started;
        p.look(40,40,19);p.advance(2);
        assert Math.abs(p.zoom-19)<.01f&&!p.railed();
        send(p,(n,a)->n.equals("isKeyboardEvent")||n.equals("isKeyDownEvent")?true:n.equals("getEventValue")?Keyboard.KEY_RIGHT:null);
        float x=p.cx;p.advance(.1f);assert p.cx>x : "no panning while planning";
        key(p,Keyboard.KEY_RIGHT);x=p.cx;p.advance(.1f);assert p.cx==x;
        click(p,TacticalPanel.TABS+10,TacticalPanel.TOP+12);p.advance(2);assert p.railed();
        key(p,Keyboard.KEY_RETURN);
        assert p.b.started&&p.paused&&!p.planning&&!p.done;
        key(p,Keyboard.KEY_G);
        assert p.b.command.advancing(p.b.units[0]);
        key(p,Keyboard.KEY_H);
        assert !p.b.command.advancing(p.b.units[0]);
        click(p,405,635);
        checkNotice(p,405,635,539);
        assert p.b.command.advancing(p.b.units[0]);
        Base hq=p.b.bases.get(0);
        p.order(hq.x,hq.y,-1,false,false);
        assert !p.b.command.advancing(p.b.units[0]);
        assert p.b.units[0].garrison==p.b.building(p.b.slot(hq.x,hq.y));
        key(p,Keyboard.KEY_SPACE);assert !p.paused&&!p.done;
        key(p,Keyboard.KEY_A);assert p.attack;
        key(p,Keyboard.KEY_ESCAPE);assert !p.attack&&!p.ask;
        key(p,Keyboard.KEY_R);assert p.planning;
        key(p,Keyboard.KEY_ESCAPE);assert !p.planning&&!p.ask;
        for(Unit u:p.b.units)if(u!=null)u.selected=false;
        key(p,Keyboard.KEY_A);assert !p.attack : "attack mode without troops";
        key(p,Keyboard.KEY_ESCAPE);assert p.ask;
        key(p,Keyboard.KEY_SPACE);assert p.ask&&!p.done&&p.b.state==RUNNING;
        key(p,Keyboard.KEY_ESCAPE);assert !p.ask;
        p.only(2);int tanks=p.selected();assert tanks>0;
        p.key(Keyboard.KEY_3,true);p.only(0);assert p.selected()!=tanks;
        p.key(Keyboard.KEY_3,false);assert p.selected()==tanks;
        Base site=p.b.bases.get(1);
        site.owner=0;site.capture=-1;p.watch();
        assert p.feed.getLast().text().contains("secured")&&p.pings.size()==1;
        site.capture=0;p.clock+=20;p.watch();
        assert p.feed.getLast().text().contains("under attack");
        int lines=p.feed.size();p.watch();assert p.feed.size()==lines : "repeated alert";
        p.b.state=LOST;p.ended();
        click(p,600,570);key(p,Keyboard.KEY_RETURN);
        assert !p.done&&p.b.state==LOST : "report dismissed by a battle click";
        p.advance(1);click(p,600,570);assert p.done;
        for(int i=0;i<4;i++){
            p=Scenarios.panel(i,0);
            p.change(4,500);
            assert p.legal()&&p.noticeTime>0&&!p.notice.isEmpty();
            p.autofill();
            assert p.legal()&&p.cost(DP)>=p.b.share-1 : p.cost(DP);
        }
    }
    static PanelTest canvas(String[] args)throws Exception{
        var core=java.nio.file.Path.of(System.getProperty("dropamarine.core",
            "C:/Program Files (x86)/Fractal Softworks/Starsector/starsector-core"));
        InterfaceFont.load(path->java.nio.file.Files.readString(core.resolve(path)));
        PanelTest view=new PanelTest();
        for(int i=0;i<view.fonts.length;i++)
            view.fonts[i]=ImageIO.read(core.resolve(InterfaceFont.faces[i].image).toFile());
        view.icons[MARINE]=ImageIO.read(core.resolve("graphics/icons/cargo/marine.png").toFile());
        view.icons[SQUAD]=ImageIO.read(core.resolve("graphics/icons/reports/marines24.png").toFile());
        view.icons[ARMS]=ImageIO.read(core.resolve("graphics/icons/cargo/heavyweapons.png").toFile());
        view.icons[FOOD]=ImageIO.read(core.resolve("graphics/icons/cargo/food.png").toFile());
        for(String name:List.of("population","ground_defenses","spaceport","heavy_industry","military_base","mining"))
            view.industries.put(name.replace("_",""),ImageIO.read(core.resolve("graphics/icons/industry/"+name+".png").toFile()));
        var yards=core.getParent().resolve("mods/Industrial.Evolution/graphics/industry/scrapyards.png");
        if(java.nio.file.Files.isRegularFile(yards))view.industries.put("IndEvo_ScrapYard",ImageIO.read(yards.toFile()));
        view.g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        view.blast=ImageIO.read(new File(args[0],"graphics/dropamarine/blast.png"));
        view.props=ImageIO.read(new File(args[0],"graphics/dropamarine/props.png"));
        view.yard=ImageIO.read(new File(args[0],"graphics/dropamarine/yard.png"));
        view.lander=ImageIO.read(new File(args[0],"graphics/dropamarine/lander.png"));
        view.strider=ImageIO.read(new File(args[0],"graphics/dropamarine/strider.png"));
        view.colossus=ImageIO.read(new File(args[0],"graphics/dropamarine/colossus.png"));
        view.torsos=ImageIO.read(new File(args[0],"graphics/dropamarine/torsos.png"));
        view.armor=ImageIO.read(new File(args[0],"graphics/dropamarine/armor.png"));
        view.decks=ImageIO.read(new File(args[0],"graphics/dropamarine/decks.png"));
        view.colony=ImageIO.read(new File(args[0],"graphics/dropamarine/colony.png"));
        view.forces=ImageIO.read(new File(args[0],"graphics/dropamarine/forces.png"));
        view.port=ImageIO.read(new File(args[0],"graphics/dropamarine/port.png"));
        view.atlas=ImageIO.read(new File(args[0],"graphics/dropamarine/atlas.png"));
        return view;
    }
    static void extraction(String root,PanelTest view)throws Exception{
        TacticalPanel p=Scenarios.securedRaid();p.pos=frame();
        Battle b=p.b;Withdrawal r=b.withdrawal;
        assert b.active[1]==0&&r.recovered==0&&b.landed==111;
        p.paint(view);
        ImageIO.write(view.screen,"png",new File(root,"build/raid-secured.png"));
        int tick=b.tick,dp=b.used[0],selected=p.selected();
        click(p,1083,644);assert p.ask;
        p.advance(.25f);p.paint(view);
        ImageIO.write(view.screen,"png",new File(root,"build/raid-confirm.png"));
        assert b.tick==tick&&dp==b.used[0]&&selected==p.selected()&&!r.active;
        key(p,Keyboard.KEY_2);assert !p.ask&&!p.paused;
        key(p,Keyboard.KEY_X);assert p.ask;
        click(p,300,687);assert !p.ask;
        key(p,Keyboard.KEY_X);key(p,Keyboard.KEY_RETURN);
        assert b.state==RUNNING&&r.active&&r.recovered==0&&b.tick==tick;
        key(p,Keyboard.KEY_RETURN);key(p,Keyboard.KEY_ESCAPE);
        assert b.state==RUNNING&&!p.ask&&!p.done;
        for(int i=0;i<600&&r.recovered==0;i++)p.advance(.1f);
        p.paint(view);
        ImageIO.write(view.screen,"png",new File(root,"build/raid-evac.png"));
        while(b.state==RUNNING&&b.tick<=tick+p.pickupWindow)p.advance(.1f);
        assert b.state==WON&&r.recovered==99&&r.stranded==0&&b.tick>tick:r.recovered;
        assert b.active[0]==0&&b.used[0]==0&&r.left(b)==0&&personnel(b.loss[0])==12;
        key(p,Keyboard.KEY_RETURN);assert !p.done;
        p.advance(1);p.paint(view);
        ImageIO.write(view.screen,"png",new File(root,"build/raid-results.png"));
        key(p,Keyboard.KEY_1);assert p.done;

        Battle hostile=RaidBattleTest.field(false,30);
        TacticalPanel q=new TacticalPanel(hostile,null);q.pos=frame();
        q.manifest[0]=5;q.deploy();
        Unit rear=hostile.units[1];
        MotionTest.place(rear,45.5f,45.5f,0);
        var port=hostile.bases.get(1);
        port.owner=0;port.capture=-1;hostile.raid.check(1,port);
        hostile.raid.add(0,"Fuel");
        key(q,Keyboard.KEY_X);assert q.ask&&hostile.active[1]>0;
        q.paint(view);
        ImageIO.write(view.screen,"png",new File(root,"build/raid-under-fire.png"));
        key(q,Keyboard.KEY_1);assert q.extracting()&&q.pickupWindow==hostile.withdrawal.remaining;
        key(q,Keyboard.KEY_RETURN);assert hostile.state==RUNNING;
        click(q,288,702);assert q.paused;
        click(q,400,702);assert q.fast;
        click(q,503,702);assert q.roofMode==1;
        click(q,605,702);assert q.survey;
        click(q,990,690);assert q.gx==rear.x&&q.gy==rear.y;
        click(q,735,702);assert q.gz==q.fit();
        for(Unit u:hostile.units)if(u!=null&&u.team==1)hostile.hit(u,5000);
        click(q,990,690);assert hostile.state==RUNNING&&q.paused;
        key(q,Keyboard.KEY_SPACE);
        for(int i=0;i<800&&hostile.state==RUNNING;i++)q.advance(.1f);
        assert hostile.state==WON&&hostile.withdrawal.recovered==5;
        Battle many=RaidBattleTest.field(false,30);
        for(int i=0;i<8;i++)many.raid.add(i%3,"Cargo "+i);
        TacticalPanel pages=new TacticalPanel(many,null);pages.pos=frame();
        click(pages,1130,485);assert pages.raidPage==1;
        click(pages,1110,138);assert pages.gx==many.bases.get(many.raid.site(5)).x;
    }
    public static void main(String[] args)throws Exception{
        PanelTest view=canvas(args);
        input();scaled();extraction(args[0],view);
        TacticalPanel preview=Scenarios.panel(0,0);
        preview.mx=0;preview.my=0;
        assert !preview.interiors();
        preview.changeRoofs();assert preview.interiors();
        preview.changeRoofs();assert !preview.interiors();
        preview.changeRoofs();preview.zoom=42;assert preview.interiors();
        preview.zoom=preview.fit();preview.noticeTime=0;
        preview.paint(view);
        ImageIO.write(view.screen,"png",new File(args[0],"build/deployment.png"));
        Battle mission=Scenarios.battle(0,0);
        mission.raid=new Raid(mission.bases.size(),false);
        mission.raid.add(1,"Recover the shipment");
        mission.raid.add(2,"Heavy armaments");
        TacticalPanel raid=new TacticalPanel(mission,null);
        raid.paint(view);
        ImageIO.write(view.screen,"png",new File(args[0],"build/raid.png"));
        raid.pos=frame();key(raid,Keyboard.KEY_T);assert raid.survey;
        raid.mx=475;raid.my=320;
        raid.paint(view);
        ImageIO.write(view.screen,"png",new File(args[0],"build/terrain.png"));
        key(raid,Keyboard.KEY_T);assert !raid.survey;
        raid.deploy();
        raid.extract();
        raid.paint(view);
        ImageIO.write(view.screen,"png",new File(args[0],"build/evac.png"));
        Battle b=BattleTest.make(5,21,1000);
        TacticalPanel p=new TacticalPanel(b,null);
        p.change(0,250);p.deploy();
        assert p.selected()==350;
        p.mx=850;p.my=312;p.order(false,true);
        p.advance(.1f);assert b.tick==0;
        p.paused=false;p.fast=true;
        for(int i=0;i<120;i++)p.advance(1f/60);
        assert b.tick>=179 && b.tick<=181 : b.tick;
        p.paint(view);
        ImageIO.write(view.screen,"png",new File(args[0],"build/battle.png"));
        p.hold();
        for(Unit u:b.units)if(u!=null&&u.selected)assert u.order==HOLD;
        p.mx=1100;p.my=20;p.click(false,false,false);
        assert !p.ask;
        p.my=640;p.click(false,false,false);
        assert p.ask;p.paint(view);
        ImageIO.write(view.screen,"png",new File(args[0],"build/withdraw.png"));
        p.mx=350;p.my=655;p.click(false,false,false);
        assert b.state==RUNNING&&p.extracting()&&p.selected()==0;
        p.pos=frame();key(p,Keyboard.KEY_R);key(p,Keyboard.KEY_H);key(p,Keyboard.KEY_ESCAPE);
        assert !p.planning&&!p.ask&&p.selected()==0;
        for(int n=0;n<900&&b.state==RUNNING;n++)p.advance(.1f);
        assert b.state==RETREAT&&b.withdrawal.recovered+personnel(b.loss[0])==b.landed;
        p.advance(2);p.paint(view);
        p.mx=550;p.my=575;p.click(false,false,false);
        assert p.done&&p.b.state==RETREAT;
        System.out.println("Panel input, deployment, commands, alerts, pause, 3x and retreat passed.");
    }
}
