package dev.tensura.aci;

import dev.tensura.aci.mixin.ScopedCrushingDomainAccess;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Native caster-following domain and exact owned original-target PIN, never a tag or potion substitute. */
public final class ScopedCrushingGravity {
    public static final String GRAVITY="com.github.hvnbael.trnightmare.ability.magic.gravity.GravityMagic";
    private static final ResourceLocation PIN=ResourceLocation.parse("trnightmare:gravity_domain_pin");
    public interface Body {
        ServerLevel aci$world();LivingEntity aci$actor();DamageSource aci$source();float aci$raw();long aci$end();
        GrimoireBursts.Frame aci$scope();void aci$scope(GrimoireBursts.Frame f);
    }
    private static final class Pin {
        final Body body;final LivingEntity target;final AttributeInstance attr;AttributeModifier modifier;
        Pin(Body body,LivingEntity e,AttributeInstance a){this.body=body;target=e;attr=a;}
    }
    private record Hit(Body b,LivingEntity target,DamageSource source){}
    private static final Map<LivingEntity,Pin> TARGETS=new WeakHashMap<>();
    private static final ThreadLocal<Body> SLOW=new ThreadLocal<>();
    private static final ThreadLocal<Pin> INSTALL=new ThreadLocal<>();
    private static final ThreadLocal<Hit> DAMAGE=new ThreadLocal<>();
    private ScopedCrushingGravity(){}

