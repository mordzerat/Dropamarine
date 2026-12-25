package dropamarine;

import dropamarine.Battle.Base;
import dropamarine.Battle.Unit;
import static dropamarine.Battle.HZ;
import static dropamarine.Command.Phase.*;
import dropamarine.Command.Squad;

public class CommandTest {
    static void plan(Battle b,int tick){
        b.tick=tick;b.index();b.command.step();
    }
    static Battle wave(){
        Battle b=BattleTest.make(4,17,100);
        b.deploy(0,0,24);
        for(Unit u:b.units)if(u!=null)u.selected=true;
        b.index();b.command.advance();
        return b;
    }
    static void assemble(Battle b,Squad s){
        for(Unit u:s.members)MotionTest.place(u,s.dest%b.w+.5f,s.dest/b.w+.5f,0);
    }
    static void assault(){
        Battle b=wave();
        var squads=b.command.squads;
        assert squads.size()==3;
        Base a=squads.get(0).site;
        for(Squad s:squads)assert s.phase==GATHER&&s.site==a;
        assemble(b,squads.get(0));
        plan(b,60);
        for(Squad s:squads)assert s.phase==GATHER:"advance guard went alone";
        assemble(b,squads.get(1));
        plan(b,75);
        for(Squad s:squads)assert s.phase==ASSAULT;
        assert b.command.arrows.size()==1;
        a.owner=0;a.capture=-1;
        plan(b,90);
        for(Squad s:squads)assert s.phase==SECURE;
        plan(b,180);
        assert squads.stream().filter(s->s.phase==HOLD&&s.site==a).count()==1;
        assert squads.stream().filter(s->s.phase==GATHER&&s.site!=a).count()==2;
        Unit manual=squads.get(1).leader();
        b.command.manual(manual);
        assert !b.command.advancing(manual);
    }
    static void counterattack(){
        Battle b=BattleTest.make(4,17,100);
        b.deploy(1,0,80);
        plan(b,1);
        var squads=b.command.squads;
        assert squads.stream().filter(s->s.reserve&&s.phase==HOLD).count()==2;
        Base a=b.bases.get(1);
        a.owner=-1;a.capture=0;
        plan(b,15);
        for(Squad s:squads)if(s.reserve)assert s.phase==ASSAULT&&s.site==a;
        a.owner=1;a.capture=1;
        plan(b,30);
        for(Squad s:squads)if(s.reserve)assert s.phase==HOLD;
        for(Base site:b.bases)site.owner=0;
        Squad guard=squads.get(3);
        guard.suppression=1;
        plan(b,45);
        assert guard.phase==FALL_BACK&&guard.dest%b.w>b.w-10:"defenders retreated to enemy pads";
    }
    static void pressure(){
        Battle b=wave();
        Squad s=b.command.squads.get(0);
        Base defended=s.site;
        b.deploy(1,0,96);
        for(Unit u:b.units)if(u!=null&&u.team==1)
            MotionTest.place(u,defended.x,defended.y,0);
        plan(b,12*HZ);
        assert s.site!=defended:"failed to redirect around massed opposition";
        for(int i=0;i<4;i++)b.hit(s.members.get(i),500);
        plan(b,12*HZ+15);
        assert s.phase==FALL_BACK&&s.members.size()==4;
        plan(b,20*HZ+15);
        assert s.phase==GATHER&&s.strength==4;
    }
    public static void main(String[] args){
        assault();counterattack();pressure();
        System.out.println("Coordinated assault, guard rotation, reserves, front review and regrouping passed.");
    }
}
