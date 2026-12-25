package dropamarine;

import static dropamarine.Battle.*;
import static dropamarine.Command.Phase.*;

/** Managed units on a bare range, with no campaign events or deployments. */
public class SquadTest {
    static Battle range(){
        Battle b=MotionTest.field();
        b.deploy(0,0,8);
        for(Unit u:b.units)if(u!=null){
            MotionTest.place(u,15.5f+.6f*(u.id/4),30+.6f*(u.id%4),0);
            u.selected=true;
        }
        b.index();b.command.advance();
        return b;
    }
    static void march(){
        Battle b=range();
        Command.Squad s=b.command.squads.get(0);
        Unit leader=s.leader(),a=s.members.get(1),c=s.members.get(2);
        assert a.leader==leader&&c.leader==leader&&a.flankOffset*c.flankOffset<0;
        leader.speed=2;
        for(Unit u:new Unit[]{a,c}){
            u.field=b.route(u,b.cell(u.x,u.y));
            b.guide(u,b.cell(u.x,u.y),false);
            assert Math.abs(u.wy-leader.y-u.flankOffset)<.01f;
        }
        b.hit(leader,500);
        b.tick=15;b.command.step();
        assert s.leader()==a&&c.leader==a;
    }
    static void fireTeams(){
        Battle b=range();
        Command.Squad s=b.command.squads.get(0);
        s.phase=ASSAULT;
        b.deploy(1,0,1);
        MotionTest.place(b.units[8],19.5f,31,3.14f);
        for(Unit u:s.members)u.target=8;
        b.index();
        b.tick=15;b.command.step();
        assert s.covering==0;
        for(int i=0;i<8;i++)assert s.members.get(i).order==(i%2==0?ATTACK_MOVE:MOVE);
        b.tick+=45;b.command.step();
        assert s.covering==1;
        for(int i=0;i<8;i++)assert s.members.get(i).order==(i%2==0?MOVE:ATTACK_MOVE);
    }
    static void suppression(){
        Battle b=range();
        Command.Squad s=b.command.squads.get(0);
        Weapon.Round r=new Weapon.Round();
        r.w=Weapon.ALL[0];r.team=1;r.x=20;r.y=30;r.ex=s.leader().x+.5f;r.ey=s.leader().y;
        int hp=s.health();
        b.strike(r);
        assert s.pressure>0;
        b.tick=15;b.command.step();
        float pressure=s.suppression;
        b.tick+=15;b.command.step();
        assert s.suppression>0&&s.suppression<pressure;
        for(int i=0;i<90;i++)b.strike(r);
        b.tick+=15;b.command.step();
        assert s.health()==hp&&s.phase==FALL_BACK;
        for(Unit u:s.members)assert u.order==MOVE&&u.leader==null;
        b.tick+=8*HZ;b.command.step();
        assert s.phase!=FALL_BACK&&s.suppression==0;
    }
    public static void main(String[] args){
        march();fireTeams();suppression();
        System.out.println("Formation steering, succession, fire teams, near misses, retreat and recovery passed.");
    }
}