    static boolean vacant(Mob actor,Mob target){
        var attr=target.getAttribute(Attributes.JUMP_STRENGTH);
        return attr!=null&&attr.getModifier(PIN)==null&&!ScopedCrushingDomainAccess.aci$nativePins().containsKey(target.getUUID())
            &&!ScopedCrushingDomainAccess.aci$domains().containsKey(actor.getUUID())&&!TARGETS.containsKey(target);
    }
    public static Object start(Map<?,?> table,Object key,Object value,ServerLevel w,LivingEntity caster,DamageSource src,float damage,Supplier<Object> original){
        var f=GrimoireBursts.crushingFrame(caster);
        if(f==null){
            Object old=table.get(key);
            if(old instanceof Body b&&b.aci$scope()!=null)invalidate(b);
            return original.get();
        }
        if(table!=ScopedCrushingDomainAccess.aci$domains()||!(value instanceof Body b)||b.aci$scope()!=null
            ||!Objects.equals(key,caster.getUUID())||table.get(key)!=null||f.world!=w||b.aci$world()!=w||b.aci$actor()!=caster
            ||b.aci$end()!=w.getGameTime()+200||src!=b.aci$source()||damage!=40F||b.aci$raw()!=damage
            ||!src.is(TensuraDamageTypes.GRAVITY_ELEMENTAL)||!GrimoireBursts.crushingCommit(f,src))throw GrimoireBursts.refuseCrushing();
        b.aci$scope(f);
        Object previous=original.get();
        if(previous!=null||table.get(key)!=value){invalidate(b);throw GrimoireBursts.refuseCrushing();}
        f.crushingDomain=b;return previous;
    }
    public static Body owned(Object o){return o instanceof Body b&&b.aci$scope()!=null?b:null;}
    public static long expiry(Body b,long nativeValue){return b==null||active(b)?nativeValue:Long.MIN_VALUE;}
    public static boolean active(Body b){
        var f=b.aci$scope();
        if(f==null||f.crushingDomain!=b||b.aci$world()!=f.world||f.world.getGameTime()>=b.aci$end()
            ||ScopedCrushingDomainAccess.aci$domains().get(f.actor.getUUID())!=b||!GrimoireBursts.crushingLive(f))return false;
        var attr=f.foe.getAttribute(Attributes.JUMP_STRENGTH);
        if(attr==null||ScopedCrushingDomainAccess.aci$nativePins().containsKey(f.foe.getUUID()))return false;
        var ours=TARGETS.get(f.foe);
        return ours==null?attr.getModifier(PIN)==null:ours.body==b&&ours.attr==attr&&attr.getModifier(PIN)==ours.modifier;
    }
    public static boolean original(Body b,LivingEntity t){return b==null||active(b)&&t==b.aci$scope().foe;}
    public static <T extends Entity> List<T> targets(Body b,ServerLevel w,Class<T> c,Supplier<List<T>> stock){
        if(b==null)return stock.get();
        return w==b.aci$world()&&c.equals(LivingEntity.class)&&active(b)?stock.get().stream().filter(t->t==b.aci$scope().foe).toList():List.of();
    }
    public static void slow(Body b,LivingEntity t,Holder<MobEffect> kind,int duration,int amp,Runnable stock){
        var outer=SLOW.get();
        if(b==null){SLOW.remove();try{stock.run();}finally{if(outer!=null)SLOW.set(outer);}return;}
        if(!original(b,t)||SLOW.get()!=null||!MobEffects.MOVEMENT_SLOWDOWN.equals(kind)||duration!=25||amp!=3)return;
        SLOW.set(b);try{stock.run();}finally{SLOW.remove();}
    }
    public static boolean status(LivingEntity t,MobEffectInstance e,BooleanSupplier stock){
        var b=SLOW.get();
        if(b==null)return stock.getAsBoolean();
        return original(b,t)&&e.is(MobEffects.MOVEMENT_SLOWDOWN)&&e.getAmplifier()==3&&e.getDuration()==25
            &&ScopedNightmareHybridStatus.hazardRefresh(b,t,e,()->original(b,t),stock);
    }
    public static boolean damage(Body b,LivingEntity t,DamageSource src,float hit,boolean reset,BooleanSupplier stock){
        if(b==null)return stock.getAsBoolean();
        if(!original(b,t)||src!=b.aci$source()||hit!=40F||!reset||DAMAGE.get()!=null)return false;
        DAMAGE.set(new Hit(b,t,src));try{return stock.getAsBoolean();}finally{DAMAGE.remove();}
    }
    public static boolean writes(Entity t,DamageSource src){
        var h=DAMAGE.get();
        if(h==null||src==null||src.getEntity()!=h.source.getEntity()
            ||!(src instanceof io.github.manasmods.tensura.damage.TensuraDamageSource d)
            ||d.tensura$getAbilityInstance()!=h.b.aci$scope().skill)return true;
        return t==h.target&&original(h.b,h.target);
    }
    public static void pin(Body b,LivingEntity t,Runnable stock){
        if(b==null){
            var prior=TARGETS.get(t);
            if(prior!=null){invalidate(prior.body);retire(prior);}
            stock.run();return;
        }
        if(!original(b,t)||INSTALL.get()!=null)return;
        var attr=t.getAttribute(Attributes.JUMP_STRENGTH);if(attr==null)return;
        var pin=TARGETS.get(t);
        if(pin==null)pin=new Pin(b,t,attr);
        if(pin.body!=b||pin.attr!=attr||pin.attr.getModifier(PIN)!=pin.modifier)return;
        INSTALL.set(pin);
        try{stock.run();if(pin.modifier!=null&&attr.getModifier(PIN)==pin.modifier)TARGETS.put(t,pin);}
        finally{INSTALL.remove();}
    }
    public static void addPin(AttributeInstance attr,AttributeModifier nativeMod,Runnable stock){
        var p=INSTALL.get();
        if(p==null){stock.run();return;}
        if(attr!=p.attr||attr.getModifier(PIN)!=null||!nativeMod.id().equals(PIN)||nativeMod.amount()!=-1D
            ||nativeMod.operation()!=AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL||!original(p.body,p.target))return;
        stock.run();if(attr.getModifier(PIN)==nativeMod)p.modifier=nativeMod;
    }
    public static Object nativePinMap(Map<?,?> map,Object key,Object value,Supplier<Object> original){
        var p=INSTALL.get();
        if(p==null)return original.get();
        // Native transient modifier is genuine; its stock global cleanup table must not
        // claim this record or remove an unrelated occupant. Local custody uses identity.
        if(map!=ScopedCrushingDomainAccess.aci$nativePins()||!Objects.equals(key,p.target.getUUID())||p.target!=value
            ||p.modifier==null||p.attr.getModifier(PIN)!=p.modifier)invalidate(p.body);
        return null;
    }
    public static boolean movement(Body b,LivingEntity t,double x,double y,double z){
        if(b==null)return true;
        if(!original(b,t)||!Double.isFinite(x+y+z)||y!=-.8D)return false;
        Vec3 v=t.getDeltaMovement();return x==v.x*.6&&z==v.z*.6&&Math.abs(x)<=1&&Math.abs(z)<=1;
    }
    private static void retire(Pin p){
        if(TARGETS.remove(p.target,p)&&p.attr.getModifier(PIN)==p.modifier
            &&!ScopedCrushingDomainAccess.aci$nativePins().containsKey(p.target.getUUID()))p.attr.removeModifier(PIN);
    }
    private static void invalidate(Body b){
        var f=b.aci$scope();if(f==null||f.revoked)return;
        f.revoked=true;ScopedNightmareHybridStatus.revoke(b);
    }
    public static void tick(MinecraftServer s,Runnable stock){
        try{stock.run();}
        finally{
            if(!TARGETS.isEmpty())for(var p:new ArrayList<>(TARGETS.values()))if(p.body.aci$world().getServer()==s&&!active(p.body)){
                invalidate(p.body);retire(p);
            }
        }
    }
    private static void lost(Entity who,Entity next,boolean removed){
        for(var x:ScopedCrushingDomainAccess.aci$domains().values())if(x instanceof Body body){
            var f=body.aci$scope();
            if(f!=null&&f.world==who.level()&&(who==f.actor&&(removed||next!=f.foe)||who==f.foe&&(removed||next!=f.actor)))invalidate(body);
        }
    }
    static void target(LivingChangeTargetEvent e){
        if(Settings.scopedCrushingDomain&&!e.isCanceled()&&e.getEntity().level() instanceof ServerLevel w&&w.getServer().isSameThread())
            lost(e.getEntity(),e.getNewAboutToBeSetTarget(),false);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(Settings.scopedCrushingDomain&&e.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread())lost(e.getEntity(),null,true);
    }
    static void stopped(ServerStoppedEvent e){
        for(var p:new ArrayList<>(TARGETS.values()))if(p.body.aci$world().getServer()==e.getServer())retire(p);
    }
}

