package dropamarine;

import java.io.File;
import javax.imageio.ImageIO;
import org.lwjgl.input.Keyboard;
import static dropamarine.Battle.*;
import static dropamarine.PanelTest.*;

/** Exercise the actual panel's input events and draw the controls at game scale. */
public class ReinforcementTest {
    /** Keep hotkeys readable at native font widths, including a full-size army. */
    static void controls(TacticalPanel p){
        class Labels extends Canvas {
            final StringBuilder labels=new StringBuilder();
            final java.util.List<float[]> rows=new java.util.ArrayList<>();
            void quad(float x,float y,float w,float h,float a,int u,int v,int sw,int sh,int c){}
            void text(String s,float x,float y,InterfaceFont.Style style,int color){
                if(s.isBlank())return;
                float right=x+width(s,style);
                assert x>=224&&right<=1188 : "Control outside the panel: "+s;
                for(float[] other:rows)assert Math.abs(other[0]-y)>=12||x>=other[2]-.1||right<=other[1]+.1 : "Overlapping control: "+s;
                rows.add(new float[]{y,x,right});
                labels.append(s);
            }
        }
        for(int height:new int[]{720,768,800,900,960,1080,1200,1440,1600,2160}){
            Labels g=new Labels();
            g.fontScale((height-64)/720f,32,32);
            if(p.planning){
                Overlay.planning(g,p);
                assert g.labels.indexOf("Drop troops [Enter]")>=0&&g.labels.indexOf("Back to fight [R]")>=0;
            }else{
                Overlay.command(g,p);
                assert g.labels.indexOf("Drop more troops [R]")>=0&&g.labels.indexOf(p.dropStatus())>=0;
            }
            assert g.labels.indexOf("..")<0 : "Clipped controls at "+height+"p: "+g.labels;
        }
    }
    static void snapshot(String root,PanelTest canvas,TacticalPanel p,String name)throws Exception{
        p.mx=p.my=0;
        controls(p);
        p.paint(canvas);
        ImageIO.write(canvas.screen,"png",new File(root,"build/reinforcements"+name+".png"));
    }
    static TacticalPanel start(TacticalPanel p){
        p.pos=frame();
        key(p,Keyboard.KEY_RETURN);
        assert p.b.started&&!p.planning&&p.paused;
        key(p,Keyboard.KEY_SPACE);
        for(int frame=0;frame<120;frame++)p.advance(1f/30);
        assert p.b.tick>0&&!p.paused;
        return p;
    }
    static void limits(World world){
        TacticalPanel p=start(new TacticalPanel(new Battle(world,100,0,11,Scenarios.ARMY[0]),null));
        assert p.dropStatus().contains("No marines")&&p.shortage(0).contains("marines");
        p=start(new TacticalPanel(new Battle(world,150,0,10,Scenarios.ARMY[0]),null));
        assert p.dropStatus().contains("food")&&p.shortage(0).contains("food");
        p=start(Scenarios.panel(0,0));
        p.b.active[1]=CAP-p.b.active[0];
        assert p.dropStatus().contains("cap")&&p.shortage(0).contains("cap");
    }
    public static void main(String[] args)throws Exception{
        PanelTest view=canvas(args);
        TacticalPanel p=start(Scenarios.panel(0,0));
        Battle b=p.b;
        Unit original=b.units[0];
        int before=b.active[0],men=b.landed,dp=b.used[0],guns=b.committed,tick=b.tick;
        assert b.capacity(0,0)>0&&p.dropStatus().startsWith((b.share-dp)+" DP free");
        snapshot(args[0],view,p,"");
        click(p,620,632);
        assert p.planning&&!p.ask;
        p.advance(.15f);
        assert b.tick==tick;
        key(p,Keyboard.KEY_1);
        key(p,Keyboard.KEY_3);
        assert p.cost(MEN)==0&&!p.done;
        click(p,270,630);click(p,600,630);
        snapshot(args[0],view,p,"-plan");
        key(p,Keyboard.KEY_RETURN);
        assert !p.planning&&p.paused&&p.selected()==2;
        assert b.units[0]==original&&!original.selected&&b.active[0]==before+2;
        assert b.landed==men+MEN[0]+MEN[2]&&b.committed==guns+GUNS[2];
        assert b.used[0]==dp+DP[0]+DP[2]&&b.eaten==(b.landed+9)/10;
        key(p,Keyboard.KEY_A);
        key(p,Keyboard.KEY_R);
        assert p.planning&&!p.attack;
        click(p,250,640);
        click(p,1040,704);
        assert !p.planning&&p.paused&&p.cost(MEN)==0&&b.active[0]==before+2;
        key(p,Keyboard.KEY_R);
        click(p,250,640);
        click(p,1040,612);
        assert !p.planning&&p.selected()==1&&b.active[0]==before+3;
        assert b.used[0]==dp+DP[0]*2+DP[2];

        TacticalPanel full=start(Scenarios.panel(3,0));
        assert full.b.capacity(0,0)==0&&full.dropStatus().startsWith("0 DP free");
        snapshot(args[0],view,full,"-blocked");
        click(full,620,632);
        assert full.planning&&!full.ask;
        controls(full);
        key(full,Keyboard.KEY_RETURN);
        assert full.planning&&full.notice.contains("Deployment points");
        click(full,1040,704);
        assert !full.planning&&!full.paused&&!full.ask;
        limits(b.world);

        TacticalPanel raid=start(new TacticalPanel(RaidBattleTest.field(false,100),null));
        key(raid,Keyboard.KEY_R);
        assert raid.planning;
        key(raid,Keyboard.KEY_R);
        assert !raid.planning;
        raid.extract();
        key(raid,Keyboard.KEY_R);
        click(raid,620,632);
        assert raid.extracting()&&!raid.planning;
        System.out.println("Reinforcement controls, limits, wave costs and extraction passed");
    }
}
