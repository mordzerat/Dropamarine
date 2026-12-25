package dropamarine;

import static dropamarine.Battle.*;
import dropamarine.Command.Squad;

/** Real movement around both shoulders, with and without a hostile firing lane. */
public class FlankTest {
    static Battle field(){
        Battle b=MotionTest.field();
        assert Terrain.place(b,53,58,3,8);
        b.clearances();
        return b;
    }
    static Squad squad(Battle b,int team,int type,int id){
        int k=b.count();
        assert b.deploy(team,type,1)==1;
        Unit u=b.units[k];
        MotionTest.place(u,team==0?29.5f:76.5f,58.5f,team==0?0:(float)Math.PI);
        Squad s=new Squad(u,id);
        s.members.add(u);
        s.dest=b.slot(team==0?76:29,58);
        return s;
    }
    static int waypoint(Battle b,Squad s){
        var route=Flank.choose(b,s,s.dest);
        assert route!=null&&route.ridge()==b.slot(53,58)&&b.rock[route.ridge()];
        assert b.open(route.via(),s.armor)&&b.inside[route.via()]==null;
        return route.via();
    }
    static int cross(int team,int type,int id){
        Battle b=field();
        Squad s=squad(b,team,type,id);
        Unit u=s.leader();
        u.assign(s.dest,ATTACK_MOVE,-1,false);
        u.via=waypoint(b,s);
        int side=Integer.signum(u.via/b.w-58);
        boolean crossed=false;
        for(int i=0;i<45*HZ&&u.order!=HOLD;i++){
            MotionTest.run(b,1);
            assert b.open(b.cell(u.x,u.y),s.armor);
            if(Math.abs(u.x-53)<.5f){
                crossed=true;
                assert (u.y-58)*side>=6:"cut back to wrong shoulder";
            }
        }
        assert crossed&&b.cell(u.x,u.y)==s.dest&&u.via==-1;
        return side;
    }
    static void fire(){
        Battle b=field();
        Squad s=squad(b,0,0,1);
        int clear=waypoint(b,s);
        assert clear/b.w<58;
        Unit sentry=squad(b,1,0,2).leader();
        MotionTest.place(sentry,55.5f,47.5f,3.14f);
        sentry.fired=b.tick;
        assert waypoint(b,s)/b.w>58:"chose the exposed pass";
        sentry.hp=0;
        assert waypoint(b,s)==clear;
        assert Flank.choose(b,s,b.slot(34,58))==null;
        b.features.clear();b.stamp(53,58,3,8,0);b.clearances();
        assert Flank.choose(b,s,s.dest)==null;
    }
    static void alley(){
        Battle b=field();
        // Two parallel walls leave a narrow infantry passage on the north face.
        for(int x=46;x<=63;x++)for(int y=42;y<50;y++)if(y!=48)b.blocks[b.slot(x,y)]=-1;
        b.clearances();
        Squad foot=squad(b,0,0,1),tank=squad(b,0,2,1);
        assert waypoint(b,foot)/b.w==48;
        assert waypoint(b,tank)/b.w>58;
    }
    static void counterattack(){
        Battle b=field();
        Base site=new Base(b.bases.get(0).site,30,58,4,4,11,11);
        b.bases.set(0,site);
        site.capture=0;site.owner=-1;
        assert b.deploy(1,0,1)==1;
        Unit guard=b.units[0];
        MotionTest.place(guard,76.5f,58.5f,(float)Math.PI);
        CommandTest.plan(b,1);
        Squad s=b.command.squads.get(0);
        assert s.phase==Command.Phase.ASSAULT&&s.site==site&&s.flank!=null;
        int side=Integer.signum(s.flank.via()/b.w-58);
        boolean passed=false;
        for(int i=0;i<35*HZ&&guard.order!=HOLD;i++){
            MotionTest.run(b,1);b.command.step();
            if(Math.abs(guard.x-53)<.5f)passed=(guard.y-58)*side>=6;
        }
        assert passed&&guard.order==HOLD&&guard.x<40&&s.flank==null;
    }
    static void coordinated(boolean demolish){
        Battle b=field();
        Base site=new Base(b.bases.get(0).site,95,58,4,4,11,11);
        b.bases.set(0,site);
        b.raid=new Raid(1,false);
        b.raid.add(0,"Port");
        b.reserve[1][0]=0;
        assert b.deploy(0,0,16)==16;
        for(int i=0;i<16;i++){
            Unit u=b.units[i];
            MotionTest.place(u,29.5f+i%4*.6f,57.5f+i/4*.6f,0);
            u.selected=true;
        }
        b.index();b.command.advance();
        var squads=b.command.squads;
        assert squads.size()==2;
        for(Squad s:squads){
            assert s.flank!=null;
            for(Unit u:s.members)assert u.via==s.flank.via();
        }
        int q=squads.get(0).flank.via(),r=squads.get(1).flank.via();
        assert (q/b.w-58)*(r/b.w-58)<0:"both squads using the same pass "+q/b.w+" "+r/b.w;
        if(demolish){
            b.features.clear();b.stamp(53,58,3,8,0);b.clearances();
            b.step();
            for(Squad s:squads){
                assert s.flank==null;
                for(Unit u:s.members)assert u.via!=q&&u.via!=r;
            }
            return;
        }
        int passes=0;
        for(int tick=0;tick<65*HZ&&b.raid.done()==0;tick++){
            b.step();
            for(Squad s:squads)if(Math.abs(s.leader().x-53)<.5f)passes|=s.leader().y<58?1:2;
        }
        assert passes==3&&b.raid.done()==1:"squads failed to converge, passes "+passes;
    }
    public static void main(String[] args){
        for(int type:new int[]{0,2,4})assert cross(0,type,1)!=cross(0,type,2);
        assert cross(1,0,1)!=cross(1,0,2);
        fire();alley();counterattack();coordinated(false);coordinated(true);
        System.out.println("Ridge flanking, paired routes, firing lanes and vehicle clearance passed.");
    }
}
