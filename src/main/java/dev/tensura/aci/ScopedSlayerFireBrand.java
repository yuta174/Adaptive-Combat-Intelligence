package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic;
import com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSpell;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.github.hvnbael.trnightmare.feature.dragonslayer.ArcaneSlayerElement;
import dev.tensura.aci.mixin.SlayerWardStateAccessor;
import dev.tensura.aci.mixin.ScopedSlayerStrikeBurnAccess;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import java.util.*;
import java.util.function.*;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;

/** Fire Brand's independently timed native records; no owned Brand/Burn overwrites a stock record. */
public final class ScopedSlayerFireBrand {
    public static final String PREFIX="com.github.hvnbael.trnightmare.ability.magic.slayer.";
    private static final int BURN=200, MAX=24;
    public interface Brand {
        LivingEntity aci$target(); LivingEntity aci$caster(); long aci$until();
    }
    public interface Burn {
        LivingEntity aci$target(); SlayerArts.Striker aci$striker(); long aci$until(); long aci$next();
    }
    private static final class Lease {
        final SlayerArts.Striker k;final Mob a,t;final ServerLevel w;final long born,deadline;
        final Map<UUID,Object> brands=new HashMap<>(),seals=new HashMap<>();
        boolean retired,hit,detonated;
        Lease(SlayerArts.Striker k,Mob a,Mob t){
            this.k=k;this.a=a;this.t=t;w=(ServerLevel)a.level();born=w.getGameTime();deadline=born+10+BURN;
        }
        UUID id(){return t.getUUID();}
    }
    private record Follow(Lease lease,SlayerArts.Striker attack){}
    private static final Map<SlayerArts.Striker,Lease> LEASES=new IdentityHashMap<>();
    private static final Map<UUID,Object> OWN_BURNS=new HashMap<>();
    private static final ThreadLocal<Lease> MARKING=new ThreadLocal<>(),BURNING=new ThreadLocal<>();
    private static final ThreadLocal<Follow> DETONATING=new ThreadLocal<>();
    private static final ThreadLocal<MinecraftServer> PRIVATE_TICK=new ThreadLocal<>();
    private ScopedSlayerFireBrand(){}
    private static <T> void outside(ThreadLocal<T> scope,Runnable stock){
        var old=scope.get();if(old==null){stock.run();return;}
        scope.remove();try{stock.run();}finally{scope.set(old);}
    }
    static boolean brand(ArcaneSpell s){return s==ArcaneSpell.FIRE_GOD_BRAND;}
    static boolean settings(){
        if(!Settings.scopedSlayerFireBrand)return false;
        var c=SlayerArts.cfg();var w=c==null?null:c.WardTuning;var b=c==null?null:c.BlackBurn;
        return w!=null&&b!=null&&w.brandSeconds==10&&w.brandDetonateDamage==240F&&w.brandDetonateRadius==3D&&b.damagePerSecond==12F;
    }
    private static boolean noCrowd(Mob a,LivingEntity t){
        if(!(t.level() instanceof ServerLevel w))return false;
        var b=t.getBoundingBox().inflate(4D);
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ))
            &&w.getEntitiesOfClass(LivingEntity.class,b,e->e!=t&&DragonSlayerKit.enemy(a,e)).isEmpty();
    }
    static boolean pre(Mob a,LivingEntity t){
        if(!settings()||!(t instanceof Mob m)||LEASES.size()>=MAX||!noCrowd(a,t)
            ||SlayerWardStateAccessor.aci$brands().containsKey(t.getUUID())||ScopedSlayerStrikeBurnAccess.aci$burns().containsKey(t.getUUID()))return false;
        for(var f:LEASES.values())if(!f.retired&&(f.a==a||f.t==m))return false;
        return true;
    }
    static boolean register(SlayerArts.Striker k,Mob a,Mob t){
        if(!brand(k.spell()))return true;
        if(!pre(a,t)||k.caster()!=a||!ScopedSlayerHazards.owns(k,a,t)||LEASES.containsKey(k))return false;
        LEASES.put(k,new Lease(k,a,t));return true;
    }
    private static boolean live(Lease f){
        if(f==null||f.retired||LEASES.get(f.k)!=f||!settings()||!ScopedSlayerHazards.owns(f.k,f.a,f.t)
            ||f.w.getGameTime()>f.deadline||!f.a.hasLineOfSight(f.t)||!noCrowd(f.a,f.t))return false;
        return !SlayerWardStateAccessor.aci$brands().containsKey(f.id())&&!ScopedSlayerStrikeBurnAccess.aci$burns().containsKey(f.id());
    }
    static boolean due(SlayerArts.Striker k,LivingEntity t){
        if(!brand(k.spell()))return true;
        var f=LEASES.get(k);return live(f)&&f.t==t&&f.w.getGameTime()==f.born+10;
    }
    public static void impact(SlayerArts.Striker k,LivingEntity t,Runnable stock){
        var f=LEASES.get(k);
        if(f==null){stock.run();return;}
        if(!due(k,t)||f.hit)return;
        f.hit=true;stock.run();
    }
    public static void mark(SlayerArts.Striker k,LivingEntity t,Runnable stock){
        var f=LEASES.get(k);
        if(f==null){outside(MARKING,stock);return;}
        if(MARKING.get()!=null||!f.hit||!due(k,t)||!f.brands.isEmpty())return;
        MARKING.set(f);try{stock.run();}finally{MARKING.remove();}
    }
    public static Object brandWrite(Object key,Object row,BiFunction<Map<?,?>,Object,Object> stock,Map<?,?> nativeMap){
        var f=MARKING.get();
        if(f==null)return stock.apply(nativeMap,row);
        if(!live(f)||nativeMap!=SlayerWardStateAccessor.aci$brands()||!f.id().equals(key)||!f.brands.isEmpty()
            ||!(row instanceof Brand b)||b.aci$target()!=f.t||b.aci$caster()!=f.a||b.aci$until()!=f.deadline)return null;
        return stock.apply(f.brands,row);
    }
    public static Object sealWrite(Map<?,?> m,Object key,Object value,BiFunction<Map<?,?>,Object,Object> stock,Object op,
                                   LivingEntity t,int ticks){
        var f=MARKING.get();
        if(f==null||f.t!=t)return stock.apply(m,op);
        if(!live(f)||f.brands.get(f.id())==null||!f.seals.isEmpty()||!f.id().equals(key)||ticks!=BURN
            ||!Long.valueOf(f.deadline).equals(value))return null;
        return stock.apply(f.seals,op);
    }
    public static Object sealRead(LivingEntity t,Object key,Supplier<Object> stock){
        var raw=stock.get();
        if(!t.getUUID().equals(key))return raw;
        for(var f:List.copyOf(LEASES.values()))if(f.t==t&&live(f)){
            var val=f.seals.get(key);
            if(val instanceof Long until&&(!(raw instanceof Long old)||until>old))return until;
        }
        return raw;
    }
    public static void burn(SlayerArts.Striker k,LivingEntity t,float seconds,Runnable stock){
        var f=LEASES.get(k);
        if(f==null){outside(BURNING,stock);return;}
        if(BURNING.get()!=null||!f.hit||!due(k,t)||seconds!=10F)return;
        BURNING.set(f);try{stock.run();}finally{BURNING.remove();}
    }
    public static Map<?,?> burnMap(Map<?,?> nativeMap,Object key){
        var f=BURNING.get();
        return f!=null&&f.id().equals(key)?OWN_BURNS:nativeMap;
    }
    public static Object burnWrite(Map<?,?> nativeMap,Object key,Object row,BiFunction<Map<?,?>,Object,Object> stock){
        var f=BURNING.get();
        if(f==null)return stock.apply(nativeMap,row);
        if(!live(f)||nativeMap!=ScopedSlayerStrikeBurnAccess.aci$burns()||!f.id().equals(key)||OWN_BURNS.containsKey(f.id())||!(row instanceof Burn b)
            ||b.aci$target()!=f.t||b.aci$striker()!=f.k||b.aci$until()!=f.deadline||b.aci$next()!=f.w.getGameTime()+20L)return null;
        return stock.apply(OWN_BURNS,row);
    }
    public static void tickBurns(MinecraftServer s,Runnable stock){
        if(PRIVATE_TICK.get()!=null)return;
        stock.run(); // Unmodified native stock map executes once.
        if(OWN_BURNS.isEmpty()&&LEASES.isEmpty())return;
        OWN_BURNS.entrySet().removeIf(e->!(e.getValue() instanceof Burn b)||!live(LEASES.get(b.aci$striker())));
        LEASES.values().removeIf(f->f.w.getServer()==s&&(f.w.getGameTime()>f.deadline||f.retired));
        if(OWN_BURNS.isEmpty())return;
        PRIVATE_TICK.set(s);
        try{stock.run();}finally{PRIVATE_TICK.remove();} // Same actual native loop, disjoint isolated records only.
    }
    public static Map<?,?> burnTickMap(Map<?,?> nativeMap){return PRIVATE_TICK.get()==null?nativeMap:OWN_BURNS;}
    public static boolean burnHit(SlayerArts.Striker k,LivingEntity t,float amount){
        if(PRIVATE_TICK.get()==null)return true;
        var f=LEASES.get(k);
        return live(f)&&f.t==t&&amount==12F&&OWN_BURNS.get(f.id()) instanceof Burn b&&b.aci$striker()==k&&b.aci$target()==t;
    }
    public static boolean damage(Entity target,DamageSource d){
        var f=DETONATING.get();
        if(f==null||d==null||d.getEntity()!=f.lease.a||!(d instanceof TensuraDamageSource s)
            ||s.tensura$getAbilityInstance()!=f.attack.instance())return true;
        return target==f.lease.t&&f.lease.detonated&&learnedFire(f.attack,f.lease)&&live(f.lease);
    }
    private static boolean learnedFire(SlayerArts.Striker attack,Lease f){
        if(attack==null||attack==f.k||attack.mode()!=0||attack.element()!=ArcaneSlayerElement.FIRE_GOD||brand(attack.spell())
            ||attack.caster()!=f.a||attack.instance()==null||attack.instance().isTemporarySkill()||attack.instance().isSubInstance()
            ||attack.instance().shouldRemove()||!(attack.magic() instanceof ArcaneSlayerSpellMagic)||attack.magic()!=attack.instance().getSkill()
            ||!attack.spell().location().equals(attack.instance().getSkillId()))return false;
        var book=SkillAPI.getSkillsFrom(f.a);return book!=null&&book.getSkill(attack.spell().location()).orElse(null)==attack.instance();
    }
    public static void detonate(ServerLevel w,SlayerArts.Striker attack,LivingEntity original,Runnable stock){
        if(DETONATING.get()!=null)return;
        Lease eligible=null;
        for(var f:List.copyOf(LEASES.values()))if(f.t==original&&f.a==attack.caster()&&!f.brands.isEmpty()&&!f.detonated){
            if(live(f)&&f.w==w&&learnedFire(attack,f))eligible=f;break;
        }
        if(eligible==null){stock.run();return;}
        DETONATING.set(new Follow(eligible,attack));
        try{stock.run();}finally{DETONATING.remove();}
    }
    public static Map<?,?> detonateMap(Map<?,?> stock,Object id){
        var f=DETONATING.get();return f!=null&&f.lease.id().equals(id)?f.lease.brands:stock;
    }
    public static Object removeBrand(Map<?,?> nativeMap,Object key,Function<Map<?,?>,Object> stock){
        var f=DETONATING.get();if(f==null)return stock.apply(nativeMap);
        if(!f.lease.id().equals(key)||!live(f.lease))return null;
        var removed=stock.apply(f.lease.brands);f.lease.detonated=removed instanceof Brand;return removed;
    }
    public static boolean detonationHit(SlayerArts.Striker k,LivingEntity t,float damage){
        var f=DETONATING.get();
        return f==null||f.attack==k&&f.lease.detonated&&f.lease.t==t&&damage==240F&&live(f.lease)&&learnedFire(k,f.lease);
    }
    public static boolean nativeSplash(){return DETONATING.get()==null;}
    public static void retire(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent ev){
        if(!ev.isCanceled())for(var f:List.copyOf(LEASES.values()))if(ev.getEntity()==f.a&&ev.getNewAboutToBeSetTarget()!=f.t
            ||ev.getEntity()==f.t&&ev.getNewAboutToBeSetTarget()!=f.a)f.retired=true;
    }
    public static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent ev){
        for(var f:List.copyOf(LEASES.values()))if(ev.getEntity()==f.a||ev.getEntity()==f.t)f.retired=true;
    }
    public static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent ev){
        OWN_BURNS.clear();LEASES.clear();
    }
}

