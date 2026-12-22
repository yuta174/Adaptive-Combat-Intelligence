package dev.tensura.aci;

import dev.tensura.aci.mixin.ScopedLuminState;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Scoped native post-melee Light Sword record for an actor with no interaction-reach attribute. */
public final class ScopedLuminSword {
    public interface Sword {
        LivingEntity aci$swordActor();
        ManasSkillInstance aci$swordSkill();
        int aci$swordMode();
        long aci$swordUntil();
        ScopedLumin.Lease aci$swordScope();
        void aci$swordScope(ScopedLumin.Lease l);
    }
    public interface Strike {
        LivingEntity aci$strikeFoe();
        ServerLevel aci$strikeWorld();
        float aci$strikeAmount();
        Sword aci$strikeSword();
        void aci$strikeSword(Sword s);
    }
    private static final Map<UUID,Sword> OWNED=new HashMap<>();
    private static final Map<Sword,Long> LAST=new java.util.IdentityHashMap<>();
    private static final ThreadLocal<Sword> CLOSING=new ThreadLocal<>();
    private record Hit(Strike strike,ScopedLumin.Lease lease){}
    private static final ThreadLocal<Hit> DAMAGE=new ThreadLocal<>();
    private ScopedLuminSword(){}
    static boolean actorPair(Mob a,Mob t){
        return a.getAttribute(Attributes.ENTITY_INTERACTION_RANGE)==null&&!a.isPassenger()&&!a.isVehicle()
            &&!t.isPassenger()&&!t.isVehicle()&&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)
            &&!NativeOrigins.changing(t)&&a.level() instanceof ServerLevel w&&w.getNearestPlayer(t,44)==null;
    }
    static boolean vacant(Mob a){
        return !ScopedLuminState.aci$swords().containsKey(a.getUUID())&&!ScopedLuminState.aci$veils().containsKey(a.getUUID())
            &&!OWNED.containsKey(a.getUUID());
    }
    static boolean admitted(ScopedLumin.Lease x){
        return x.sword!=null&&OWNED.get(x.a.getUUID())==x.sword&&ScopedLuminState.aci$swords().get(x.a.getUUID())==x.sword;
    }
    private static void drop(Sword s){
        var x=s.aci$swordScope();if(x==null)return;
        x.revoked=true;OWNED.remove(x.a.getUUID(),s);LAST.remove(s);
    }
    public static Object own(LivingEntity a,Map<Object,Object> nativeMap,Object key,Object raw,
                             ManasSkillInstance skill,int mode,Supplier<Object> stock){
        var x=ScopedLumin.activeSword(a);
        if(x==null){
            var old=OWNED.get(a.getUUID());var result=stock.get();
            if(old!=null&&nativeMap.get(key)!=old)drop(old);
            return result;
        }
        if(!ScopedLumin.swordEntry(x)||x.i!=skill||mode!=0||!a.getUUID().equals(key)
            ||nativeMap!=(Object)ScopedLuminState.aci$swords()||!vacant(x.a)||!(raw instanceof Sword s)
            ||s.aci$swordScope()!=null||s.aci$swordActor()!=a||s.aci$swordSkill()!=skill
            ||s.aci$swordMode()!=0||s.aci$swordUntil()!=x.born+400)return null;
        // First insert only; no native foreign record is ever displaced by the scoped branch.
        var result=stock.get();if(nativeMap.get(key)!=s)return result;
        s.aci$swordScope(x);x.sword=s;OWNED.put(x.a.getUUID(),s);return result;
    }
    private static boolean live(Sword s){
        var x=s==null?null:s.aci$swordScope();
        return x!=null&&x.committed&&admitted(x)&&x.open()&&auraFreeReach(x.a)
            &&!ScopedLuminState.aci$veils().containsKey(x.a.getUUID())&&x.w.getGameTime()<s.aci$swordUntil();
    }
    private static boolean auraFreeReach(LivingEntity a){
        return a.getAttribute(Attributes.ENTITY_INTERACTION_RANGE)==null;
    }
    public static boolean removed(Object raw,boolean nativeRemoved){
        if(!(raw instanceof Sword sword)||sword.aci$swordScope()==null)return nativeRemoved;
        return nativeRemoved||!live(sword);
    }
    public static boolean reach(LivingEntity a){
        var closing=CLOSING.get();
        var current=OWNED.get(a.getUUID());
        return (closing==null||closing.aci$swordActor()!=a)&&ScopedLumin.activeSword(a)==null&&(current==null||current.aci$swordActor()!=a);
    }
    public static void end(Object raw,Runnable stock){
        if(!(raw instanceof Sword s)||s.aci$swordScope()==null){stock.run();return;}
        var x=s.aci$swordScope();drop(s);
        var store=SkillAPI.getSkillsFrom(x.a);
        if(CLOSING.get()!=null||x.a.level()!=x.w||x.a.isRemoved()||store==null||store.getSkill(x.i.getSkillId()).orElse(null)!=x.i
            ||ScopedLuminState.aci$swords().containsKey(x.a.getUUID()))return;
        CLOSING.set(s);
        try{stock.run();}finally{CLOSING.remove();}
    }
    public static boolean schedule(Object rec,LivingEntity target,DamageSource source,float amount,BooleanSupplier stock){
        var actor=source.getEntity();var s=actor==null?null:OWNED.get(actor.getUUID());
        if(s==null||s.aci$swordActor()!=actor)return stock.getAsBoolean();
        var x=s.aci$swordScope();
        if(!live(s)||target!=x.t||source.getDirectEntity()!=x.a||!source.is(DamageTypes.MOB_ATTACK)
            ||!Float.isFinite(amount)||amount<=0||amount>128||!(rec instanceof Strike q)
            ||q.aci$strikeSword()!=null||q.aci$strikeFoe()!=target||q.aci$strikeWorld()!=x.w||q.aci$strikeAmount()!=amount
            ||LAST.getOrDefault(s,Long.MIN_VALUE)==x.w.getGameTime())return false;
        q.aci$strikeSword(s);
        if(!stock.getAsBoolean()){q.aci$strikeSword(null);return false;}
        LAST.put(s,x.w.getGameTime());return true;
    }
    public static boolean managedStrike(Object rec){
        return rec instanceof Strike q&&q.aci$strikeSword()!=null;
    }
    private static boolean source(Sword s,DamageSource d){
        return d!=null&&d.getEntity()==s.aci$swordActor()&&d instanceof TensuraDamageSource ts
            &&ts.tensura$getAbilityInstance()==s.aci$swordSkill()&&ts.tensura$getAbilityMode()==0;
    }
    public static boolean damage(Object raw,LivingEntity t,DamageSource d,float amount,boolean reset,BooleanSupplier stock){
        if(!(raw instanceof Strike strike)||strike.aci$strikeSword()==null)return stock.getAsBoolean();
        var s=strike.aci$strikeSword();var x=s.aci$swordScope();
        if(!live(s)||DAMAGE.get()!=null||t!=x.t||t!=strike.aci$strikeFoe()||!source(s,d)
            ||!d.is(TensuraDamageTypes.LIGHT_ELEMENTAL)||!reset||amount!=strike.aci$strikeAmount()*.25f)return false;
        DAMAGE.set(new Hit(strike,x));try{return stock.getAsBoolean();}finally{DAMAGE.remove();}
    }
    public static boolean splitWrite(Entity t,DamageSource source){
        var h=DAMAGE.get();if(h==null||!source(h.strike.aci$strikeSword(),source))return true;
        return t==h.lease.t&&live(h.strike.aci$strikeSword());
    }
    static void invalidate(Entity who,Predicate<ScopedLumin.Lease> condition){
        for(var s:OWNED.values()){
            var x=s.aci$swordScope();if(x.w==who.level()&&condition.test(x))x.revoked=true;
        }
    }
    static void stopped(MinecraftServer server){
        for(var s:new java.util.ArrayList<>(OWNED.values()))if(s.aci$swordScope().w.getServer()==server)drop(s);
    }
}
