package dropamarine;

import static dropamarine.Battle.*;
import static dropamarine.FleetSupport.Task.*;
import static dropamarine.MotionTest.place;

public class OrbitalResponseTest {
    private static int run(int type,boolean militia,boolean pinned){
        Battle b=MotionTest.field();
        assert b.deploy(0,0,1)==1;
        b.reserve[1][type]=1;
        assert b.deploy(1,type,1)==1;
        Unit u=b.units[1];
        b.command.deployGarrison();
        place(u,40.5f,30.5f,0);
        place(b.units[0],40.5f,32.5f,0);
        u.militia=militia;
        u.assign(b.cell(40,30),HOLD,-1,false);
        if(pinned)b.command.squads.get(0).suppression=.8f;
        assert b.command.suppressed(u)==pinned;
        b.support.missions.add(new FleetSupport.Mission(FIRE,null,40.5f,30.5f,0,0));
        int react=-1;
        for(b.tick=1;b.tick<FIRE.delay;b.tick++){
            b.indexUnits();
            b.support.step(b);
            if(u.evade>=0&&react<0){
                react=b.tick;
                assert b.open(u.evade,type>=2);
                assert b.clear(u.x,u.y,u.evade%b.w+.5f,u.evade/b.w+.5f,type>=2);
                if(type==2)assert u.evade%b.w<40;
                if(type>=3)assert Math.abs(u.evade/b.w-30)>Math.abs(u.evade%b.w-40);
            }
            assert b.units[0].evade<0;
            float x=u.x,y=u.y;
            b.act(u);
            assert dist(x,y,u.x,u.y)<=sq(SPEED[type]/HZ+.001f);
            assert u.goal==b.cell(40,30)&&u.order==HOLD;
        }
        if(type==2)assert u.x<40&&Math.abs(u.hull)<1;
        assert react>=36&&dist(u.x,u.y,40.5f,30.5f)>.01f;
        b.act(u);
        assert u.evade<0&&u.hide<0;
        return react;
    }
    public static void main(String[] args){
        int trained=run(0,false,false);
        assert trained<run(0,true,false);
        assert trained<run(0,false,true);
        for(int k=1;k<MAX;k++)run(k,false,false);
        Battle b=MotionTest.field();
        b.deploy(1,0,1);
        Unit u=b.units[0];
        place(u,40,30,0);u.jammedUntil=100;
        b.support.missions.add(new FleetSupport.Mission(FIRE,null,40,30,0,0));
        b.tick=89;b.support.step(b);
        assert u.evade<0;
        u.jammedUntil=0;
        b.withdrawal.active=true;b.support.step(b);
        assert u.evade<0&&b.support.missions.isEmpty();
        System.out.println("Orbital scatter, delayed militia, suppression, armored evasion and cancellation passed.");
    }
}
