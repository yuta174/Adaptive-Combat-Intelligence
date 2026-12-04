package dev.tensura.aci;
import java.util.*;
/** Bounded per-level, shared-owner intent reservations. No target acquisition or global mob scans. */
final class Coordination {
    static final int CAPACITY=256;
    record Key(UUID owner,UUID target,AciApi.Role role){}
    record Intent(UUID caster,long until){}
    record Reservation(Coordination board, Key key, Intent intent) {
        void release() {
            if (board.intents.get(key) == intent) board.intents.remove(key);
        }
    }

    boolean healingReserved(UUID owner, UUID caster, long now, boolean emergency) {
        return penalty(owner, owner, AciApi.Role.HEAL, caster, now, emergency) > 0;
    }

    Reservation reserveHealing(UUID owner, UUID caster, long now, int duration) {
        if (owner == null || caster == null) return null;
        var key = new Key(owner, owner, AciApi.Role.HEAL);
        var current = intents.get(key);
        if (current != null && current.until > now) return null;
        reserve(owner, owner, AciApi.Role.HEAL, caster, now, duration);
        return new Reservation(this, key, intents.get(key));
    }

    private final LinkedHashMap<Key,Intent> intents=new LinkedHashMap<>();
    double penalty(UUID owner,UUID target,AciApi.Role role,UUID caster,long now,boolean emergency){
        if(owner==null||target==null||caster==null||emergency||(role!=AciApi.Role.HEAL&&role!=AciApi.Role.CONTROL))return 0;
        var k=new Key(owner,target,role);var i=intents.get(k);if(i==null)return 0;if(i.until<=now){intents.remove(k);return 0;}return i.caster.equals(caster)?0:role==AciApi.Role.HEAL?55:28;
    }
    void reserve(UUID owner,UUID target,AciApi.Role role,UUID caster,long now,int duration){
        if(owner==null||target==null||caster==null||(role!=AciApi.Role.HEAL&&role!=AciApi.Role.CONTROL))return;
        var k=new Key(owner,target,role);var old=intents.get(k);if(old!=null&&old.until>now&&!old.caster.equals(caster))return;
        intents.remove(k);if(intents.size()>=CAPACITY)intents.remove(intents.keySet().iterator().next());intents.put(k,new Intent(caster,now+Math.clamp(duration,1,240)));
    }
    void release(UUID owner,UUID target,AciApi.Role role,UUID caster){var k=new Key(owner,target,role);var i=intents.get(k);if(i!=null&&i.caster.equals(caster))intents.remove(k);}
    int size(){return intents.size();}
}
