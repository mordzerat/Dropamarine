package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;

/** One entry order is split into pairs. Each pair takes a door, checks opposite
 * corners, then meets at the next threshold. A casualty never blocks the stack. */
final class Breach {
    static final class Wave {
        final int tick;
        final List<Breach> file=new ArrayList<>();
        Wave(int tick){this.tick=tick;}
    }
    enum Stage { APPROACH, ENTER, STACK, CLEAR }
    final Unit unit;
    final Wave wave;
    final int rank,door;
    Stage stage=Stage.APPROACH;
    int room,ready=-1;

    Breach(Battle b,Unit u,FloorPlan f){
        unit=u;u.breach=this;
        Wave current=f.waves[u.team];
        if(current==null||current.tick!=b.tick)current=f.waves[u.team]=new Wave(b.tick);
        wave=current;
        rank=wave.file.size();
        wave.file.add(this);
        room=rank/2;
        if((rank&1)!=0)door=wave.file.get(rank-1).door;
        else{
            float best=Float.MAX_VALUE;
            int entry=f.center;
            // Choose the door facing the squad's final approach around the ridge.
            float x=u.via>=0?u.via%b.w+.5f:u.x,y=u.via>=0?u.via/b.w+.5f:u.y;
            for(int q:f.doors){
                float d=dist(x,y,q%b.w+.5f,q/b.w+.5f);
                if(d<best){best=d;entry=q;}
            }
            door=entry;
        }
        if(b.building(b.cell(u.x,u.y))==f||f.doors.length==0){
            approachRoom(b);
            return;
        }
        int delta=door%b.w==f.x?-1:door%b.w==f.x+f.w-1?1:door/b.w==f.y?-b.w:b.w;
        int outside=door+delta;
        int side=Math.abs(delta)==1?b.w:1;
        int q=outside+side*((rank&1)==0?-1:1)*(1+(rank/2)%3);
        go(b.foot[q]&&b.building(q)==null&&b.clear(q%b.w+.5f,q/b.w+.5f,outside%b.w+.5f,outside/b.w+.5f,false)?q:outside);
    }
    private void go(int q){
        unit.goal=q;unit.order=ATTACK_MOVE;unit.field=null;unit.guided=false;unit.stall=0;ready=-1;
    }
    private void approachRoom(Battle b){
        FloorPlan f=unit.garrison;
        if(room>=f.rooms.size()){
            unit.breach=null;
            go(unit.post);
            return;
        }
        stage=Stage.STACK;
        int hall=f.rooms.get(room).stack();
        go(hall+((rank&1)==0?0:-b.w));
    }
    int facing(){
        if(stage==Stage.APPROACH||stage==Stage.ENTER)return door;
        FloorPlan.Room r=unit.garrison.rooms.get(room);
        return ((rank&1)==0)==(stage==Stage.STACK)?r.upper():r.lower();
    }
    void advance(Battle b){
        FloorPlan f=unit.garrison;
        if(wave.tick!=b.tick&&f.waves[unit.team]==wave)f.waves[unit.team]=null;
        int q=unit.goal;
        if(ready<0){
            if(b.cell(unit.x,unit.y)!=q&&!(stage==Stage.APPROACH&&b.building(b.cell(unit.x,unit.y))==f))return;
            ready=b.tick;
            unit.order=HOLD;
        }
        int wait=b.tick-ready;
        if(stage!=Stage.ENTER&&wait<6)return;
        if((stage==Stage.APPROACH||stage==Stage.STACK)&&wait<35&&(rank^1)<wave.file.size()){
            Breach mate=wave.file.get(rank^1);
            if(mate.unit.hp>0&&mate.unit.breach==mate&&mate.room==room&&
                    (mate.stage.ordinal()<stage.ordinal()||mate.stage==stage&&mate.ready<0))return;
        }
        switch(stage){
            case APPROACH -> {stage=Stage.ENTER;go(door);}
            case ENTER -> approachRoom(b);
            case STACK -> {
                stage=Stage.CLEAR;
                FloorPlan.Room r=f.rooms.get(room);
                go((rank&1)==0?r.upper():r.lower());
            }
            case CLEAR -> {
                room+=(wave.file.size()+1)/2;
                approachRoom(b);
            }
        }
    }
}
