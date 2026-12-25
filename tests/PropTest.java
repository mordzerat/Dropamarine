package dropamarine;

import java.util.*;
import java.util.stream.IntStream;
import static dropamarine.Battle.*;
import static dropamarine.Scenery.*;

/** Objects on the map are solid, breakable and worth hiding behind, and never wall anything in. */
public class PropTest {
    /** An empty range with its scenery stripped, so that each check places its own objects. */
    static Battle range(){
        Battle b=MotionTest.field();
        new Theater(b);
        for(FloorPlan plan:List.copyOf(b.plans))b.collapse(plan);
        Arrays.fill(b.blocks,0);Arrays.fill(b.soft,(byte)0);
        b.scenery.props.clear();b.scenery.district.blocks.clear();b.clearances();
        return b;
    }
    static Prop put(Battle b,int kind,int x,int y,int turn){
        Prop p=new Prop();
        int w=turn==0?WIDE[kind]:DEEP[kind],h=turn==0?DEEP[kind]:WIDE[kind];
        p.kind=kind;p.turn=turn;p.x=p.px=x+w*.5f;p.y=p.py=y+h*.5f;p.angle=p.pangle=turn*1.5707963f;
        p.hp=TOUGH[kind];p.reach=(WIDE[kind]-1)*.5f;p.color=-1;p.cells=new int[w*h];
        for(int i=0;i<w*h;i++){
            int q=p.cells[i]=b.slot(x+i%w,y+i/w);
            if(SOLID[kind])b.blocks[q]=-1;else b.soft[q]=1;
        }
        b.scenery.props.add(p);b.clearances();
        return p;
    }
    static Unit unit(Battle b,int team,int type,float x,float y){
        b.reserve[1][type]=team;
        assert b.deploy(team,type,1)==1;
        Unit u=null;
        for(Unit v:b.units)if(v!=null&&(u==null||v.id>u.id))u=v;
        MotionTest.place(u,x,y,0);
        return u;
    }
    static void run(Battle b,int ticks){for(int i=0;i<ticks;i++){MotionTest.run(b,1);b.scenery.tick();}}
    static void layout(int seed){
        Battle b=BattleTest.make(3+seed%7,500+seed,2000);
        new Theater(b);
        int solid=0,soft=0;
        boolean[] taken=new boolean[b.blocks.length];
        for(Prop p:b.scenery.props)for(int q:p.cells){
            assert !taken[q]:"objects overlap at "+q%b.w+", "+q/b.w;
            taken[q]=true;
            if(p.kind>=0&&SOLID[p.kind]){solid++;assert b.blocks[q]==-1;}
            else{soft++;assert b.soft[q]!=0&&b.blocks[q]==0;}
        }
        assert solid>200&&soft>200:solid+" "+soft;
        for(boolean big:new boolean[]{true,false}){
            int[] d=b.new Field(b.slot(5,b.h/2),big).d;
            int clear=0,cut=0;
            for(int q=0;q<d.length;q++)if(b.blocks[q]==0&&b.soft[q]==0){clear++;if(d[q]<0)cut++;}
            // Armor keeps a cell away from anything solid, infantry gets nearly everywhere.
            assert cut<clear*(big?.42f:.05f):seed+" "+big+" "+cut+" of "+clear;
            for(Base a:b.bases)assert d[b.approach(a)]>=0&&d[b.slot(a.x+a.w+2,a.y)]>=0;
        }
    }
    static void obstacles(){
        // A wall right across the way stops armor until it is shot down.
        Battle b=range();
        Prop wall=put(b,WALL,40,30,1);
        Unit tank=unit(b,0,2,34.5f,31.5f);
        tank.assign(b.slot(50,31),MOVE,-1,false);
        for(int i=0;i<400;i++){run(b,1);assert b.blocks[b.cell(tank.x,tank.y)]==0;}
        assert b.cell(tank.x,tank.y)==b.slot(50,31)&&wall.down<0:"tank at "+tank.x;
        b.noises.clear();
        b.scenery.impact(40.5f,31.5f);b.scenery.tick();
        assert wall.down>=0&&b.blocks[b.slot(40,31)]==0&&b.wide[b.slot(40,31)];
        assert b.noises.size()==1&&b.noises.get(0).kind()==Weapon.BURST:"expected only the shell impact";
        // Sandbags: infantry walks round, a tank goes straight over and flattens them.
        b=range();
        List<Prop> bags=new ArrayList<>();
        for(int i=0;i<3;i++)bags.add(put(b,BAGS,40,27+3*i,1));
        Unit marine=unit(b,0,0,36.5f,31.5f);
        marine.assign(b.slot(46,31),MOVE,-1,false);
        for(int i=0;i<300;i++){run(b,1);assert b.soft[b.cell(marine.x,marine.y)]==0:"marine inside sandbags";}
        assert b.cell(marine.x,marine.y)==b.slot(46,31);
        for(Prop p:bags)assert p.down<0;
        tank=unit(b,0,2,34.5f,31.5f);
        tank.assign(b.slot(46,31),MOVE,-1,false);run(b,200);
        assert bags.get(1).down>=0&&b.open(b.slot(40,31),false):"tank did not crush the sandbags";
    }
    static void fuel(){
        Battle b=range();
        Prop first=put(b,FUEL,40,30,0),second=put(b,FUEL,43,30,0),far=put(b,FUEL,60,30,0);
        Unit near=unit(b,1,0,42.5f,33.5f),safe=unit(b,1,0,50.5f,31);
        b.scenery.impact(41,31);
        run(b,2);assert first.down<0:"no fuse";
        b.noises.clear();
        int flashes=b.scenery.burst;
        run(b,30);
        assert first.down>=0&&second.down>first.down&&far.down<0:"chain reaction";
        assert b.scenery.burst==flashes+4:"expected two flashes per fuel tank";
        assert b.noises.stream().filter(s->s.kind()==Weapon.FUEL).count()==2;
        assert b.noises.stream().noneMatch(s->s.kind()==Weapon.BLAST):"generic blast doubled the fuel sound";
        assert near.hp<=0&&safe.hp==HP[0];
    }
    static void cover(){
        int[] left=new int[2];
        for(int k=0;k<2;k++){
            Battle b=range();
            if(k==1)put(b,BAGS,41,30,1);
            Unit v=unit(b,0,0,40.5f,31.5f),u=unit(b,1,0,45.5f,31.5f);
            v.hp=u.hp=100000;v.delay=99999;u.delay=0;
            for(int i=0;i<300;i++){run(b,1);v.delay=99999;}
            left[k]=100000-v.hp;
        }
        assert left[1]>0&&left[1]<left[0]*.75f:"cover "+Arrays.toString(left);
        // A trooper under fire in the open steps behind the nearest crate.
        Battle b=range();
        put(b,CRATES,41,33,0);
        Unit v=unit(b,0,0,40.5f,31.5f),u=unit(b,1,0,45.5f,33.5f);
        v.hp=u.hp=100000;run(b,150);
        assert b.covered(v.x,v.y,u.x,u.y)&&v.shielded:"stayed in the open at "+v.x+", "+v.y;
        System.out.printf("Sandbags stop %d%% of small arms damage%n",100-100*left[1]/left[0]);
    }
    /** Cars keep apart before the landing and all through a battle, and they still get somewhere. */
    static void traffic(int n){
        TacticalPanel p=Scenarios.panel(n%4,n/4);
        Scenery s=p.b.scenery;
        List<Prop> cars=new ArrayList<>();
        for(Prop a:s.props)if(a.kind==CAR)cars.add(a);
        assert s.cars.size()>=8:"empty roads "+s.cars.size();
        Map<Prop,Float> went=new HashMap<>();
        for(int i=0;i<5400;i++){
            if(i==3600)p.deploy();
            if(i<3600)s.idle(1f/60);
            else{
                if(i==3601)for(Unit u:p.b.units)if(u!=null&&u.team==0)u.assign(p.b.approach(p.b.bases.get(u.id%p.b.bases.size())),ATTACK_MOVE,-1,false);
                p.b.step();
            }
            for(Prop a:s.cars){
                if(a.down>=0)continue;
                went.merge(a,Math.abs(a.pace)/60,Float::sum);
                for(Prop c:cars)if(a!=c&&dist(a.x,a.y,c.x,c.y)<4){
                    float room=Scenery.room(a,c);
                    assert room>.6f:"cars "+room+" apart at "+a.x+", "+a.y+" step "+i+" drill "+n+(c.route==null?" parked":"");
                }
            }
        }
        double mean=went.values().stream().mapToDouble(v->v).average().orElse(0);
        int still=0;for(Prop a:s.cars)if(went.getOrDefault(a,0f)<3)still++;
        System.out.printf("Traffic %d: %d cars, %.0f cells each on average, %d hardly moved%n",n,s.cars.size(),mean,still);
        assert mean>20&&still<=s.cars.size()/5;
    }
    /** Sizes relative to one another. */
    static void scale(){
        Battle b=Scenarios.battle(0,0);
        new Theater(b);
        float tank=2.5f*RADIUS[2];
        assert 2*RADIUS[0]<.2f*tank;
        for(Base a:b.bases)assert 2*a.w>4*tank;
        Base port=b.bases.get(1);
        assert 2*port.wide>25*tank&&WIDE[CRASH]>=5*tank;
        for(District.Block a:b.scenery.district.blocks)assert 2*a.radius()>=3*tank*.99f:a.radius();
    }
    public static void main(String[] args){
        IntStream.range(0,60).parallel().forEach(PropTest::layout);
        IntStream.range(0,12).parallel().forEach(PropTest::traffic);
        obstacles();fuel();cover();scale();
        System.out.println("Traffic, obstacles, crushing, fuel, cover, open routes and scale passed.");
    }
}
