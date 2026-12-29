package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;
import dropamarine.Command.Squad;

/** One local after-action report. Only a short string ever enters a campaign save. */
final class DefenseMemory {
    static final String KEY="$dropamarine_defenseIntel";
    private final List<Integer> blinds=new ArrayList<>(),opening=new ArrayList<>();
    private int patrol=-1,watch=-1,lane=-1;
    private int[] traffic;
    private Base priority;
    boolean active(){return priority!=null||lane>=0;}
    boolean priority(Battle b,Base a){return priority!=null&&priority==a;}
    String warning(){
        return priority==null?"Previous approach watched":"Watching "+priority.site.name();
    }
    private String prefix(Battle b,String owner){
        return "1:"+b.world.seed()+":"+b.w+":"+b.h+":"+owner+":";
    }
    void load(Battle b,String owner,Object data){
        String prefix=prefix(b,owner);
        if(!(data instanceof String value)||value.length()>512||!value.startsWith(prefix))return;
        String[] fields=value.substring(prefix.length()).split(":",-1);
        if(fields.length<3||fields.length>7)return;
        try{
            int y=Integer.parseInt(fields[1]);
            if(y< -1||y>=b.h)return;
            int[] cells=new int[fields.length-2];
            for(int i=0;i<cells.length;i++){
                int q=Integer.parseInt(fields[i+2]);
                if(q< -1||q>=b.w*b.h)return;
                cells[i]=q;
            }
            for(Base a:b.bases)if(("i"+a.site.id()).equals(fields[0]))priority=a;
            lane=y;patrol=cells[0];
            for(int i=1;i<cells.length;i++)if(cells[i]>=0)blinds.add(cells[i]);
        }catch(NumberFormatException ignored){} // Discard malformed or incompatible reports.
    }
    void observe(Battle b){
        if(b.tick%15!=0||b.withdrawal.active)return;
        if(traffic==null)traffic=new int[b.h];
        for(Unit u:b.units)if(u!=null&&u.hp>0&&u.team==0&&u.x>=ZONE+5&&u.x<ZONE+25)
            traffic[(int)u.y]++;
    }
    String record(Battle b,String owner){
        int y=-1,peak=0;
        if(traffic!=null)for(int j=2;j<b.h-2;j++){
            int weight=traffic[j-2]+traffic[j-1]+2*traffic[j]+traffic[j+1]+traffic[j+2];
            if(weight>peak){peak=weight;y=j;}
        }
        Base site=null;
        float best=0;
        for(int i=0;i<b.bases.size();i++){
            Base a=b.bases.get(i);
            float score=(b.raid!=null&&b.raid.secured(i)?4:0)+(a.taken?2:0)
                +Math.min(1,a.damage/a.max)+Math.max(0,1-a.capture);
            if(score>best){best=score;site=a;}
        }
        if(site==null&&y<0)return null;
        String id=site==null?"":"i"+site.site.id();
        String result=prefix(b,owner)+id+":"+y+":"+watch;
        for(int q:opening)result+=":"+q;
        return result;
    }
    float ambushScore(Battle b,int q){
        if(!active())return 0;
        for(int old:blinds)if(dist(old%b.w,old/b.w,q%b.w,q/b.w)<36)return -32;
        return lane<0?0:Math.max(0,6-Math.abs(q/b.w-lane)*.28f);
    }
    float patrolScore(Battle b,int q){
        if(!active())return 0;
        if(patrol>=0&&dist(patrol%b.w,patrol/b.w,q%b.w,q/b.w)<100)return -40;
        return lane<0?0:-.35f*Math.abs(q/b.w-lane);
    }
    // One short, crushable barricade. Works protects roads, doorways and reachability.
    void barricade(Works works){
        if(lane<0)return;
        Battle b=works.b;
        for(int j=0;j<=16;j++)for(int x=ZONE+20;x<Math.min(b.w-14,ZONE+40);x++){
            int y=lane-1+(j%2==0?j/2:-(j+1)/2);
            if(y<3||y>=b.h-5||!b.wide[b.slot(x,y+1)])continue;
            if(works.put(Scenery.BAGS,x,y,1)&&works.commit())return;
        }
    }
    void screen(Battle b,List<Squad> squads){
        if(b.tick>1||b.active[0]==0)return;
        for(Unit u:b.units)if(u!=null&&u.team==0&&u.hp>0&&u.x>=ZONE)return;
        Squad armor=null;
        for(Squad s:squads)if(s.team==1){
            if(s.ambush!=null&&opening.size()<4)opening.add(s.ambush.blind);
            if(s.phase==Command.Phase.INTERCEPT)watch=s.dest;
            if(armor==null&&s.armor&&s.phase==null&&s.members.stream().allMatch(u->u.x>=b.w-13&&u.fired<0))armor=s;
        }
        if(armor==null||lane<0||watch>=0)return;
        // Stage one existing section on the shoulder of the last approach.
        for(int side:new int[]{lane<b.h/2?1:-1,lane<b.h/2?-1:1}){
            for(int x=ZONE+31;x<Math.min(b.w-16,ZONE+50);x+=2){
                int y=lane+side*12;
                if(y<5||y>b.h-6)continue;
                int[] cells=new int[armor.members.size()];
                int count=0;
                for(int i=0;i<3&&count<cells.length;i++)for(int j=-1;j<=1&&count<cells.length;j++){
                    int q=b.slot(x+4*i,y+4*j);
                    if(!b.wide[q]||!b.foot[q]||!free(b,q))continue;
                    cells[count++]=q;
                }
                if(count<cells.length)continue;
                // Hold this road until a sector calls for relief. The usual
                // reserve planner can still move the section at first contact.
                armor.phase=Command.Phase.HOLD;armor.since=b.tick;
                armor.site=priority!=null?priority:b.bases.get(0);armor.dest=cells[0];
                for(int i=0;i<count;i++){
                    Unit u=armor.members.get(i);
                    u.x=u.px=cells[i]%b.w+.5f;u.y=u.py=cells[i]/b.w+.5f;
                    u.begin(cells[i],HOLD,-1);
                }
                return;
            }
        }
    }
    private boolean free(Battle b,int q){
        for(Unit u:b.units)if(u!=null&&u.hp>0&&
            dist(u.x,u.y,q%b.w+.5f,q/b.w+.5f)<sq(u.team==0?Math.max(25,u.arm.range+5):4))return false;
        return true;
    }
}
