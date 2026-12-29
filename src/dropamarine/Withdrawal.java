package dropamarine;

import static dropamarine.Battle.*;

/** One-way movement back to the landing zone, shared by raids and invasions. */
final class Withdrawal {
    // Landscape.pads draws a 16 by 16 apron. Boarding at its edge leaves
    // space for the next hull and never makes troops queue at a single cell.
    static final int PAD_HALF=8;
    boolean active;
    int recovered,stranded,remaining=-1;
    ExtractionPlan plan;

    int left(Battle b){return b.landed-personnel(b.loss[0])-recovered;}
    static boolean atPad(Battle b,Unit u){
        if(Math.abs(u.x-PAD)>PAD_HALF)return false;
        for(int slot=0;slot<b.shipCount;slot++)
            if(Math.abs(u.y-b.padY(b.padForShip(slot)))<=PAD_HALF)return true;
        return false;
    }
    // Use the same clearance and door rules as movement. The closest pad by
    // latitude may require a long detour round a ridge or a compound.
    int pad(Battle b,Unit u){
        int from=b.cell(u.x,u.y),best=b.cell(PAD,b.padY(b.padForShip(0))),distance=Integer.MAX_VALUE;
        for(int i=0;i<b.shipCount;i++){
            int goal=b.cell(PAD,b.padY(b.padForShip(i)));
            int d=b.path(goal,u.type>=2).d[from];
            if(d>=0&&d<distance){best=goal;distance=d;}
        }
        return best;
    }
    float travel(Battle b,Unit u,int goal){
        int d=b.path(goal,u.type>=2).d[b.cell(u.x,u.y)];
        return (d<0?b.w+b.h:d)/SPEED[u.type];
    }
    // Previewing pickup while paused must never cancel orders or award loot.
    int window(Battle b){
        int ticks=30*HZ;
        for(Unit u:b.units)if(u!=null&&u.hp>0&&u.team==0&&!atPad(b,u)){
            ticks=Math.max(ticks,Math.round(HZ*(20+2f*travel(b,u,pad(b,u)))));
        }
        return ticks;
    }
    int preview(Battle b){
        if(active)return remaining;
        plan=new ExtractionPlan(b);
        return plan.selected.window;
    }
    void cancel(){if(!active)plan=null;}
    private void send(Battle b,Unit u){
        Battle.Field field=plan==null?null:plan.selected.orders.get(u);
        u.assign(field==null?pad(b,u):field.goal,MOVE,-1,false);
        u.field=field;
    }
    void begin(Battle b){
        if(active||!b.started||b.state!=RUNNING)return;
        if(plan!=null&&plan.smoke&&plan.selected.screen>=0){
            int q=plan.selected.screen;
            String reason=b.support.call(b,FleetSupport.Task.SMOKE,q%b.w+.5f,q/b.w+.5f,0);
            if(reason!=null)b.command.message(reason);
        }
        active=true;
        if(b.raid!=null)b.raid.locked=true;
        b.bleeding=-1;
        remaining=plan==null?window(b):plan.selected.window;
        for(Unit u:b.units)if(u!=null&&u.hp>0&&u.team==0){
            b.command.manual(u);
            u.selected=false;u.group=0;
            u.burst=u.burst2=0;u.mark=-1;u.markBase=null;
            u.shielded=u.routed=false;u.stall=0;
            send(b,u);
        }
        b.command.updateArrows();
    }
    /** Any ship can board survivors, after movement and incoming fire resolve. */
    void evacuate(Battle b){
        remaining--;
        for(int i=0;i<b.units.length;i++){
            Unit u=b.units[i];
            if(u==null||u.hp<=0||u.team!=0)continue;
            if(atPad(b,u))recovered+=MEN[u.type];
            else if(remaining==0){
                // Missing personnel and their gear leave cargo, but don't create
                // a kill, a morale hit, or a wreck at the extraction deadline.
                stranded+=MEN[u.type];
                b.loss[0][u.type]++;
            }else{
                // An ordinary move can stop short when a crowd blocks the goal.
                if(u.order!=MOVE)send(b,u);
                else if(plan!=null&&plan.selected==plan.safer){
                    // Destruction opens new terrain and clears all cached
                    // fields. Stay on the committed route while still on it.
                    Battle.Field field=plan.selected.orders.get(u);
                    if(field!=null&&u.field!=field&&field.d[b.cell(u.x,u.y)]>=0){
                        u.field=field;u.guided=false;
                    }
                }
                continue;
            }
            b.active[0]--;b.used[0]-=DP[u.type];
            b.units[i]=null;
        }
        if(b.active[0]==0){
            remaining=0;
            b.state=recovered==0?LOST:b.raid!=null&&b.raid.done()>0?WON:RETREAT;
        }
    }
}
