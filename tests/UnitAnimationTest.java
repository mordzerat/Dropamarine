package dropamarine;

import static dropamarine.Battle.*;

/** Geometry checks for sprite layers, recoil, reversal and loaded racks. */
public class UnitAnimationTest extends Canvas {
    int count,loaded;
    float center;
    long signature;
    @Override void quad(float x,float y,float w,float h,float a,int u,int v,int sw,int sh,int color){
        assert Float.isFinite(x+y+w+h+a)&&w>0&&h>0;
        assert u>=0&&u+sw<=2048&&v>=0&&v%2048+sh<=2048;
        signature=signature*31+Float.floatToIntBits(x)+Float.floatToIntBits(y)+v+color;
        if(v==18432+62&&color==0xffffedd2)loaded++;
        center+=x+w/2;
        count++;
    }
    long draw(TacticalPanel p,Unit u){
        count=loaded=0;signature=0;center=0;
        p.unit(this,u,400,300,p.zoom*RADIUS[u.type],.5f);
        assert count>0;
        return signature;
    }
    void cycle(){
        TacticalPanel panel=Scenarios.panel(0,0);
        panel.zoom=64;
        panel.b.tick=30;
        for(int k=0;k<MAX;k++){
            Unit u=new Unit();
            u.type=k;u.arm=Weapon.main(k,0);u.extra=Weapon.extra(k);
            u.hp=HP[k];u.fired=29;u.pace=SPEED[k];
            for(int i=-32;i<32;i++){
                u.team=i&1;
                u.pangle=u.angle=u.phull=u.hull=i*TacticalPanel.NOTCH/2;
                u.ride=i/8f;u.pride=u.ride-.03f;
                if(u.extra!=null)u.ordnance=u.extra.capacity;
                long paused=draw(panel,u);
                assert paused==draw(panel,u);
                if(k==3){
                    for(int n=0;n<=u.extra.capacity;n++){
                        u.ordnance=n;draw(panel,u);
                        assert loaded==n;
                    }
                }
                if(k==4){u.ordnance=0;assert draw(panel,u)!=paused;}
                if(k==2){
                    // The recoiling barrel is separate, the turret ring stays put.
                    int layers=count;
                    u.fired=-999;u.fired2=29;
                    draw(panel,u);assert count==layers-1;
                    u.fired=29;
                }
            }
        }
    }
    void reverse(){
        float turn=(float)Math.PI/16;
        for(int side:new int[]{-1,1}){
            float phase=UnitPose.track(.5f,turn,side);
            assert Math.abs(phase-(.5f-side*.25f))<.0001f;
            assert Math.abs(phase-UnitPose.track(64.5f,turn+(float)(20*Math.PI),side))<.0001f;
        }
        var panel=Scenarios.panel(0,0);
        Unit tank=new Unit();tank.type=2;tank.pace=SPEED[2];
        UnitPose pose=new UnitPose();
        for(int dir:new int[]{1,-1}){
            center=count=0;tank.speed=dir*tank.pace;
            pose.dust(this,panel,tank,0,0,35,.5f);
            assert count==2&&dir*center<0;
        }
    }
    public static void main(String[] args){
        Weapon gun=Weapon.ALL[6];
        assert UnitPose.recoil(gun,0)==0&&UnitPose.recoil(gun,12)==0;
        assert UnitPose.recoil(gun,1)>UnitPose.recoil(gun,5);
        assert UnitPose.recoil(Weapon.ALL[12],1)==0;
        var check=new UnitAnimationTest();
        check.cycle();check.reverse();
        System.out.println("Animated headings, pause stability, loaded pods, barrel recoil, counter-rotating tracks and reverse dust passed.");
    }
}
