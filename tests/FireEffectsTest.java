package dropamarine;

import static dropamarine.Battle.*;
import static dropamarine.PropTest.unit;

/** Rendering checks use the live combat data and must never advance the simulation. */
public class FireEffectsTest extends Canvas {
    int count;
    float first;
    long signature;
    void reset(){count=0;signature=0;}
    @Override void quad(float x,float y,float w,float h,float a,int u,int v,int sw,int sh,int color){
        assert Float.isFinite(x+y+w+h+a)&&w>=0&&h>=0;
        if(count++==0)first=x+w*.5f;
        signature=signature*31+Float.floatToIntBits(x)+Float.floatToIntBits(y)+color;
    }
    void beam(){
        Battle b=MotionTest.field();
        TacticalPanel p=new TacticalPanel(b,null);
        p.zoom=42;p.cx=42;p.cy=30;
        Unit u=unit(b,0,4,40.5f,30.5f);
        u.arm=Weapon.ALL[12];
        b.tick=1;
        b.shoot(u,48,30,-1,null);
        float origin=b.tracers[0].y;
        while(u.burst>0){b.tick++;b.volley(u);}
        assert b.tracer==u.arm.burst;
        for(int i=0;i<b.tracer;i++)assert b.tracers[i].y==origin;
        Weapon.Round beam=b.tracers[b.tracer-1];
        p.now=b.tick-.5f;p.elapsed=.5f/HZ;
        reset();p.tracer(this,beam);assert count>0;
        float start=first;u.px++;u.x++;
        reset();p.tracer(this,beam);
        assert Math.abs(first-start-p.zoom/2)<.01f:"Beam detached from walking emitter";
        b.tick+=u.arm.period;
        b.shoot(u,48,30,-1,null);
        assert b.tracers[b.tracer-1].y!=origin;
        b.withdrawal.begin(b);
        p.now=b.tick-.5f;
        reset();p.tracer(this,b.tracers[b.tracer-1]);assert count==0;
    }
    void contacts(){
        TacticalPanel p=Scenarios.panel(1,0);
        Battle b=p.b;
        p.zoom=40;p.cx=40;p.cy=30;
        Weapon.Round bullet=new Weapon.Round();
        bullet.w=Weapon.ALL[0];bullet.x=36;bullet.y=30;bullet.ex=40;bullet.ey=30;
        Unit tank=unit(b,0,2,40,30);
        b.tick=10;p.now=11;
        b.scenery.fireEffects.contact(b,bullet,tank);
        reset();b.scenery.fireEffects.draw(this,p);
        long paused=signature;assert count>0;
        reset();b.scenery.fireEffects.draw(this,p);
        assert signature==paused&&b.tick==10&&tank.hp==HP[2];
        p.now=16;
        reset();b.scenery.fireEffects.draw(this,p);assert count==0;
        tank.fired2=10;
        p.shot(this,tank,600,300,32,.5f);
        assert count>0&&tank.fired<0:"No coaxial flash";
        tank.fired2=-999;
        reset();p.shot(this,tank,600,300,32,.5f);assert count==0;
        tank.hp=HP[2]/4;
        p.shot(this,tank,600,300,32,.5f);assert count>0;
    }
    void launch(){
        TacticalPanel p=Scenarios.panel(0,0);
        Battle b=p.b;
        p.zoom=50;p.cx=12;p.cy=30;
        Unit mech=unit(b,0,3,8.5f,30.5f);
        Unit target=unit(b,1,2,16.5f,30.5f);
        assert b.sight(mech.x,mech.y,target.x,target.y);
        assert Overlay.unitHint(b,3,1,1).contains("4 / 4");
        b.shootExtra(mech,1);
        assert Overlay.loadout(mech).contains("3 / 4")&&Overlay.unitHint(b,3,1,1).contains("3 / 4");
        assert b.flying.size()==1;
        Weapon.Round missile=b.flying.get(0);
        for(int i=0;i<missile.eta;i++){
            missile.left=missile.eta-i;
            reset();p.flight(this,missile,.5f);
            assert count>0&&count<=12;
            long frame=signature;
            reset();p.flight(this,missile,.5f);
            assert frame==signature;
        }
        assert b.tick==0&&mech.ordnance==3&&target.hp==HP[2];
    }
    public static void main(String[] args){
        var test=new FireEffectsTest();
        test.beam();test.contacts();test.launch();
        System.out.println("Sustained beam mounts, secondary flashes, hull impacts, finite rack HUD and pause stability passed.");
    }
}
