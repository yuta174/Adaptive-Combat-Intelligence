package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.skill.common.SelfRegenerationSkill;
import io.github.manasmods.tensura.ability.skill.extra.InfiniteRegenerationSkill;
import io.github.manasmods.tensura.ability.skill.extra.UltraspeedRegenerationSkill;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.effect.EffectStorage;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** An injured mob may enable an already-learned native recovery stance. We never call heal,
 * change resources, synthesize a tick, apply effects, grant skills or reimplement immortality. */
public final class CoreRegenerationStances {
    private CoreRegenerationStances(){}
    public interface Woven {}
    private static final String TAG="aci_core_regen_v1";
    private static final long WINDOW=60, RETRY=160;
    private enum Route {
        INFINITE("infinite_regeneration",InfiniteRegenerationSkill.class,240),
        ULTRA("ultraspeed_regeneration",UltraspeedRegenerationSkill.class,240),
        SELF("self_regeneration",SelfRegenerationSkill.class,250),
        BREATH("water_breathing",io.github.manasmods.tensura.ability.skill.intrinsic.WaterBreathingSkill.class,240),
        SURVIVE("survivor",io.github.manasmods.tensura.ability.skill.unique.SurvivorSkill.class,240),
        FATE("tuner",io.github.manasmods.tensura.ability.skill.unique.TunerSkill.class,240);
        final ResourceLocation id;final Class<?> type;final int initialDuration;
        Route(String name,Class<?> type,int duration){this.id=ResourceLocation.fromNamespaceAndPath("tensura",name);this.type=type;initialDuration=duration;}
        boolean polled(){return this==BREATH||this==SURVIVE||this==FATE;}
        boolean enabled(){return polled()?Settings.baseSurvivalPolls:Settings.baseRecoveryStances;}
        Holder<MobEffect> effect(){if(this==BREATH)return MobEffects.WATER_BREATHING;
            if(this==FATE)return TensuraMobEffects.getReference(TensuraMobEffects.FATE_CHANGE);
            return this==SELF?TensuraMobEffects.getReference(TensuraMobEffects.SELF_REGENERATION):TensuraMobEffects.getReference(TensuraMobEffects.INSTANT_REGENERATION);}
    }
    private static final Route[] ROUTES=Route.values();
    private static final ResourceLocation SURVIVOR=ResourceLocation.parse("tensura:survivor");
    private static final Map<Mob,Lease> ACTIVE=new IdentityHashMap<>();
    private static final Map<MobEffectInstance,Lease> CARRIERS=Collections.synchronizedMap(new IdentityHashMap<>());
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<Lease> INSTALL=new ThreadLocal<>();
    private static final ThreadLocal<MobEffectInstance> REFRESH=new ThreadLocal<>();
    private static final ThreadLocal<ManasSkillInstance> WRITING=new ThreadLocal<>();

