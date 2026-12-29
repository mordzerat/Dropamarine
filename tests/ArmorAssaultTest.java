package dropamarine;

import org.lwjgl.input.Keyboard;
import static dropamarine.Battle.*;
import static dropamarine.MotionTest.*;

public class ArmorAssaultTest {
    private static Command.Squad order(Battle b,Unit... hulls){
        Command.Squad s=new Command.Squad(hulls[0],1);
        s.site=new Base(new Site("test","Depot",0,false),50,30,5,4,10,10);
        s.phase=Command.Phase.ASSAULT;
        for(Unit u:hulls){
            s.members.add(u);
            u.assign(b.cell(u.x,u.y),HOLD,-1,false);
        }
        b.command.squads.add(s);
        return s;
    }
    private static void review(Battle b,int tick){
        b.tick=tick;b.indexUnits();b.armorAssault.step(b);
    }
    private static void flank(){
        Battle b=field();
        for(int j=26;j<34;j++)for(int i=45;i<55;i++)b.blocks[b.slot(i,j)]=-1;
        b.clearances();
        assert b.deploy(0,2,2)==2&&b.deploy(1,0,1)==1;
        Unit lead=b.units[0],wing=b.units[1],guard=b.units[2];
        place(lead,40.5f,26.5f,0);place(wing,40.5f,30.5f,0);place(guard,58.5f,30.5f,3.14f);
        assert !b.sight(wing.x,wing.y,guard.x,guard.y);
        Command.Squad s=order(b,lead,wing);
        s.site.contested=true;
        review(b,15);
        review(b,15+6*HZ);
        int q=wing.goal;
        assert lead.order==HOLD&&wing.order==ATTACK_MOVE;
        assert b.wide[q]&&b.path(q,true).d[b.cell(wing.x,wing.y)]>0;
        assert b.sight(q%b.w+.5f,q/b.w+.5f,guard.x,guard.y);
        assert dist(q%b.w+.5f,q/b.w+.5f,guard.x,guard.y)<sq(wing.arm.range);
        review(b,30+6*HZ);
        assert lead.order==HOLD;
        run(b,20*HZ);
        assert wing.fired>0&&s.site.hp==s.site.max:
            "Wing at "+wing.x+","+wing.y+" aiming for "+q%b.w+","+q/b.w+", guard hp "+guard.hp;
    }
    private static void reverse(){
        Battle b=field();
        b.blocks[b.slot(42,32)]=-1;b.clearances();
        assert b.deploy(0,2,1)==1&&b.deploy(1,0,1)==1;
        Unit tank=b.units[0],guard=b.units[1];
        place(tank,40.5f,30.5f,0);place(guard,48.5f,30.5f,3.14f);
        order(b,tank);review(b,15);
        tank.hp=HP[tank.type]/2;review(b,30);
        assert !tank.reversing;
        tank.hp=HP[tank.type]/4;review(b,45);
        assert tank.reversing&&tank.order==MOVE;
        assert !b.sight(tank.goal%b.w+.5f,tank.goal/b.w+.5f,guard.x,guard.y);
        run(b,HZ);
        assert tank.x<40&&tank.speed<0&&Math.cos(tank.hull)>.5;
        b.withdrawal.begin(b);
        assert !tank.reversing&&tank.order==MOVE;
        int exit=tank.goal;
        tank.selected=true;
        review(b,20*HZ);
        assert !ArmorAssault.selected(b)&&ArmorAssault.breach(b,b.cell(50,30))!=null;
        assert tank.goal==exit&&tank.order==MOVE;
    }
    private static void breach(){
        Battle b=Scenarios.battle(0,0);
        TacticalPanel panel=new TacticalPanel(b,null);
        panel.planning=false;
        Base a=b.bases.get(1);int center=b.slot(a.x,a.y);
        assert b.deploy(0,0,1)==1;
        Unit foot=b.units[0];foot.selected=true;
        assert !ArmorAssault.selected(b)&&ArmorAssault.breach(b,center)!=null;
        var armor=ArmorFormationTest.select(b,3,1);
        assert ArmorAssault.selected(b)&&ArmorAssault.breach(b,0)!=null;
        a.owner=0;
        assert ArmorAssault.breach(b,center)!=null;
        a.owner=1;
        int used=b.used[0];
        panel.press(Keyboard.KEY_V,false,false);
        assert panel.breaching&&!panel.attack;
        panel.click(true,false,false);
        assert !panel.breaching;
        panel.mx=250;panel.my=675;
        panel.click(false,false,false);
        assert panel.breaching;
        panel.press(Keyboard.KEY_ESCAPE,false,false);
        assert !panel.breaching&&!panel.ask;
        panel.press(Keyboard.KEY_V,false,false);
        panel.mx=Math.round(panel.sx(a.x));panel.my=Math.round(panel.sy(a.y));
        panel.click(false,false,false);
        assert !panel.breaching;
        assert foot.order==HOLD&&foot.manual==-1;
        for(Unit u:armor)assert u.manual==CAP+1&&u.order==FOCUS&&u.queue.peek()[4]==center;
        run(b,110*HZ);
        assert a.hp==0&&b.building(center)==null;
        for(Unit u:armor)assert u.manual==-1&&u.queue.isEmpty();
        for(int i=0;i<60;i++)b.objectives();
        assert a.owner==0&&b.used[0]==used;
        assert ArmorAssault.breach(b,center)!=null;
        b.withdrawal.begin(b);
        panel.press(Keyboard.KEY_V,false,false);
        assert !panel.breaching;
    }
    public static void main(String[] args){
        flank();reverse();breach();
        System.out.println("Armor flanking, reverse to cover, breach and withdrawal lock passed.");
    }
}
