package dropamarine;

import com.fs.starfarer.api.*;
import com.fs.starfarer.api.graphics.SpriteAPI;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.util.Arrays;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.Pbuffer;
import org.lwjgl.opengl.PixelFormat;
import static org.lwjgl.opengl.GL11.*;
import static dropamarine.Battle.*;

/** Optional offscreen benchmark. Requires the game's LWJGL 2 natives and a hardware OpenGL context. */
public class RenderTest {
    public static void main(String[] args)throws Exception{
        boolean ui=args.length>1&&args[1].equals("ui");
        Pbuffer surface=new Pbuffer(ui?1920:1200,ui?1080:720,new PixelFormat(),null);
        try{
            surface.makeCurrent();
            System.out.println("Renderer: "+glGetString(GL_RENDERER));
            glViewport(0,0,1200,720);
            glMatrixMode(GL_PROJECTION);glLoadIdentity();glOrtho(0,1200,0,720,-1,1);
            glMatrixMode(GL_MODELVIEW);glLoadIdentity();
            ByteBuffer bytes=BufferUtils.createByteBuffer(2048*2048*4);
            ClassLoader cl=RenderTest.class.getClassLoader();
            var sprites=new java.util.HashMap<String,SpriteAPI>();
            String[] assets={"graphics/dropamarine/atlas.png","graphics/dropamarine/port.png","graphics/icons/cargo/marine.png","graphics/icons/reports/marines24.png","graphics/icons/cargo/heavyweapons.png","graphics/dropamarine/forces.png","graphics/dropamarine/colony.png","graphics/dropamarine/decks.png","graphics/dropamarine/armor.png","graphics/dropamarine/blast.png","graphics/dropamarine/strider.png","graphics/dropamarine/colossus.png","graphics/dropamarine/torsos.png","graphics/dropamarine/props.png","graphics/dropamarine/yard.png","graphics/dropamarine/lander.png"};
            var images=new org.json.JSONObject(java.nio.file.Files.readString(java.nio.file.Path.of("data/config/settings.json")))
                .getJSONObject("graphics").getJSONObject("dropamarine");
            assets=Arrays.copyOf(assets,Canvas.FLEET);
            assets[Canvas.FOOD]="graphics/icons/cargo/food.png";
            for(int i=0;i<InterfaceFont.FACES.length;i++)
                assets[Canvas.FONT+i]=images.getString(Canvas.TEXTURES[Canvas.FONT+i]);
            for(int i=0;i<assets.length;i++){
            String name=Canvas.TEXTURES[i];
            bytes.clear();
            int id=glGenTextures();glBindTexture(GL_TEXTURE_2D,id);
            BufferedImage atlas=ImageIO.read(new File(assets[i].startsWith("graphics/dropamarine/")?".":args[0],assets[i]));
            int width=atlas.getWidth(),height=atlas.getHeight();
            for(int y=height-1;y>=0;y--)for(int x=0;x<width;x++){
                int c=atlas.getRGB(x,y);
                bytes.put((byte)(c>>16)).put((byte)(c>>8)).put((byte)c).put((byte)(c>>24));
            }
            bytes.flip();
            glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA,width,height,0,GL_RGBA,GL_UNSIGNED_BYTE,bytes);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
            SpriteAPI sprite=(SpriteAPI)Proxy.newProxyInstance(cl,new Class[]{SpriteAPI.class},(p,m,a)->{
                if(m.getName().startsWith("getTexture"))return 1f;
                glBindTexture(GL_TEXTURE_2D,id);return null;
            });
            sprites.put(name,sprite);
            }
            Global.setSettings((SettingsAPI)Proxy.newProxyInstance(cl,new Class[]{SettingsAPI.class},(p,m,a)->switch(m.getName()){
                case "getScreenScaleMult" -> 1f;
                case "loadText" -> java.nio.file.Files.readString(java.nio.file.Path.of(args[0],(String)a[0]));
                default -> sprites.get(a[1]);
            }));
            if(ui){
                TacticalPanel live=Scenarios.panel(0,0);
                live.deploy();live.paused=false;live.advanceOrder();
                for(int t=0;t<900&&live.b.state==RUNNING;t++)live.b.step();
                live.zoom=live.fit();live.camera();live.noticeTime=0;live.bannerTime=-99;
                TacticalPanel pickup=Scenarios.securedRaid();pickup.leave();
                for(int[] dims:new int[][]{{1280,720},{1920,1080}}){
                    int w=dims[0],h=dims[1];
                    float scale=Math.min((w-64)/1200f,(h-64)/720f);
                    glViewport(0,0,w,h);
                    glMatrixMode(GL_PROJECTION);glLoadIdentity();glOrtho(0,w,0,h,-1,1);
                    glMatrixMode(GL_MODELVIEW);glLoadIdentity();
                    glClear(GL_COLOR_BUFFER_BIT);
                    live.batch.draw(live,(w-1200*scale)/2,(h+720*scale)/2,scale,1);
                    assert glGetError()==GL_NO_ERROR;
                    capture(bytes,"hud-"+h,w,h);
                    pickup.batch.draw(pickup,(w-1200*scale)/2,(h+720*scale)/2,scale,1);
                    assert glGetError()==GL_NO_ERROR;
                    capture(bytes,"raid-pickup-"+h,w,h);
                    live.reinforce();
                    live.change(2,2);
                    live.mx=580;live.my=641;
                    live.batch.draw(live,(w-1200*scale)/2,(h+720*scale)/2,scale,1);
                    assert glGetError()==GL_NO_ERROR;
                    capture(bytes,"font-planner-"+h,w,h);
                    live.mx=live.my=0;
                    live.backToFight();
                }
                return;
            }
            InteriorTest.Raid raid=new InteriorTest.Raid();
            for(int tick=1;tick<=600;tick++){
                raid.tick();
                if(tick==95||tick==600){
                    raid.panel.batch.draw(raid.panel,0,720,1,1);
                    capture(bytes,tick==95?"entry":"garrison");
                }
            }
            if(args.length>1&&args[1].equals("tactics")){
                TacticalPanel live=Scenarios.panel(0,0);
                live.deploy();live.advanceOrder();
                for(int t=0;t<900&&live.b.state==RUNNING;t++)live.b.step();
                live.zoom=live.fit();live.camera();
                live.batch.draw(live,0,720,1,1);capture(bytes,"strategy");
                assert glGetError()==GL_NO_ERROR;
                return;
            }
            Battle sim=BattleTest.make(6,11,3000);
            sim.deploy(0,0,sim.share);sim.reinforce();
            TacticalPanel panel=new TacticalPanel(sim,null);
            panel.fast=true;panel.planning=false;
            for(Unit u:sim.units){
                u.x=sim.w/2f+(u.team==0?-1:1)*(1+u.id%5);
                int q=sim.nearest(sim.cell(u.x,u.y),false);
                u.x=q%sim.w+.5f;u.y=q/sim.w+.5f;
                u.selected=u.team==0;
                u.hp=100000;
            }
            long[] samples=new long[600];
            for(int i=-120;i<samples.length;i++){
                long start=System.nanoTime();
                panel.advance(1f/60);
                panel.batch.draw(panel,0,720,1,1);
                glFinish();
                if(i>=0)samples[i]=System.nanoTime()-start;
                assert glGetError()==GL_NO_ERROR;
                assert sim.count()==CAP && sim.state==RUNNING;
            }
            Arrays.sort(samples);
            System.out.printf("3x, 1000 units, %d shots, simulation+draw ms/frame mean %.2f p95 %.2f p99 %.2f max %.2f%n",
                sim.shots,Arrays.stream(samples).average().getAsDouble()/1e6,samples[570]/1e6,samples[594]/1e6,samples[599]/1e6);
            capture(bytes,"gl");
            demolition(bytes);reel(bytes);arsenal(bytes);sounds(args[0]);
            TacticalPanel live=Scenarios.panel(0,0);
            live.batch.draw(live,0,720,1,1);capture(bytes,"deployment");
            TacticalPanel scale=Scenarios.panel(0,0);
            Arrays.fill(scale.manifest,0);
            for(int i=0;i<MAX;i++)scale.change(i,1);
            scale.deploy();scale.zoom=62;scale.cx=600/62f;scale.cy=40;
            float[] row={2,3,5.5f,9,13};
            for(Unit u:scale.b.units)if(u!=null&&u.team==0){
                u.x=u.px=row[u.type];u.y=u.py=40;
                u.selected=false;
            }
            scale.noticeTime=0;
            scale.batch.draw(scale,0,720,1,1);capture(bytes,"lineup");
            live.cx=live.b.bases.get(1).x;live.cy=live.b.bases.get(1).y;live.zoom=20;live.camera();
            live.batch.draw(live,0,720,1,1);capture(bytes,"port");
            Base port=live.b.bases.get(1);
            int free=0;
            for(int y=port.y-port.deep;y<port.y+port.deep;y++)for(int x=port.x-port.wide;x<port.x+port.wide;x++)if(live.b.wide[live.b.slot(x,y)])free++;
            // Hull length by width, with room to walk round each tank.
            int parking=(int)(free/((2*RADIUS[2]+.8f)*(1.44f*RADIUS[2]+.8f)));
            System.out.println("Spaceport holds "+parking+" parked tanks");
            assert parking>=60&&2*RADIUS[0]<.2f*2*RADIUS[2];
            live.advance(.05f);
            System.out.printf("Red Mesa: %d civilian blocks, %d sites%n",live.theater.district.blocks.size(),live.b.bases.size());
            assert live.b.tick==0 && live.theater.district.time>0 && live.theater.district.blocks.size()>=24;
            live.cx=live.b.bases.get(0).x;live.cy=live.b.bases.get(0).y;live.zoom=17;live.camera();
            live.batch.draw(live,0,720,1,1);capture(bytes,"city");
            live.mx=(int)live.sx(live.b.bases.get(0).x);live.my=316;live.batch.draw(live,0,720,1,1);capture(bytes,"inspect");live.mx=live.my=0;
            live.zoom=41;live.camera();
            live.batch.draw(live,0,720,1,1);capture(bytes,"lobby");
            live.cx=live.b.bases.get(4).x;live.cy=live.b.bases.get(4).y;live.camera();
            live.batch.draw(live,0,720,1,1);capture(bytes,"foundry");
            live=Scenarios.panel(2,0);live.batch.draw(live,0,720,1,1);capture(bytes,"works");
            live=Scenarios.panel(3,0);live.batch.draw(live,0,720,1,1);capture(bytes,"forest");
            live=Scenarios.panel(0,0);live.deploy();live.mx=(int)live.sx(live.b.w-6);live.my=316;live.order(false,true);
            live.advance(.5f);live.batch.draw(live,0,720,1,1);capture(bytes,"landing");
            live.paused=false;live.fast=false;
            for(int i=0;i<1800&&live.b.state==RUNNING;i++){
                live.advance(1f/60);
                if(i%10!=0||live.b.shots<150)continue;
                Unit focus=null;
                for(Unit u:live.b.units)if(u!=null&&u.hp>0&&u.team==0&&u.type==2&&u.flash>0){focus=u;break;}
                if(focus==null)continue;
                live.cx=(focus.x+focus.tx)*.5f;live.cy=(focus.y+focus.ty)*.5f;live.zoom=38;live.camera();
                live.batch.draw(live,0,720,1,1);capture(bytes,"frontline");
                System.out.println("Captured mixed battle at tick "+live.b.tick);
                live.zoom=live.fit();live.camera();live.key(org.lwjgl.input.Keyboard.KEY_1,true);
                live.log("Spaceport secured",Canvas.CYAN);live.log("Mining under attack",Canvas.GOLD);
                live.ping(live.b.bases.get(1).x,live.b.bases.get(1).y,Canvas.CYAN);
                live.paused=true;live.advance(.2f);live.batch.draw(live,0,720,1,1);capture(bytes,"overview");
                live.planning=true;live.mx=560;live.my=640;live.change(4,50);
                live.batch.draw(live,0,720,1,1);capture(bytes,"manifest");
                live.planning=false;live.ask=true;live.batch.draw(live,0,720,1,1);capture(bytes,"withdraw");
                live.ask=false;live.b.state=WON;live.ended();live.advance(3);
                live.batch.draw(live,0,720,1,1);capture(bytes,"report");
                return;
            }
            throw new AssertionError("No armored engagement");
        }finally{surface.destroy();}
    }
    static void demolition(ByteBuffer bytes)throws Exception{
        TacticalPanel p=Scenarios.panel(1,0);
        Arrays.fill(p.manifest,0);p.change(2,1);p.deploy();p.paused=false;p.noticeTime=0;
        Battle b=p.b;
        Unit tank=Arrays.stream(b.units).filter(u->u!=null&&u.team==0).findFirst().orElseThrow();
        District.Block lot=p.theater.district.blocks.stream().filter(a->{
            if(a.x()<ZONE+16)return false;
            for(int i=13;i>a.radius()+1;i--)if(!b.wide[b.slot(a.x()-i,a.y())])return false;
            return true;
        }).min(java.util.Comparator.comparingInt(District.Block::x)).orElseThrow();
        int x=lot.x(),y=lot.y(),dest=b.slot(x,y);
        tank.x=tank.px=x-11.5f;tank.y=tank.py=y+.5f;
        p.zoom=38;p.cx=x-4;p.cy=y;p.camera();
        Scenery scene=b.scenery;
        tank.hp=1000000;b.morale[0]=b.morale[1]=1000000;
        java.util.Random r=new java.util.Random(33);
        // Earlier shell strikes on the approach should still be visible after the breach.
        scene.impact(x-13,y-3);scene.impact(x-10,y+4);scene.impact(x-15,y+2);
        scene.sweep(x-9,y+.5f,5);
        int previous=scene.pit;
        scene.add(x-6.5f,y+.5f,.73f,0,r);
        Scenery.Prop car=scene.props.get(scene.props.size()-1);
        scene.add(x-7.5f,y+1.1f,0,1,r);
        Scenery.Prop tree=scene.props.get(scene.props.size()-1);
        p.mx=(int)p.sx(x+.5f);p.my=(int)p.sy(y+.5f);p.order(false,true);p.noticeTime=0;
        for(int i=0;i<14*42&&b.blocks[dest]!=0;i++)b.step();
        if(!b.wide[dest]||scene.pit<previous+4||scene.ruins.isEmpty()||scene.district.blocks.contains(lot))
            throw new AssertionError("Demolition or route clearance failed: wide "+b.wide[dest]+", block "+b.blocks[dest]+", hits "+(scene.pit-previous)+", rounds "+tank.rounds+", order "+tank.order+", hp "+tank.hp+", at "+tank.x+" of "+x);
        tank.assign(dest,MOVE,-1,false);
        for(int i=0;i<90&&car.down<0;i++)b.step();
        if(car.down<0||tree.down<0)throw new AssertionError("Missing crush damage");
        for(int i=0;i<7;i++)b.step();
        p.batch.draw(p,0,720,1,1);capture(bytes,"explosion");
        for(int i=0;i<200;i++)b.step();
        if(b.cell(tank.x,tank.y)!=dest||scene.track==0||car.down<0)throw new AssertionError("Rubble traversal");
        p.batch.draw(p,0,720,1,1);capture(bytes,"wreckage");
        System.out.println("Demolition, tank traversal, fallen tree, tracks and car wreck passed.");
    }
    /** Contact sheet: each unit turns about, walks and engages. One row per type, five frames per second. */
    static void reel(ByteBuffer bytes)throws Exception{
        int cols=14,size=150;
        BufferedImage sheet=new BufferedImage(cols*size,MAX*size,BufferedImage.TYPE_INT_RGB);
        for(int type=0;type<MAX;type++){
            TacticalPanel p=new TacticalPanel(MotionTest.field(),null);
            Battle b=p.b;
            b.deploy(0,type,1);b.deploy(1,0,1);
            Unit u=b.units[0],foe=b.units[1];
            MotionTest.place(u,40.5f,30.5f,(float)Math.PI);MotionTest.place(foe,47,30.5f+b.units[0].arm.range,0);
            u.assign(b.slot(60,24),ATTACK_MOVE,-1,false);
            foe.hp=100000;b.morale[0]=b.morale[1]=100000;
            p.planning=false;p.paused=false;b.tick=1;
            for(int i=0;i<cols;i++){
                for(int k=0;k<12;k++){p.advance(1f/60);foe.delay=9999;b.state=RUNNING;}
                float t=Math.min(1,p.elapsed*HZ);
                p.zoom=type<2?44:26;p.cx=TacticalPanel.mix(u.px,u.x,t);p.cy=TacticalPanel.mix(u.py,u.y,t);
                p.noticeTime=0;p.batch.draw(p,0,720,1,1);
                bytes.clear();glReadPixels(600-size/2,Math.round(720-p.sy(p.cy))-size/2,size,size,GL_RGBA,GL_UNSIGNED_BYTE,bytes);
                for(int y=size-1;y>=0;y--)for(int x=0;x<size;x++){
                    int r=bytes.get()&255,g=bytes.get()&255,a=bytes.get()&255;bytes.get();
                    sheet.setRGB(i*size+x,type*size+y,r<<16|g<<8|a);
                }
            }
        }
        ImageIO.write(sheet,"png",new File("build/motion.png"));
    }
    /** Contact sheet: every weapon firing at a tank, or at a trooper when it is made for that. Four moments each. */
    static void arsenal(ByteBuffer bytes)throws Exception{
        int cols=4,wide=420,high=150,rows=Weapon.ALL.length;
        BufferedImage sheet=new BufferedImage(cols*wide,rows*high,BufferedImage.TYPE_INT_RGB);
        for(Weapon w:Weapon.ALL){
            Battle b=WeaponTest.duel(w,w.soft>=w.hard?0:2,Math.min(w.range-1,9));
            TacticalPanel p=new TacticalPanel(b,null);
            Unit u=b.units[0],v=b.units[1];
            p.planning=false;p.paused=false;b.tick=1;
            for(int i=0;i<200&&u.rounds==0;i++){v.delay=v.delay2=9999;b.state=RUNNING;p.advance(1f/60);}
            for(int i=0;i<cols;i++){
                for(int k=0;k<(i==0?2:5);k++){v.delay=v.delay2=9999;b.state=RUNNING;p.advance(1f/60);}
                p.zoom=Math.min(40,330/(v.x-u.x));p.cx=(u.x+v.x)/2;p.cy=30.5f;
                p.noticeTime=0;p.batch.draw(p,0,720,1,1);
                bytes.clear();glReadPixels(600-wide/2,Math.round(720-p.sy(p.cy))-high/2,wide,high,GL_RGBA,GL_UNSIGNED_BYTE,bytes);
                for(int y=high-1;y>=0;y--)for(int x=0;x<wide;x++){
                    int r=bytes.get()&255,g=bytes.get()&255,a=bytes.get()&255;bytes.get();
                    sheet.setRGB(i*wide+x,w.id*high+y,r<<16|g<<8|a);
                }
            }
        }
        ImageIO.write(sheet,"png",new File("build/arsenal.png"));
    }
    /** Every sound the battle asks for exists, either in the game or in this mod. */
    static void sounds(String core)throws Exception{
        String game=java.nio.file.Files.readString(java.nio.file.Path.of(core,"data/config/sounds.json"));
        String mine=java.nio.file.Files.readString(java.nio.file.Path.of("data/config/sounds.json"));
        for(Weapon w:Weapon.ALL)if(w.sound!=null)assert game.contains("\""+w.sound+"\":"):w.sound;
        assert game.contains("\"high_intensity_laser_loop\":");
        for(String s:TacticalPanel.EFFECTS)assert mine.contains("\""+s+"\":"):s;
        assert mine.contains("\"dropamarine_flame\":")&&mine.contains("\"dropamarine_liftoff\":");
        var files=java.util.regex.Pattern.compile("\"file\":\"([^\"]+)\"").matcher(mine);
        int n=0;
        while(files.find()){n++;assert new File(files.group(1)).length()>10000:files.group(1);}
        assert n==12:n;
    }
    static void capture(ByteBuffer bytes,String name)throws Exception{
        capture(bytes,name,1200,720);
    }
    static void capture(ByteBuffer bytes,String name,int width,int height)throws Exception{
            bytes.clear();glReadPixels(0,0,width,height,GL_RGBA,GL_UNSIGNED_BYTE,bytes);
            BufferedImage image=new BufferedImage(width,height,BufferedImage.TYPE_INT_RGB);
            for(int y=height-1;y>=0;y--)for(int x=0;x<width;x++){
                int r=bytes.get()&255,g=bytes.get()&255,b=bytes.get()&255;bytes.get();
                image.setRGB(x,y,r<<16|g<<8|b);
            }
            ImageIO.write(image,"png",new File("build/"+name+".png"));
    }
}
