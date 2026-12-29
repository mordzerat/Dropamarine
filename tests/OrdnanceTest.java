package dropamarine;

import static dropamarine.Battle.*;
import static dropamarine.MotionTest.place;
import static dropamarine.PropTest.unit;

/** Real loadouts over a sustained exchange, including both weapon mounts. */
public class OrdnanceTest {
    private static Unit shooter(Battle b,int type){
        if(type==0)assert b.deploy(0,0,3)==3; // The fourth marine carries the launcher.
        Unit u=unit(b,0,type,40.5f,30.5f);
        u.delay=u.delay2=0;
        return u;
    }
    private static void step(Battle b,Unit... shooters){
        b.tick++;b.index();
        for(Unit u:shooters)b.act(u);
    }
    private static void sustained(int type,int capacity){
        Battle b=MotionTest.field();
        Unit u=shooter(b,type),target=unit(b,1,2,45.5f,30.5f);
        assert u.extra.capacity==capacity&&u.ordnance==capacity&&u.extra.burst==1;
        assert u.arm.kind!=Weapon.MISSILE&&u.lastWeapon==null;
        target.hp=100000;
        u.target=target.id-1;
        int launches=0,last=-999,after=-1;
        for(int tick=1;tick<=60*HZ;tick++){
            step(b,u);
            if(u.launched!=tick)continue;
            assert tick-last>=u.extra.period&&u.fired2==tick;
            assert u.lastWeapon==(u.fired==tick?u.arm:u.extra);
            assert u.ordnance==capacity-++launches;
            var r=b.flying.stream().filter(p->p.w==u.extra&&p.born==b.tick).findFirst().orElseThrow();
            assert r.targetId==target.id;
            if(type>=3)assert (r.y<u.y)==(launches%2==1):r.y;
            last=tick;after=u.rounds;
        }
        assert launches==capacity&&u.ordnance==0;
        assert u.rounds>after+10&&u.fired>last&&target.hp<100000;
        u.assign(b.cell(u.x,u.y),HOLD,-1,false);
        assert u.ordnance==0&&u.lastWeapon==u.arm;
        System.out.printf("%s over 60s: %d launches, %d main rounds after last launch%n",NAME[type],launches,u.rounds-after);
    }
    private static void restraint(int type){
        Battle b=MotionTest.field();
        Unit u=shooter(b,type),target=unit(b,1,0,45.5f,30.5f);
        target.hp=100000;
        for(int i=0;i<3*HZ;i++)step(b,u);
        assert u.rounds>0&&u.ordnance==u.extra.capacity;
        b.hit(target,200000);
        Unit armor=unit(b,1,2,43,30.5f);
        armor.hp=100000;
        // Start nose-to-nose. A sustained standoff separates heavy hulls
        // by more than the launcher arming distance.
        u.delay2=0;u.target=target.id-1;step(b,u);
        assert u.launched<0:"Fired inside the arming distance";
        place(u,40.5f,30.5f,0);
        place(armor,46.5f,30.5f,0);
        b.blocks[b.slot(44,30)]=-1;
        for(int i=0;i<HZ;i++)step(b,u);
        assert u.launched<0:"Fired through a wall";
        b.blocks[b.slot(44,30)]=0;
        u.jammedUntil=b.tick+HZ;
        for(int i=1;i<HZ;i++)step(b,u);
        assert u.launched<0;
        place(u,40.5f,30.5f,(float)Math.PI);
        u.delay2=0;
        step(b,u);
        assert u.launched<0:"Fired backwards";
        for(int i=0;i<2*HZ;i++)step(b,u);
        assert u.launched>0;
    }
    private static void spacing(){
        Battle b=MotionTest.field();
        Unit a=shooter(b,3),c=unit(b,0,3,40.5f,26.5f);
        Unit v=unit(b,1,2,52.5f,28.5f);
        v.hp=100000;c.delay2=0;
        int first=-1,arrives=-1;
        for(int i=0;i<2*HZ;i++){
            step(b,a,c);
            if(!b.flying.isEmpty()&&first<0){
                assert b.flying.size()==1;
                first=b.tick;arrives=b.tick+b.flying.get(0).eta;
            }
            if(b.tick<arrives)assert a.launched<0||c.launched<0;
        }
        assert first>0&&Math.max(a.launched,c.launched)>=arrives;
        assert a.ordnance==3&&c.ordnance==3;
    }
    private static void focus(){
        Battle b=MotionTest.field();
        Unit u=shooter(b,0),distant=unit(b,1,2,48.5f,30.5f);
        Unit close=unit(b,1,2,45.5f,31.5f);
        u.focusId=distant.id;
        u.assign(b.cell(distant.x,distant.y),FOCUS,distant.id-1,false);
        step(b,u);
        assert u.launched==b.tick&&u.markId2==distant.id&&u.rounds==0;
        assert close.nextMissile==0;
        var rocket=b.flying.get(0);
        float end=rocket.ey;
        distant.y+=1;
        step(b,u);
        assert rocket.ey==end:"Unguided rocket followed a late dodge";
    }
    private static void locks(){
        Battle b=MotionTest.field();
        Unit u=shooter(b,3),foot=unit(b,1,0,45.5f,30.5f),tank=unit(b,1,2,50.5f,31.5f);
        u.target=foot.id-1;
        step(b,u);
        assert u.fired==u.fired2&&u.launched==b.tick&&u.lastWeapon==u.arm;
        assert u.markId==foot.id&&u.markId2==tank.id;
        assert b.flying.size()==2;
        for(var r:b.flying)assert r.targetId==(r.w==u.arm?foot.id:tank.id);
        // Starting the coax during a Mark IX burst cannot speed it up,
        // move its lock, or continue firing at a recycled unit slot.
        b=MotionTest.field();
        u=shooter(b,2);tank=unit(b,1,2,49.5f,30.5f);foot=unit(b,1,0,45.5f,30.5f);
        assert u.arm==Weapon.ALL[7];
        b.index();b.shoot(u,tank.x,tank.y,tank.id-1,null);
        b.tick++;b.volley(u);b.shootExtra(u,foot.id-1);
        assert u.beat==u.arm.gap-1&&u.markId==tank.id&&u.markId2==foot.id;
        for(int i=0;i<3;i++){b.tick++;b.volley(u);}
        assert u.fired==4&&u.fired2==3&&u.rounds==2;
        for(int i=0;i<b.tracer;i++){
            var r=b.tracers[i];assert r.targetId==(r.w==u.arm?tank.id:foot.id);
        }
        b.hit(foot,10000);
        Unit replacement=unit(b,1,0,45.5f,30.5f);
        assert replacement.id!=foot.id&&b.units[u.mark2]==replacement;
        b.tick++;b.volley(u);
        assert u.burst2==0&&u.fired2==3&&replacement.hp==HP[0];
    }
    public static void main(String[] args){
        sustained(0,2);sustained(3,4);sustained(4,2);
        restraint(0);restraint(3);restraint(4);
        spacing();focus();locks();
        System.out.println("Finite ordnance, gun fallback, release geometry, spacing and independent burst locks passed.");
    }
}
