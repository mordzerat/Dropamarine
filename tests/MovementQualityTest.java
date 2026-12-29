package dropamarine;

import static dropamarine.Battle.*;
import static dropamarine.MotionTest.*;

/** Use actual orders, movement and terrain with enough run-up to reach top speed. */
public class MovementQualityTest {
    static void approach(int type,boolean reverse){
        Battle b=field();
        assert b.deploy(0,type,1)==1;
        Unit u=b.units[0];
        for(int heading=0;heading<360;heading+=45){
            float angle=(float)Math.toRadians(heading);
            int x=55+Math.round(22*(float)Math.cos(angle)),y=45+Math.round(22*(float)Math.sin(angle));
            place(u,55.5f,45.5f,reverse?wrap(angle+(float)Math.PI):angle);
            u.assign(b.slot(x,y),MOVE,-1,false);
            u.reversing=reverse;
            float top=0;
            for(int tick=0;tick<20*HZ;tick++){
                float before=Math.abs(u.speed);
                run(b,1);
                float speed=Math.abs(u.speed);
                assert speed-before<=ACCEL[type]/HZ+.001f:NAME[type]+" launch";
                assert before-speed<=2*ACCEL[type]/HZ+.001f:NAME[type]+" braking";
                assert Math.abs(u.ride-u.pride)<.5f:NAME[type]+" phase jumped";
                if(speed>.7f)assert (u.ride<u.pride)==reverse:NAME[type]+" gait direction";
                if(type==2){
                    float travel=(u.x-u.px)*(float)Math.cos(u.hull)+(u.y-u.py)*(float)Math.sin(u.hull);
                    assert Math.abs((u.ride-u.pride)*STRIDE[type]-travel)<.00001f;
                }
                top=Math.max(top,speed);
                if(u.order==HOLD&&speed==0)break;
            }
            assert Math.abs(top-SPEED[type]*(reverse?.6f:1))<.01f;
            assert u.order==HOLD&&dist(u.x,u.y,x+.5f,y+.5f)<sq(.18f):NAME[type]+" missed mark";
            run(b,15);
            if(type!=2)assert Math.abs(u.ride*2-Math.round(u.ride*2))<.001f:NAME[type]+" unplanted foot";
        }
    }
    static void aboutFace(int type){
        Battle b=field();
        assert b.deploy(0,type,1)==1;
        Unit u=b.units[0];
        place(u,30.5f,40.5f,0);
        u.assign(b.slot(10,40),MOVE,-1,false);
        // Trigger the tread phase wrap in either direction during the turn.
        u.turn=63.98f;
        float turn=0;
        for(int t=0;t<3*HZ;t++){
            run(b,1);
            assert u.x<=30.501f:NAME[type]+" started in the wrong direction";
            if(type==2){
                assert Math.abs(u.turn-u.pturn-wrap(u.hull-u.phull))<.00001f;
                turn+=u.turn-u.pturn;
            }
        }
        if(type==2)assert Math.abs(turn)>3;
    }
    static void crowd(){
        ArmorSpacingTest lane=new ArmorSpacingTest(true,false,28);
        for(int tick=0;tick<100*HZ&&lane.b.state==RUNNING;tick++){
            if(tick==50*HZ)lane.panel.extract();
            lane.tick();
            for(Unit u:lane.b.units)if(u!=null&&u.hp>0){
                float step=dist(u.x,u.y,u.px,u.py);
                assert step<=sq(SPEED[u.type]*SLACK/HZ):NAME[u.type]+" propelled by crowd";
            }
        }
        assert lane.closest>=2&&lane.b.withdrawal.recovered==lane.b.landed;
    }
    public static void main(String[] args){
        for(int k=0;k<MAX;k++){
            approach(k,false);aboutFace(k);
            if(k>=2)approach(k,true);
        }
        crowd();
        System.out.println("Forward/reverse braking, tread travel, planted feet, pivots and crowded passage passed.");
    }
}