    private static final class Lease {
        final Mob a,t;final SkillStorage b;final ManasSkillInstance i;final Route r;final long until;
        MobEffectInstance effect;boolean foreignEffect,foreignBit;
        Lease(Mob a,Mob t,SkillStorage b,ManasSkillInstance i,Route r){
            this.a=a;this.t=t;this.b=b;this.i=i;this.r=r;until=a.level().getGameTime()+(r.polled()?240L:WINDOW);
        }
    }
    private static boolean pinned(){return Settings.enabled&&Settings.verifiedDefaults&&(Settings.baseRecoveryStances||Settings.baseSurvivalPolls)
        &&!Settings.legacyNativeAdapters&&VerifiedLanes.resistanceProfile();}
    private static boolean learned(Mob a,SkillStorage b,ManasSkillInstance i,Route r){
        return i!=null&&i.getModes()==1&&i.getSkill() instanceof Woven&&i.getSkill().getClass()==r.type&&r.id.equals(i.getSkillId())
            &&i.getOwningStorage()==b&&SkillAPI.getSkillsFrom(a)==b&&b.getSkill(r.id).orElse(null)==i
            &&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&Double.isFinite(i.getMastery())&&i.getMastery()>=0;
    }
    private static boolean contenders(SkillStorage b,ManasSkillInstance i){
        var survivor=b.getSkill(SURVIVOR).orElse(null);if(survivor!=null&&survivor!=i&&survivor.isToggled())return true;
        for(var r:ROUTES){var q=b.getSkill(r.id).orElse(null);if(q!=null&&q!=i&&q.isToggled())return true;}
        return false;
    }
    private static boolean scene(Mob a,Mob t){
        return a.level() instanceof ServerLevel w&&w.getServer().isSameThread()&&t.level()==w
            &&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&a.isAlive()&&t.isAlive()
            &&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)&&a.hasLineOfSight(t)
            &&a.distanceToSqr(t)<=144D&&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()
            &&!a.isUsingItem()&&!a.isSleeping()&&!a.isPassenger()&&!a.isVehicle()
            &&w.getNearestPlayer(a,48)==null&&w.getNearestPlayer(t,48)==null
            &&Combat.ordinaryMovementMob(a)&&Combat.ordinaryMovementMob(t)&&Combat.eligibleBaseDelayedAttack(a,t)
            &&!StockCastOwnership.blocksAci(a)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null);
    }
    private static boolean hurt(Mob a,double fraction){
        float h=a.getHealth(),cap=EffectStorage.getSeveranceMaxHealth(a);
        return Float.isFinite(h)&&Float.isFinite(cap)&&h>0&&cap>0&&h<cap*fraction;
    }
    private static boolean vacant(Mob a){
        return !a.hasEffect(Route.SELF.effect())&&!a.hasEffect(Route.INFINITE.effect());
    }
    private static boolean need(Lease l,boolean continuing){
        if(l.r==Route.BREATH)return l.a.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)
            &&(continuing&&l.effect!=null||l.a.getAirSupply()<l.a.getMaxAirSupply()/2);
        if(l.r==Route.FATE){
            // Exact native threshold of Tuner.canTick; canTick itself requires the bit before entry.
            double threshold=io.github.manasmods.tensura.ability.skill.unique.TunerSkill.CONFIG.hpMultiplier;
            return Double.isFinite(threshold)&&threshold>0&&l.a.getHealth()>0&&l.a.getHealth()<l.a.getMaxHealth()*threshold;
        }
        return hurt(l.a,continuing?1D:.75D);
    }
    private static boolean emptyFor(Lease l){
        return (!l.r.polled()||!l.a.hasEffect(l.r.effect()))&&(l.r==Route.BREATH||l.r==Route.FATE||vacant(l.a));
    }
    private static boolean nativelyScheduled(Lease l){
        var bar=io.github.manasmods.tensura.storage.TensuraStorages.getAbilityFrom(l.a);
        return bar==null||bar.isAbilityInActivePreset(l.i.getSkill());
    }
    private static boolean ready(Lease l){
        return pinned()&&l.r.enabled()&&scene(l.a,l.t)&&need(l,false)&&emptyFor(l)&&!contenders(l.b,l.i)
            &&(!l.r.polled()||!nativelyScheduled(l))
            &&learned(l.a,l.b,l.i,l.r)&&(l.i.getTag()==null||!l.i.getTag().contains(TAG))&&!l.i.isToggled()&&!l.i.onCoolDown(0)&&l.i.canInteractSkill(l.a)
            &&l.i.canBeToggled(l.a)&&l.i.canActivateSkill(l.a,0)&&l.b.getHeldSkills().isEmpty();
    }
    static boolean start(Mob a,LivingEntity target,SkillStorage b){
        if(!pinned()||!(target instanceof Mob t)||ACTIVE.containsKey(a)||ACTIVE.size()>=24||INSTALL.get()!=null
            ||a.getPersistentData().contains(TAG)||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return false;
        for(var r:ROUTES){
            if(!r.enabled())continue;var i=b.getSkill(r.id).orElse(null);if(i==null)continue;
            var l=new Lease(a,t,b,i,r);if(!ready(l))continue;
            boolean installed=false;
            try{
                installed=ExtraToggles.change(a,b,i,true,()->{
                    if(!ready(l)||ACTIVE.containsKey(a))return false;
                    a.getPersistentData().putString(TAG,r.id.toString());i.getOrCreateTag().putUUID(TAG,a.getUUID());
                    NEXT.put(a,a.level().getGameTime()+RETRY);ACTIVE.put(a,l);INSTALL.set(l);WRITING.set(i);return true;
                })&&!l.foreignBit&&!l.foreignEffect&&(r.polled()||l.effect!=null&&a.getEffect(r.effect())==l.effect);
                return installed;
            }finally{INSTALL.remove();WRITING.remove();if(!installed&&ACTIVE.get(a)==l)close(a);}
        }
        return false;
    }
    /** Called only at the actual provider callback's native installation site. Other calls pass through. */
    public static boolean capture(LivingEntity owner,ManasSkillInstance i,ManasSkill provider,MobEffectInstance e,BooleanSupplier original){
        if(!(owner instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return original.getAsBoolean();
        var l=INSTALL.get();
        if(l==null){
            var x=ACTIVE.get(a);
            if(x==null||x.i!=i||i.getSkill()!=provider||x.foreignBit)return original.getAsBoolean();
            if(x.r.polled()&&x.effect==null){
                // ACI never ticks the skill. Adopt only the first actual native, server-side
                // addEffect call after a successful toggle; reject a foreign effect in the gap.
                if(x.foreignEffect||!i.isToggled()||!x.r.enabled()||!need(x,true)||!scene(x.a,x.t)||!emptyFor(x)
                    ||!e.is(x.r.effect())||e.getDuration()!=x.r.initialDuration)return false;
                x.effect=e;CARRIERS.put(e,x);
                boolean applied=original.getAsBoolean();
                if(!applied||a.getEffect(x.r.effect())!=e)x.foreignEffect=true;
                return applied;
            }
            if(x.foreignEffect||!i.isToggled()||x.effect==null||a.getEffect(x.r.effect())!=x.effect||!e.is(x.r.effect()))return false;
            var previous=REFRESH.get();REFRESH.set(e);
            try{return original.getAsBoolean();}finally{if(previous==null)REFRESH.remove();else REFRESH.set(previous);}
        }
        if(l.a!=owner||l.i!=i||i.getSkill()!=provider)return original.getAsBoolean();
        if(l.foreignBit||l.effect!=null||!l.i.isToggled()||!vacant(l.a)||!e.is(l.r.effect())||e.getDuration()!=l.r.initialDuration)return false;
        l.effect=e;CARRIERS.put(e,l);
        return original.getAsBoolean()&&l.a.getEffect(l.r.effect())==e&&!l.foreignEffect&&!l.foreignBit;
    }
    /** Even an in-place foreign merge has priority. Its remaining effect must not be removed by us. */
    public static void merge(MobEffectInstance e,MobEffectInstance incoming){
        if(REFRESH.get()==incoming)return;
        var l=CARRIERS.get(e);if(l!=null)l.foreignEffect=true;
    }
    public static void setter(ManasSkillInstance i){
        if(WRITING.get()==i){WRITING.remove();return;}
        var n=i.getTag();if(n==null||!n.hasUUID(TAG))return;
        var b=i.getOwningStorage();
        if(!(b!=null&&b.getOwner() instanceof Mob a&&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()))return;
        if(a.getUUID().equals(n.getUUID(TAG))){
            var l=ACTIVE.get(a);if(l!=null&&l.i==i)l.foreignBit=true;
        }
        n.remove(TAG);
    }
    private static void close(Mob a){
        var l=ACTIVE.remove(a);if(l!=null&&l.effect!=null)CARRIERS.remove(l.effect,l);
        var raw=a.getPersistentData().getString(TAG);a.getPersistentData().remove(TAG);
        for(var r:ROUTES){if(!r.id.toString().equals(raw))continue;
            var b=SkillAPI.getSkillsFrom(a);if(b==null)break;var i=b.getSkill(r.id).orElse(null);
            if(i==null||i.getTag()==null||!i.getTag().hasUUID(TAG)||!a.getUUID().equals(i.getTag().getUUID(TAG)))break;
            i.getTag().remove(TAG);
            if(!i.isToggled()||l!=null&&(l.i!=i||l.b!=b||l.foreignBit)){b.checkAndMarkDirty(i);break;}
            boolean ourEffect=l!=null&&l.effect!=null&&!l.foreignEffect&&a.getEffect(r.effect())==l.effect;
            // Tuner has no native off callback which clears FATE_CHANGE. Let its vanilla duration run out.
            // Survivor and Water Breathing remove their native effect, as do the immediate regeneration stances. If identity cannot
            // be established after a reload, merge or replacement, leave the finite effect alone.
            i.setToggled(false);if(ourEffect)i.onToggleOff(a);b.checkAndMarkDirty(i);break;
        }
    }
    static void pre(EntityTickEvent.Pre e){
        if(!(e.getEntity() instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||!a.getPersistentData().contains(TAG)||INSTALL.get()!=null)return;
        var l=ACTIVE.get(a);
        if(l==null||l.foreignBit||l.foreignEffect||!l.i.isToggled()||a.getEffect(l.r.effect())!=l.effect
            ||w.getGameTime()>=l.until||!pinned()||!l.r.enabled()||!need(l,true)||!scene(a,l.t)
            ||l.r.polled()&&nativelyScheduled(l)||!learned(a,l.b,l.i,l.r)
            ||contenders(l.b,l.i)||!l.i.canInteractSkill(a)||!l.i.canBeToggled(a))close(a);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        if(e.getEntity() instanceof Mob a&&a.getPersistentData().contains(TAG))close(a);
        for(var l:List.copyOf(ACTIVE.values()))if(e.getEntity()==l.t)close(l.a);
    }
    static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        for(var l:List.copyOf(ACTIVE.values()))if(l.a.level() instanceof ServerLevel w&&w.getServer()==e.getServer())close(l.a);
    }
    static void register(){
        SkillEvents.REMOVE_SKILL.register((i,e,m)->{
            if(e instanceof Mob a&&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()&&ACTIVE.containsKey(a)&&ACTIVE.get(a).i==i)close(a);
            return EventResult.pass();
        });
    }
}
