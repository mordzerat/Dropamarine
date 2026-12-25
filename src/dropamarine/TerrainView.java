package dropamarine;

import static dropamarine.InterfaceFont.Style.*;

import static dropamarine.Battle.*;
import static dropamarine.Canvas.*;
import static dropamarine.TacticalPanel.*;

/** A live inspection of the same clearance, cover and sight tests used by troops. */
final class TerrainView {
    static final int RANGE=22;
    private static int cursor(TacticalPanel p){
        float x=p.wx(p.mx),y=p.wy(p.my);
        if(!p.onMap()||x<0||y<0||x>=p.b.w||y>=p.b.h||!p.railed()&&p.mx>=TABS)return -1;
        return p.b.cell(x,y);
    }
    static int tint(Battle b,int q,int origin){
        if(!b.foot[q]&&!b.wide[q])return b.rock[q]?0xb9fa714f:0x99dd5c44;
        if(origin>=0&&b.foot[origin]&&b.foot[q]){
            float x=q%b.w+.5f,y=q/b.w+.5f,ox=origin%b.w+.5f,oy=origin/b.w+.5f;
            if(dist(x,y,ox,oy)<=RANGE*RANGE&&b.sight(ox,oy,x,y))
                return b.covered(x,y,ox,oy)?0xdcffca5b:0x8261e4da;
        }
        if(!b.wide[q])return 0x786baaf9;
        return b.foot[q]?0:0xadaea795;
    }
    static void draw(Canvas g,TacticalPanel p){
        Battle b=p.b;
        int origin=cursor(p);
        float z=p.zoom;
        int left=Math.max(0,(int)p.wx(0)),right=Math.min(b.w,1+(int)p.wx(1200));
        int top=Math.max(0,(int)p.wy(TOP)),bottom=Math.min(b.h,1+(int)p.wy(BOTTOM));
        g.fill(p.sx(0),p.sy(0),z*b.w,z*b.h,0x6504121e);
        // Merge adjacent cells on each scanline, even at overview zoom.
        for(int y=top;y<bottom;y++){
            int start=left,color=0;
            for(int x=left;x<=right;x++){
                int next=x==right?0:tint(b,b.slot(x,y),origin);
                if(next==color)continue;
                if(color!=0)g.fill(p.sx(start),p.sy(y),(x-start)*z,z,color);
                color=next;start=x;
            }
        }
        if(origin>=0){
            float x=p.sx(origin%b.w+.5f),y=p.sy(origin/b.w+.5f);
            float r=Math.max(5,z*.56f);
            Theater.corners(g,x-r,y-r,2*r,2*r,WHITE);
        }
    }
    static String label(Battle b,int q){
        if(q<0)return "Point at the map";
        if(b.rock[q])return (b.world.biome()==0||b.world.biome()==6?"Wooded ridge":"Rock")+
            "   /   Blocks sight and movement";
        if(b.inside[q]!=null)return b.foot[q]?"Interior   /   Infantry only":"Interior   /   Blocked";
        if(!b.foot[q])return b.wide[q]?"Armor can pass":"Blocked";
        return b.wide[q]?"Open   /   Infantry and armor":"Narrow   /   Infantry only";
    }
    static void legend(Canvas g,TacticalPanel p){
        if(p.noticeTime>0||p.my>=BOTTOM)return;
        float y=p.my>495?TOP+43:BOTTOM-58;
        g.panel(329,y,542,50);
        g.shortcut("Terrain [T]",391,y+5,TEXT);
        g.text(label(p.b,cursor(p)),461,y+5,BODY,TEXT);
        g.text("Blocked",345,y+27,BODY,RED);
        g.text("Infantry only",425,y+27,BODY,0xff92beff);
        g.text("Visible from cursor",550,y+27,BODY,CYAN);
        g.text("Cover vs cursor",723,y+27,BODY,GOLD);
    }
}
