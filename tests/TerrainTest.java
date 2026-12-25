package dropamarine;

import java.util.Arrays;
import static dropamarine.Battle.*;

/** One footprint for the terrain art, sight rays, infantry and heavy vehicles. */
public class TerrainTest {
    static void layouts(){
        int ridges=0,small=0;
        for(int seed=0;seed<12;seed++){
            Battle b=Scenarios.battle(seed%4,seed);
            Battle other=Scenarios.battle(seed%4,seed);
            assert b.features.equals(other.features)&&Arrays.equals(b.rock,other.rock);
            Theater city=new Theater(b);
            int links=0;
            for(var road:city.roads){
                if(road.index()==1)links++;
                assert dist(road.x(),road.y(),road.ex(),road.ey())>0;
                for(int k=0;k<=4;k++){
                    float f=k*.25f;
                    int q=b.cell(road.x()+f*(road.ex()-road.x()),road.y()+f*(road.ey()-road.y()));
                    assert b.blocks[q]==0:"Road collides with a structure on "+seed+" "+road;
                }
            }
            assert links==b.bases.size()+3;
            boolean[] expected=new boolean[b.rock.length];
            for(Feature f:b.features)if(f.rocks()){
                int area=0;
                for(int y=f.y()-f.ry();y<f.y()+f.ry();y++)for(int x=f.x()-f.rx();x<f.x()+f.rx();x++){
                    if(!Terrain.contains(f,x,y))continue;
                    int p=b.slot(x,y);
                    assert !expected[p]&&b.blocks[p]==-1&&!b.foot[p]&&!b.wide[p]&&b.inside[p]==null;
                    expected[p]=true;
                    area++;
                }
                assert area>0&&area<4*f.rx()*f.ry():f;
                if(Math.max(f.rx(),f.ry())>=6)ridges++;
                if(Math.min(f.rx(),f.ry())==2)small++;
            }
            assert Arrays.equals(expected,b.rock):"cleared road still blocked";
            for(Base a:b.bases)assert b.foot[b.approach(a)]&&b.wide[b.approach(a)];
        }
        assert ridges>0&&small>0;
    }
    static void traverse(int type){
        Battle b=MotionTest.field();
        assert Terrain.place(b,53,58,3,8);
        b.clearances();
        assert !b.sight(35.5f,58.5f,70.5f,58.5f)&&!b.sight(70.5f,58.5f,35.5f,58.5f);
        assert !b.clear(35.5f,58.5f,70.5f,58.5f,type>=2);
        int here=b.slot(44,58),far=b.slot(63,58),ridge=b.slot(53,58);
        assert TerrainView.label(b,ridge).contains("Blocks sight");
        assert TerrainView.tint(b,far,here)==TerrainView.tint(b,far,-1);
        assert TerrainView.tint(b,b.slot(47,58),here)!=TerrainView.tint(b,b.slot(47,58),-1);
        assert b.deploy(0,type,1)==1;
        Unit u=b.units[0];
        MotionTest.place(u,35.5f,58.5f,0);
        int goal=b.slot(70,58);
        u.assign(goal,MOVE,-1,false);
        for(int i=0;i<40*HZ&&u.order==MOVE;i++){
            MotionTest.run(b,1);
            assert b.open(b.cell(u.x,u.y),type>=2);
        }
        assert b.cell(u.x,u.y)==goal:"failed to flank, unit "+type;
    }
    static void shoulders(){
        Battle b=PropTest.range();
        assert Terrain.place(b,53,58,3,8);
        b.clearances();
        // Peek along the top of a spur, protected from the east but exposed
        // to anyone coming up from the west.
        boolean corner=false;
        for(float y=49.5f;y<67;y++)for(float x=49.5f;x<57;x++){
            if(!b.foot[b.cell(x,y)]||!b.sight(x,y,68,y)||!b.sight(x,y,35,y))continue;
            if(b.coverScore(x,y,68,y)>0&&!b.covered(x,y,35,y))corner=true;
        }
        assert corner;
        // A solid prop in the open corner of the bounding box must survive.
        int neighbor=b.slot(50,50);
        assert !b.rock[neighbor];
        b.blocks[neighbor]=-1;
        for(int i=0;i<6;i++)b.scenery.impact(53,58);
        b.scenery.tick();
        assert b.features.isEmpty()&&b.sight(35,58,70,58)&&b.clear(35,58,70,58,true);
        assert b.blocks[neighbor]==-1;
        for(boolean blocked:b.rock)assert !blocked;
    }
    public static void main(String[] args){
        layouts();
        shoulders();
        traverse(0);traverse(2);traverse(4);
        System.out.println("Terrain footprints, crossfire, shoulder cover, demolition and flanking passed.");
    }
}
