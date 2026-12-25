package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;

/** Movement has to look right as well as arrive: bounded turning, no sideways armor, no trembling crowds. */
public class MotionTest {
    static final float SLACK=1.001f;
    static void place(Unit u,float x,float y,float heading){
        u.x=u.px=x;u.y=u.py=y;u.hull=u.angle=u.phull=u.pangle=heading;
    }
    static Battle field(){
        Battle b=new Battle(new World("Range",5,9,0,10,List.of(new Site("population","HQ",0,false))),900,900,900,new int[]{1,0,0,0,0});
        for(FloorPlan plan:List.copyOf(b.plans))b.collapse(plan);
        Arrays.fill(b.blocks,0);b.features.clear();b.clearances();
        return b;
    }
    static void run(Battle b,int ticks){
        for(int i=0;i<ticks;i++){b.tick++;b.index();for(Unit u:b.units)if(u!=null&&u.hp>0)b.act(u);}
    }
    /** Turn round, drive off, stop at the mark. */
    static void parade(){
        for(int type=0;type<MAX;type++){
            Battle b=field();
            b.deploy(0,type,1);
            Unit u=b.units[0];
            place(u,40.5f,30.5f,(float)Math.PI);
            run(b,1);
            u.assign(b.slot(60,30),MOVE,-1,false);
            int moving=0,arrived=0;
            float top=0,before=0,jump=0;
            for(int i=0;i<900;i++){
                run(b,1);
                float speed=(float)Math.sqrt(dist(u.x,u.y,u.px,u.py))*HZ;
                jump=Math.max(jump,Math.abs(speed-before));before=speed;top=Math.max(top,speed);
                if(moving==0&&u.x>41)moving=i;
                if(arrived==0&&u.order==HOLD)arrived=i;
                if(i>arrived+60&&arrived>0)assert speed==0:NAME[type]+" creeps";
            }
            assert arrived>0&&b.cell(u.x,u.y)==b.slot(60,30):NAME[type]+" stops at "+u.x+", "+u.y;
            assert Math.abs(top-SPEED[type])<.05f:NAME[type]+" "+top;
            assert jump<=2*ACCEL[type]/HZ+.01f:NAME[type]+" lurches "+jump;
            assert type<3||Math.abs(u.ride*2-Math.round(u.ride*2))<.02f:NAME[type]+" stands on one foot "+u.ride;
            System.out.printf("%s: under way in %.1f s, 20 cells in %.1f s, sharpest change %.2f cells/s%n",
                NAME[type],moving/(float)HZ,arrived/(float)HZ,jump);
        }
    }
    /** A full battle. Every unit obeys its handling limits on every tick. */
    static void battle(int drill){
        TacticalPanel p=Scenarios.panel(drill,0);p.deploy();
        Battle b=p.b;
        for(Unit u:b.units)if(u!=null&&u.team==0)u.assign(b.approach(b.bases.get(u.id%b.bases.size())),ATTACK_MOVE,-1,false);
        float slip=0,drive=0;int turns=0,frames=0;
        float[] bend=new float[CAP];
        for(int i=0;i<2700&&b.state==RUNNING;i++){
            b.step();
            for(int k=0;k<CAP;k++){
                Unit u=b.units[k];
                if(u==null||u.hp<=0||u.type<2)continue;
                float hull=wrap(u.hull-u.phull),gun=wrap(u.angle-u.pangle);
                assert Math.abs(hull)<=TURN[u.type]/HZ*SLACK:NAME[u.type]+" hull "+hull;
                assert Math.abs(gun)<=AIM[u.type]/HZ*SLACK:NAME[u.type]+" weapon "+gun;
                float dx=u.x-u.px,dy=u.y-u.py,cos=(float)Math.cos(u.hull),sin=(float)Math.sin(u.hull);
                float move=(float)Math.sqrt(dx*dx+dy*dy);
                assert move*HZ<=SPEED[u.type]*1.6f:NAME[u.type]+" jumps "+move;
                if(u.type==2){slip+=Math.abs(dy*cos-dx*sin);drive+=move;}
                frames++;
                if(hull*bend[k]<0&&Math.abs(hull)>.02f)turns++;
                if(Math.abs(hull)>.02f)bend[k]=hull;
            }
        }
        System.out.printf("%s: ended %d at %.0f s, losses %s to %s, tank slip %.1f%%, weave %.2f per unit-second%n",Scenarios.NAMES[drill],b.state,b.tick/(float)HZ,
            Arrays.toString(b.loss[0]),Arrays.toString(b.loss[1]),100*slip/Math.max(1,drive),turns*HZ/(float)Math.max(1,frames));
        assert drive==0||slip<.06f*drive;
    }
    /** A company sent to one spot settles into a formation and then stands still. */
    static void halt(){
        for(int type=0;type<MAX;type++){
            Battle b=field();
            int n=type<2?120:16;
            for(int i=0;i<n;i++)assert b.deploy(0,type,1)==1;
            int i=0,cols=type<2?12:4;
            for(Unit u:b.units)if(u!=null){
                place(u,20+i%cols*2*SPACE[type],20+i/cols*2*SPACE[type],0);i++;
                u.assign(b.slot(55,40),MOVE,-1,false);
            }
            run(b,1200);
            float worst=0;int walking=0;
            for(Unit u:b.units)if(u!=null&&u.order!=HOLD)walking++;
            for(int t=0;t<60;t++){run(b,1);for(Unit u:b.units)if(u!=null)worst=Math.max(worst,(float)Math.sqrt(dist(u.x,u.y,u.px,u.py))*HZ);}
            System.out.printf("%d x %s: %d still walking, fastest drift %.3f cells/s%n",n,NAME[type],walking,worst);
            assert walking==0&&worst<.12f;
        }
    }
    /** A target behind a parked tank: the turret swings, the hull stays, and nothing fires early. */
    static void traverse(){
        Battle b=field();
        b.deploy(0,2,1);b.deploy(1,0,1);
        Unit tank=b.units[0],foe=b.units[1];
        place(tank,40.5f,30.5f,0);place(foe,31.5f,31,0);
        foe.hp=100000;foe.delay=99999;tank.delay=0;
        int first=0;
        for(int i=1;i<120&&first==0;i++){run(b,1);foe.delay=99999;if(tank.rounds>0)first=i;}
        assert Math.abs(tank.hull)<.001f&&Math.abs(wrap(tank.angle))>2.8f;
        assert first>.8f*Math.PI/AIM[2]*HZ&&first<70:first;
        System.out.printf("Turret traversed 180 degrees and fired after %.1f s%n",first/(float)HZ);
    }
    public static void main(String[] args){
        parade();traverse();halt();
        for(int i=0;i<4;i++)battle(i);
        System.out.println("Turning, braking, formations and turret traverse passed.");
    }
}
