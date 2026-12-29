package dropamarine;

import static dropamarine.Battle.*;
import dropamarine.Command.Squad;

/** Pick a shoulder of the first ridge across the line of advance. The
 * movement solver still owns the route through roads, doors and rubble. */
final class Flank {
    record Route(int via,int ridge){}

    static Route choose(Battle b,Squad s,int dest){
        if(dest<0||s.members.isEmpty())return null;
        Unit lead=s.leader();
        float tx=dest%b.w+.5f,ty=dest/b.w+.5f;
        float length=(float)Math.sqrt(dist(lead.x,lead.y,tx,ty));
        if(length<13)return null;
        float dx=(tx-lead.x)/length,dy=(ty-lead.y)/length;
        Feature ridge=null;
        float along=length,radius=0;
        for(Feature f:b.features){
            if(!f.rocks()||!b.rock[b.slot(f.x(),f.y())])continue;
            float x=f.x()-lead.x,y=f.y()-lead.y;
            float forward=x*dx+y*dy;
            if(forward<4||forward>length-3||forward>=along)continue;
            // Project the footprint onto the cross-axis, including vehicle clearance.
            float r=(float)Math.sqrt(sq(f.rx()*dy)+sq(f.ry()*dx));
            if(Math.abs(y*dx-x*dy)>r+(s.armor?1.5f:.5f))continue;
            ridge=f;along=forward;radius=r;
        }
        if(ridge==null)return null;

        // Only react to weapons seen on the approach or heard firing recently.
        // A silent ambush behind the ridge should still get the first shot.
        Unit[] threats=new Unit[24];
        int n=0;
        for(Unit u:b.units){
            if(u==null||u.hp<=0||u.team==s.team||dist(u.x,u.y,ridge.x(),ridge.y())>sq(radius+22))continue;
            if(b.tick-u.fired>4*HZ&&!b.sight(lead.x,lead.y,u.x,u.y))continue;
            threats[n++]=u;
            if(n==threats.length)break;
        }

        int start=b.cell(lead.x,lead.y);
        int[] remaining=b.path(dest,s.armor).d;
        int direct=remaining[start];
        if(direct<0)return null;
        // Score a close pass and a wider hook on each side. Place the waypoint
        // beyond the shoulder since units blend back into their final route
        // when within seven cells of the waypoint.
        float best=Float.MAX_VALUE;
        int via=-1;
        float exit=Math.min(length-along-1,6);
        int marker=b.slot(ridge.x(),ridge.y()),balance=0;
        for(Squad other:b.command.squads){
            if(other==s||other.team!=s.team||other.flank==null||other.flank.ridge()!=marker)continue;
            int q=other.flank.via();
            float x=q%b.w+.5f-ridge.x(),y=q/b.w+.5f-ridge.y();
            balance+=y*dx-x*dy>0?1:-1;
        }
        for(int side=-1;side<=1;side+=2){
            // Split adjacent squads unless the alternative is heavily exposed.
            float bias=balance==0?(side==((s.id&1)==0?1:-1)?0:4):side*balance>0?10:0;
            for(int j=0;j<6;j++){
                float offset=side*(radius+(s.armor?3:2)+(j%2)*4);
                float advance=exit-(j/2)*3;
                float px=ridge.x()+dx*advance-dy*offset,py=ridge.y()+dy*advance+dx*offset;
                if(px<2||px>=b.w-2||py<2||py>=b.h-2)continue;
                int q=b.cell(px,py);
                if(!b.open(q,s.armor)||b.inside[q]!=null||remaining[q]<3)continue;
                float x=q%b.w+.5f,y=q/b.w+.5f;
                float approach=(float)Math.sqrt(dist(lead.x,lead.y,x,y));
                if(approach<9||approach+remaining[q]>direct+22)continue;
                float score=approach+remaining[q]+bias+(exit-advance)*.6f;
                float backX=(lead.x-x)*4/approach,backY=(lead.y-y)*4/approach;
                for(int i=0;i<n&&score<best;i++){
                    Unit u=threats[i];
                    float danger=exposure(b,s.armor,u,x,y);
                    danger+=exposure(b,s.armor,u,x+backX,y+backY);
                    danger+=exposure(b,s.armor,u,x+2*backX,y+2*backY);
                    score+=danger;
                }
                if(score<best){best=score;via=q;}
            }
        }
        if(via<0)return null;
        // Build just the winning approach field for the entire squad. Reject
        // detours that would wind back through a walled block on the way out.
        int first=b.path(via,s.armor).d[start];
        if(first<0||first+remaining[via]>direct+24)return null;
        return new Route(via,marker);
    }

    private static float exposure(Battle b,boolean armor,Unit u,float x,float y){
        float range=u.arm.range;
        if(u.extra!=null&&(u.extra.kind!=Weapon.MISSILE||armor&&u.ordnance>0))
            range=Math.max(range,u.extra.range);
        float d=dist(x,y,u.x,u.y);
        if(d>sq(range+3)||!b.sight(u.x,u.y,x,y))return 0;
        float cost=u.type>=2?12:armor&&u.type==0?2:6;
        if(d>sq(range))cost*=.45f;
        if(!armor&&b.covered(x,y,u.x,u.y))cost*=COVER;
        return cost;
    }
}
