package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;

/** Exercise real group orders with infantry around the tracks. Record nearest
 * neighbors, since a widely spread pair can hide a pileup in an average. */
public class ArmorSpacingTest {
    static final int TANKS=8,FOOT=36;
    final Battle b=new Battle(new World("Gate",5,9,0,10,List.of(new Site("population","HQ",0,false))),
        200,200,20,new int[MAX],1);
    final TacticalPanel panel=new TacticalPanel(b,null);
    final List<Unit> armor=new ArrayList<>();
    final int[] movingGaps=new int[101];
    final boolean breach,attack;
    final int offset;
    int samples;
    float closest=Float.MAX_VALUE,jump;

    static void unload(){
        Battle b=new Battle(new World("Landing",4,91,0,10,List.of(new Site("population","HQ",0,false))),
            300,500,30,new int[MAX],1);
        assert b.deploy(0,2,25)==25;
        b.waveUnits=0;
        assert b.deploy(0,2,10)==10;
        assert b.deploy(0,3,4)==4;
        assert b.deploy(0,4,3)==3;
        float minimum=Float.MAX_VALUE;
        for(Unit u:b.units)if(u!=null){
            assert u.x<ZONE&&b.wide[b.cell(u.x,u.y)];
            for(Unit v:b.units)if(v!=null&&v.id<u.id){
                float gap=(float)Math.sqrt(dist(u.x,u.y,v.x,v.y));
                minimum=Math.min(minimum,gap);
                assert gap>=2.65f&&gap>=RADIUS[u.type]+RADIUS[v.type]:"Overlapping landings "+gap;
            }
        }
        System.out.printf("Two waves on one pad: %d hulls, closest centers %.2f cells%n",b.active[0],minimum);
    }

    ArmorSpacingTest(boolean breach,boolean attack,int offset){
        this.breach=breach;this.attack=attack;this.offset=offset;
        for(FloorPlan plan:List.copyOf(b.plans))b.collapse(plan);
        Arrays.fill(b.blocks,0);Arrays.fill(b.soft,(byte)0);b.features.clear();b.scenery=null;
        b.raid=new Raid(1,false);b.raid.add(0,"Shipment");
        if(breach){
            // Only the central row is wide enough for a tank to cross.
            for(int y=0;y<b.h;y++)if(y<59||y>61)
                for(int x=50;x<54;x++)b.blocks[b.slot(x,y)]=-1;
        }
        if(attack){
            Base target=new Base(new Site("mining","Mining",0,false),82,60,5,5,13,13);
            target.hp=1000000; // Keep a firing line in action for the duration.
            b.bases.set(0,target);
            b.stamp(target.x,target.y,target.w,target.h,1);
            new FloorPlan(b,target.x,target.y,target.w,target.h);
        }
        b.clearances();
        assert b.deploy(0,2,TANKS)==TANKS;
        if(!breach)assert b.deploy(0,3,2)==2;
        assert b.deploy(0,0,FOOT)==FOOT;
        int foot=0;
        for(Unit u:b.units)if(u!=null){
            if(u.type>=2){
                int i=armor.size();
                MotionTest.place(u,37.5f-4*(i/4),54.5f+4*(i%4)+offset,0);
                armor.add(u);u.selected=true;
            }else{
                MotionTest.place(u,39.5f+.6f*(foot/6),58.5f+.6f*(foot%6)+offset,0);foot++;
                // Stay outside the capture radius while armor is shelling the mine.
                u.assign(b.slot(attack?68:74,60),MOVE,-1,false);
            }
        }
        b.index();
        panel.order(attack?82.5f:76.5f,60.5f,-1,false,attack);
    }
    void tick(){
        b.step();
        for(Unit u:armor){
            if(u.x<ZONE)continue;
            assert b.wide[b.cell(u.x,u.y)]:"vehicle in wall";
            jump=Math.max(jump,(float)Math.sqrt(dist(u.x,u.y,u.px,u.py))*HZ/SPEED[u.type]);
            float range=Float.MAX_VALUE;
            for(Unit v:armor)if(v!=u&&v.x>=ZONE)range=Math.min(range,dist(u.x,u.y,v.x,v.y));
            if(range==Float.MAX_VALUE)continue;
            float gap=(float)Math.sqrt(range);
            closest=Math.min(closest,gap);
            if(u.pace>.3f){
                movingGaps[Math.min(100,Math.round(gap*10))]++;
                samples++;
            }
        }
    }
    boolean run(){
        for(int i=0;i<(breach?50:36)*HZ;i++)tick();
        float[] gaps=new float[armor.size()];
        int arrived=0,fired=0;
        for(int i=0;i<armor.size();i++){
            Unit u=armor.get(i);
            float nearest=Float.MAX_VALUE;
            for(Unit v:armor)if(v!=u)nearest=Math.min(nearest,dist(u.x,u.y,v.x,v.y));
            gaps[i]=(float)Math.sqrt(nearest);
            if(u.x>60&&Math.abs(u.y-60)<16)arrived++;
            if(u.rounds>0)fired++;
            if(Boolean.getBoolean("armor.diagnostic"))System.out.printf("%d  %.1f %.1f  goal %d,%d via %d,%d order %d  %.2f pace, %.2f angle, %d shots%n",
                u.id,u.x,u.y,u.goal%b.w,u.goal/b.w,u.via%b.w,u.via/b.w,u.order,u.pace,u.hull,u.rounds);
        }
        Arrays.sort(gaps);
        float median=gaps[gaps.length/2];
        if(breach){
            panel.extract();
            int deadline=b.tick+b.withdrawal.remaining;
            while(b.tick<deadline&&b.state==RUNNING)tick();
        }
        int movingMedian=0;
        for(int half=(samples+1)/2;half>movingGaps[movingMedian];movingMedian++)half-=movingGaps[movingMedian];
        System.out.printf("Armor %s: %d/%d reached, %d fired, %.2f min / %.1f median rolling, %.2f min / %.2f median settled, %.2fx peak speed%s%n",
            attack?"fire":offset!=0?"diagonal breach":breach?"breach":"halt",arrived,armor.size(),fired,closest,movingMedian*.1f,
            gaps[0],median,jump,breach?", "+b.withdrawal.recovered+"/"+b.landed+" evacuated":"");
        return arrived==armor.size()&&(!attack||fired>=TANKS)&&closest>=2&&movingMedian>=25&&gaps[0]>=2.1f
            &&median>=(breach?2.4f:2.65f)&&jump<=1.6f&&(!breach||b.withdrawal.recovered==b.landed);
    }
    public static void main(String[] args){
        boolean halt=new ArmorSpacingTest(false,false,0).run();
        boolean fire=new ArmorSpacingTest(false,true,0).run();
        boolean breach=new ArmorSpacingTest(true,false,0).run();
        // An oblique approach changes the queue order, bringing two columns
        // nose to nose as they merge back into the gap on extraction.
        boolean diagonal=new ArmorSpacingTest(true,false,28).run();
        unload();
        assert halt&&fire&&breach&&diagonal:"armor spacing and progress";
    }
}
