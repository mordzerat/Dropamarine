package dropamarine;

import java.util.*;
import static dropamarine.Battle.*;

/** Every weapon reaches its target, hurts what it should, and leaves nothing behind in the air. */
public class WeaponTest {
    /** Lowest type of unit that carries a weapon. */
    static int bearer(Weapon w){
        for(int t=0;t<MAX;t++){
            if(Weapon.EXTRA[t]==w.id)return t;
            for(int i:Weapon.ISSUE[t])if(i==w.id)return t;
        }
        throw new AssertionError("Nobody carries "+w.name);
    }
    static Battle duel(Weapon w,int victim,float distance){
        Battle b=PropTest.range();
        Unit u=PropTest.unit(b,0,bearer(w),20.5f,30.5f),v=PropTest.unit(b,1,victim,20.5f+distance,30.5f);
        u.arm=w;u.extra=null;u.ordnance=w.capacity;u.delay=0;v.hp=1000000;
        b.morale[0]=b.morale[1]=1000000;
        return b;
    }
    /** Damage in ten seconds. The victim does not shoot back. */
    static int damage(Weapon w,int victim){
        Battle b=duel(w,victim,w.range-1);
        Unit v=b.units[1];
        for(int i=0;i<300;i++){v.delay=v.delay2=9999;v.burst=v.burst2=0;b.state=RUNNING;PropTest.run(b,1);}
        assert b.units[0].rounds>0:w.name+" never fired";
        return 1000000-v.hp;
    }
    public static void main(String[] args){
        for(Weapon w:Weapon.ALL){
            int soft=damage(w,0),hard=damage(w,2);
            System.out.printf("%-22s infantry %4d  armor %4d  in ten seconds%n",w.name,soft,hard);
            assert soft>0&&hard>0:w.name;
            assert w.burst*w.gap<=w.period:w.name+" cannot finish a burst";
        }
        // Rockets, blasters and lasers are the answer to armor. Machine guns and flames are not.
        assert damage(Weapon.ALL[2],2)>4*damage(Weapon.ALL[0],2);
        assert damage(Weapon.ALL[4],0)>damage(Weapon.ALL[4],2);
        // Missiles follow a target that moves away. Shells land where it was.
        for(int id:new int[]{6,14}){
            Battle b=duel(Weapon.ALL[id],1,10);
            Unit u=b.units[0],v=b.units[1];
            while(b.flying.isEmpty())PropTest.run(b,1);
            Weapon.Round r=b.flying.get(0);
            u.delay=9999;u.burst=0;
            for(int i=0;i<200&&!b.flying.isEmpty();i++){v.delay=9999;v.y+=.4f;b.index();}
            assert b.flying.isEmpty();
            boolean struck=v.hp<1000000;
            assert struck==(id==14):Weapon.ALL[id].name+" "+r.ex+", "+r.ey;
        }
        Set<Integer> seen=new HashSet<>();
        for(int t=0;t<MAX;t++){
            for(int i=0;i<Weapon.ISSUE[t].length;i++)seen.add(Weapon.main(t,i).id);
            if(Weapon.extra(t)!=null)seen.add(Weapon.extra(t).id);
        }
        assert seen.size()==Weapon.ALL.length;
        System.out.println("Weapon damage, bursts, guidance and issue passed.");
    }
}
