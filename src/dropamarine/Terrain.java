package dropamarine;

import java.util.Random;
import static dropamarine.Battle.*;

/** Broken ridges screen the approaches, with smaller pieces of cover on their flanks. */
final class Terrain {
    private Terrain(){}

    // Each slice shares a spine with the next one. Taper the tips and shift
    // the two shoulders independently so the outline has usable firing pockets.
    static boolean contains(Feature f,int x,int y){
        int i=x-f.x(),j=y-f.y();
        if(!f.rocks()||i< -f.rx()||i>=f.rx()||j< -f.ry()||j>=f.ry())return false;
        int seed=73*f.x()+151*f.y()+17*f.rx()+47*f.ry();
        boolean across=f.rx()>f.ry()||f.rx()==f.ry()&&(seed&1)==0;
        int along=across?i:j;
        float u=(along+.5f)/(across?f.rx():f.ry());
        float v=((across?j:i)+.5f)/(across?f.ry():f.rx());
        float bend=((seed&2)==0?u:-u)*.32f+((seed&4)==0?.12f:-.12f)*(1-2*Math.abs(u));
        float edge=(float)Math.sqrt(1-u*u);
        int tooth=(seed+along*31)*(seed+along*13);
        float thickness=.80f+((tooth>>>(v<bend?5:10))&7)*.028f;
        if((seed&8)!=0&&Math.abs(u-.34f)<.16f)thickness*=.68f;
        return Math.abs(v-bend)<=edge*thickness;
    }

    static boolean place(Battle b,int x,int y,int rx,int ry){
        if(!b.vacant(x,y,rx,ry,4))return false;
        // On a station, keep the flanking routes around these footprints but
        // use enterable service buildings in place of natural ridges.
        if(b.world.station()){
            if(rx<3||ry<3)return false;
            b.features.add(new Feature(x,y,rx,ry,false));
            b.stamp(x,y,rx,ry,-1);
            return true;
        }
        Feature f=new Feature(x,y,rx,ry,true);
        b.features.add(f);
        for(int j=y-ry;j<y+ry;j++)for(int i=x-rx;i<x+rx;i++){
            if(!contains(f,i,j))continue;
            int p=b.slot(i,j);
            b.blocks[p]=-1;b.rock[p]=true;
        }
        return true;
    }

    static void populate(Battle b,Random r){
        int sites=b.bases.size();
        // Screen one flank of selected compounds. Leave the gates and both
        // ends of the ridge open for an armored push around the position.
        int direction=r.nextBoolean()?1:-1;
        for(int i=0;i<sites;i+=2){
            Base a=b.bases.get(i);
            int side=r.nextBoolean()?1:-1;
            int longAxis=6+r.nextInt(4);
            int x=a.x-a.wide-7,y=a.y+side*(a.deep-2);
            if(!place(b,x,y,3,longAxis))
                place(b,a.x-a.wide+3,a.y+side*(a.deep+7),longAxis,3);
        }
        // Preserve detached houses around the industrial districts.
        for(int i=0;i<10+sites*2;i++){
            Base a=b.bases.get(i%sites);
            int x=a.x+(r.nextBoolean()?1:-1)*(a.wide+8+r.nextInt(8));
            int y=a.y+r.nextInt(2*a.deep)-a.deep;
            if(!b.vacant(x,y,4,4,4))continue;
            b.features.add(new Feature(x,y,4,4,false));
            b.stamp(x,y,4,4,-1);
        }
        // A shared strike direction gives neighboring ridges a common grain.
        // Gaps between formations are wide enough for vehicle clearance.
        int budget=(b.w-ZONE-14)*(b.h-8)/1450;
        for(int i=0;i<budget*12&&budget>0;i++){
            int x=ZONE+r.nextInt(b.w-ZONE-14),y=r.nextInt(b.h);
            boolean ridge=i%3==0,vertical=(i%4==0)==(direction==1);
            int rx=ridge?6+r.nextInt(4):3+r.nextInt(4),ry=ridge?3:3+r.nextInt(3);
            if(vertical){int t=rx;rx=ry;ry=t;}
            if(!place(b,x,y,rx,ry))continue;
            budget--;
            if(i%2==0){
                int sign=r.nextBoolean()?1:-1;
                if(vertical)place(b,x+direction*2,y+sign*(ry+6),2,2);
                else place(b,x+sign*(rx+6),y+direction*2,2,2);
            }
        }
    }

    /** Peek past a shoulder. The central ray must still have a clear shot.
     * Open positions and shots from behind get no benefit. */
    static boolean shoulder(Battle b,float x,float y,float dx,float dy){
        float ax=x+.94f*dx,ay=y+.94f*dy;
        return b.rock[b.cell(ax-.83f*dy,ay+.83f*dx)]||b.rock[b.cell(ax+.83f*dy,ay-.83f*dx)];
    }
}
