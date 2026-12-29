package dropamarine;

import org.lwjgl.input.Keyboard;
import static dropamarine.Battle.*;
import static dropamarine.Canvas.*;
import static dropamarine.FleetSupport.*;
import static dropamarine.InterfaceFont.Style.*;

/** Fleet orders share the lower command bar. Target positions are world coordinates. */
final class SupportUI {
    boolean open,aiming;
    Task selected;
    float ax,ay;
    static int texture(Battle b,Ship ship){return SITES+b.bases.size()+ship.index*2;}
    static int shortcut(Task t){
        return switch(t){
            case AIR -> Keyboard.KEY_C;
            case FIRE -> Keyboard.KEY_O;
            case JAM -> Keyboard.KEY_J;
            case SMOKE -> Keyboard.KEY_S;
            case DROP -> Keyboard.KEY_D;
        };
    }
    void close(){open=aiming=false;selected=null;}
    void toggle(TacticalPanel p){
        if(open){close();return;}
        if(p.planning||p.ask||p.extracting()||!p.b.started||p.b.state!=RUNNING)return;
        p.breaching=p.attack=p.drag=p.mapDrag=p.grab=p.survey=false;
        p.noticeTime=0;open=true;
    }
    void key(TacticalPanel p,int k){
        for(var t:TASKS)if(k==shortcut(t))choose(p,t);
    }
    private void choose(TacticalPanel p,Task t){
        var f=p.b.support;
        String reason=f.blocked(p.b,t,f.source(t,p.b.tick));
        aiming=false;selected=null;
        if(reason!=null){p.refuse(reason);return;}
        selected=t;p.noticeTime=0;
    }
    private boolean field(TacticalPanel p){
        return p.onMap()&&(!p.railed()||p.mx>=194&&p.mx<1006)
            &&(p.railed()||p.mx<TacticalPanel.TABS||p.my<TacticalPanel.TOP+8||
            p.my>=TacticalPanel.TOP+8+p.tab()*(p.b.bases.size()+1));
    }
    void click(TacticalPanel p,boolean shift){
        for(var t:TASKS)if(p.press(224+160*t.ordinal(),575,157,95)){choose(p,t);return;}
        if(p.press(1028,575,159,30)){close();return;}
        if(p.press(1028,609,159,28)){p.paused=!p.paused;return;}
        if(p.press(1028,641,159,29)){p.fast=!p.fast;return;}
        if(!field(p))return;
        if(selected==null){p.refuse("Choose a support order first");return;}
        ax=p.wx(p.mx);ay=p.wy(p.my);
        if(selected==Task.AIR){aiming=true;return;}
        dispatch(p,0,shift);
    }
    private float angle(TacticalPanel p){
        float dx=p.wx(p.mx)-ax,dy=p.wy(p.my)-ay;
        return (dx*dx+dy*dy)*sq(p.zoom)<36?0:(float)Math.atan2(dy,dx);
    }
    void release(TacticalPanel p,boolean shift){
        aiming=false;
        if(field(p))dispatch(p,angle(p),shift);
    }
    private void dispatch(TacticalPanel p,float angle,boolean repeat){
        var f=p.b.support;
        String reason=f.call(p.b,selected,ax,ay,angle);
        if(reason!=null){p.refuse(reason);return;}
        p.sound("ui_right_click_command_given");
        var order=f.missions.get(f.missions.size()-1);
        p.log(cut(order.ship.hull.name(),24)+"  /  "+selected.title,CYAN);
        p.ping(ax,ay,CYAN);
        p.noticeTime=0;
        if(!repeat||f.blocked(p.b,selected,f.source(selected,p.b.tick))!=null)close();
    }
    void button(Canvas g,TacticalPanel p){
        var b=p.b;var f=b.support;
        int ready=f.count(null,b.tick);
        String status=f.ships.isEmpty()?"No support ships":ready+" / "+f.ships.size()+" ships ready";
        g.btn(829,624,168,38,"",false,false);
        g.shortcut("Fleet support [B]",913,625,TEXT);
        g.center(status,913,643,BODY,ready==0?MUTED:CYAN);
    }
    private String help(Task t,Ship ship){
        return switch(t){
            case AIR -> (ship!=null&&ship.bomber?"Bombing run":"Strafing run")+" across the marked lane. Drag to set the direction.";
            case FIRE -> "Impact in 3s. Lethal to exposed marines inside the inner ring.";
            case JAM -> "After 1s, jam marked drones, vehicle weapons and turrets for 5s.";
            case SMOKE -> "Exposed infantry take 30% less direct fire from outside the screen for 9s.";
            case DROP -> "Land 8 reserve marines on clear ground after 3s. Uses 8 DP and normal rations.";
        };
    }
    void menu(Canvas g,TacticalPanel p){
        var b=p.b;var f=b.support;
        Task focus=selected;
        for(var t:TASKS){
            int x=224+t.ordinal()*160;
            var ship=f.source(t,b.tick);
            String reason=f.blocked(b,t,ship);
            boolean hover=g.over(x,575,157,95);
            if(hover)focus=t;
            g.panel(x,575,157,95);
            g.btn(x,575,157,25,t.title+" ["+Keyboard.getKeyName(shortcut(t))+"]",selected==t,reason!=null);
            if(hover||selected==t)g.edge(x,575,157,95,selected==t?GOLD:CYAN);
            if(ship!=null){
                var hull=ship.hull;
                g.core(texture(b,ship),x+24,625,hull.width()*40,hull.height()*40,0,WHITE);
                g.text(g.fit(hull.name(),106,BODY),x+46,606,BODY,TEXT);
                int ready=f.count(t,b.tick);
                String status=ready>0?ready+" / "+f.count(t,Integer.MAX_VALUE)+" ready":seconds(ship.ready-b.tick)+"s to ready";
                g.text(g.fit(status,106,BODY),x+46,625,BODY,ready>0?CYAN:MUTED);
            }else g.center("No eligible ship",x+78,617,BODY,MUTED);
            String label=ship==null?t.code:t.cost();
            g.center(g.fit(label,149,BODY),x+78,648,BODY,reason==null?GOLD:MUTED);
        }
        g.btn(1028,575,159,30,"Back [B]",false,false);
        g.btn(1028,609,159,28,p.paused?"Resume [Space]":"Pause [Space]",p.paused,false);
        g.btn(1028,641,159,29,p.fast?"3x [F]":"1x [F]",p.fast,false);
        int fuel=f.availableFuel(),supplies=f.availableSupplies();
        g.text("Fuel",229,675,BODY,TEXT);
        g.right(""+fuel,375,675,BODY,focus!=null&&focus.fuel>fuel?RED:GOLD);
        g.text("Supplies",229,696,BODY,TEXT);
        g.right(""+supplies,375,696,BODY,focus!=null&&focus.supplies>supplies?RED:GOLD);
        var ship=focus==null?null:f.source(focus,b.tick);
        String info=focus==null?"Each ship rearms separately. Available cargo excludes pending orders.":help(focus,ship);
        String reason=focus==null?null:f.blocked(b,focus,ship);
        String instruction=reason!=null?reason:selected==null?"Choose an order, then mark the battlefield.":
            selected==Task.DROP?"Within 26 cells of troops or 18 of a secured site.":"Mark a point within 22 cells of friendly troops.";
        if(focus!=null){
            String source=ship==null?focus.code:focus==Task.AIR?ship.wing:ship.hull.hull();
            String detail=g.fit(source,115,BODY)+"   /   "+seconds(focus.cooldown)+"s rearm";
            g.right(detail,1180,675,BODY,CYAN);
        }
        g.text(g.fit(info,focus==null?785:545,BODY),391,675,BODY,TEXT);
        g.text(g.fit(instruction,454,BODY),391,696,BODY,reason==null?CYAN:GOLD);
        g.keys("Repeat [Shift]",886,696,BODY,TEXT);
        g.keys("Cancel [Esc]",1082,696,BODY,TEXT);
    }
    private static void circle(Canvas g,float x,float y,float r,int color){
        for(int i=0;i<36;i++){
            double a=i*Math.PI/18,c=a+.119;
            g.line(x+r*(float)Math.cos(a),y+r*(float)Math.sin(a),x+r*(float)Math.cos(c),y+r*(float)Math.sin(c),1.5f,color);
        }
    }
    private static int jamPreview(Canvas g,TacticalPanel p,float x,float y,int color){
        int targets=0;
        for(var u:p.b.units)if(jammable(p.b,u)){
            boolean inside=inPulse(x,y,u.x,u.y);
            if(inside)targets++;
            jamBracket(g,p,u.x,u.y,RADIUS[u.type],inside?color:fade(RED,.65f));
        }
        for(var a:p.b.bases)if(jammable(a,p.b.tick)){
            boolean inside=inPulse(x,y,a.x,a.y);
            if(inside)targets++;
            jamBracket(g,p,a.x,a.y,1.5f,inside?color:fade(RED,.65f));
        }
        return targets;
    }
    private static void jamBracket(Canvas g,TacticalPanel p,float x,float y,float radius,int color){
        float sx=p.sx(x),sy=p.sy(y),r=Math.max(6,radius*p.zoom+3);
        if(sx+r<0||sx-r>1200||sy+r<TacticalPanel.TOP||sy-r>TacticalPanel.BOTTOM)return;
        Theater.corners(g,sx-r,sy-r,2*r,2*r,color);
    }
    private static void marker(Canvas g,TacticalPanel p,Task task,Ship ship,float x,float y,float dx,float dy,int color,String label){
        float z=p.zoom;
        if(task==Task.AIR){
            for(int side:new int[]{-1,1}){
                float ox=-dy*side*2.4f*z,oy=dx*side*2.4f*z;
                g.line(x+ox-dx*10*z,y+oy-dy*10*z,x+ox+dx*10*z,y+oy+dy*10*z,1.5f,color);
                g.line(x+ox+dx*7*z,y+oy+dy*7*z,x+dx*10*z,y+dy*10*z,1.5f,color);
            }
        }else{
            circle(g,x,y,task.radius*z,color);
            if(task==Task.FIRE){
                float lethal=ship!=null&&ship.capital?Weapon.HEAVY_ORBITAL.lethalRadius():Weapon.ORBITAL.lethalRadius();
                circle(g,x,y,lethal*z,fade(color,.58f));
            }
        }
        g.line(x-6,y,x+6,y,1.5f,color);g.line(x,y-6,x,y+6,1.5f,color);
        float inset=p.railed()?200:6;
        if(x<inset-6||x>1206-inset||y<TacticalPanel.TOP||y>TacticalPanel.BOTTOM)return;
        float w=g.width(label,BODY)+12,mid=Math.max(inset+w/2,Math.min(1200-inset-w/2,x));
        float offset=task==Task.FIRE?task.radius*z+4:11;
        float top=y-20-offset;
        if(top<TacticalPanel.TOP)top=Math.min(TacticalPanel.BOTTOM-20,y+offset);
        g.fill(mid-w/2,top,w,20,0xdc01070c);
        g.center(label,mid,top+1,BODY,color);
    }
    // Leave infantry, selection rings and health bars readable over the screen.
    void smoke(Canvas g,TacticalPanel p){
        if(p.b.state!=RUNNING)return;
        for(var m:p.b.support.missions)if(m.task==Task.SMOKE&&m.launched)screen(g,p,m);
    }
    private void screen(Canvas g,TacticalPanel p,Mission m){
        float age=p.now-m.due,x=p.sx(m.x),y=p.sy(m.y);
        float opacity=Math.min(1,Math.min(age/12,(m.duration()-age)/23));
        for(int i=0;i<22;i++){
            float r=p.zoom*(float)Math.sqrt(1.8f*i),a=i*2.4f+age*.0015f;
            Theater.effect(g,1,x+r*(float)Math.cos(a),y+r*(float)Math.sin(a),p.zoom*(3+i%3),fade(0x849cbfd6,opacity));
        }
        circle(g,x,y,p.zoom*m.task.radius,fade(CYAN,opacity*.6f));
    }
    void paint(Canvas g,TacticalPanel p){
        var b=p.b;
        if(b.state!=RUNNING)return;
        boolean jamming=false;
        for(var m:b.support.missions){
            float age=p.now-m.due,x=p.sx(m.x),y=p.sy(m.y);
            if(age<0){
                String eta=seconds(m.due-b.tick)+"s";
                marker(g,p,m.task,m.ship,x,y,m.dx,m.dy,CYAN,b.support.missions.size()>1?eta:m.task.title+"   "+eta);
            }
            if(m.task==Task.AIR||m.task==Task.DROP)fly(g,p,m,age);
            if(m.task==Task.FIRE&&age>=-14&&age<0){
                float d=-age*p.zoom*3;
                g.line(x+d*.35f,y-d,x+(d+100)*.35f,y-d-100,4,0xfff7a746);
                Theater.effect(g,0,x+d*.35f,y-d,p.zoom*2,0xffffeaaf);
            }
            if(age>=0&&m.task==Task.JAM){
                circle(g,x,y,p.zoom*m.task.radius,fade(CYAN,.55f));
                if(jamming)continue;
                jamming=true;
                for(var u:b.units)if(u!=null&&u.hp>0){
                    if(u.jammedUntil>b.tick)g.center("EMP",p.sx(u.x),p.sy(u.y)-15,READOUT,CYAN);
                    else if(u.drone!=null&&u.drone.jammedUntil>b.tick)
                        g.center("Drone EMP",p.sx(u.x),p.sy(u.y)-15,READOUT,CYAN);
                }
                for(var a:b.bases)if(a.owner==1&&a.hp>0&&a.jammedUntil>b.tick)
                    g.center("EMP",p.sx(a.x),p.sy(a.y),READOUT,CYAN);
            }
        }
        if(open&&selected!=null&&field(p)){
            float x=aiming?ax:p.wx(p.mx),y=aiming?ay:p.wy(p.my),angle=aiming?angle(p):0;
            String invalid=b.support.target(b,selected,x,y);
            int color=invalid==null?GOLD:RED;
            String label=invalid==null?selected.title:invalid;
            if(selected==Task.JAM){
                int count=jamPreview(g,p,x,y,color);
                if(invalid==null)label="Jam "+count+(count==1?" target":" targets");
            }
            marker(g,p,selected,b.support.source(selected,b.tick),p.sx(x),p.sy(y),(float)Math.cos(angle),(float)Math.sin(angle),color,label);
        }
    }
    private static void fly(Canvas g,TacticalPanel p,Mission m,float age){
        boolean air=m.task==Task.AIR;
        var ship=m.ship;
        float z=p.zoom,t=age/HZ;
        float run=air?(t-.35f)*42:t*Math.abs(t)*46;
        float scale=air?4.5f:12+Math.abs(t)*3;
        float angle=(float)Math.atan2(m.dy,m.dx);
        float alpha=Math.min(1,Math.min(1+t,(air?2:1)-t)*4);
        if(alpha<=0)return;
        float w=air?ship.fighter.getWidth():ship.hull.width(),h=air?ship.fighter.getHeight():ship.hull.height();
        float size=scale*z/Math.max(w,h);
        for(int i=0;i<(air?ship.fighters:1);i++){
            float cross=i==0?0:i==1?-3:3,along=run-(i==0?0:4);
            float x=p.sx(m.x+along*m.dx-cross*m.dy),y=p.sy(m.y+along*m.dy+cross*m.dx);
            int image=texture(p.b,ship)+(air?1:0);
            g.core(image,x+2*z,y+3*z,w*size,h*size,angle+1.5707963f,fade(0x77000000,alpha));
            Theater.effect(g,0,x-m.dx*h*size*.5f,y-m.dy*h*size*.5f,scale*z*.32f,fade(0xff5fcdff,alpha));
            g.core(image,x,y,w*size,h*size,angle+1.5707963f,fade(WHITE,alpha));
        }
    }
}
