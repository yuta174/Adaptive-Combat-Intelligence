package dev.tensura.aci;

import java.lang.reflect.Field;
import net.minecraft.core.registries.BuiltInRegistries;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.skill.UniqueSkills;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Exact paid native Mysticism mode zero and the provider's own nonplayer control effect. */
public enum ScopedMysticFixation implements AciApi.Adapter {
    INPUT;
    public static final String SKILL="io.github.Memoires.mysticism.ability.skill.unique.CoalescenceSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("mysticism:coalescence");
    private static final ResourceLocation STATUS=ResourceLocation.parse("mysticism:fixation");
    private static final String MARK="tensura_aci_mystic_fixation_v1";
    private static final int COST=1000,TICKS=200,COOLDOWN=30;
    public interface Woven {}
    private static final class Frame{
        final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key;
        boolean entered,attempted,paid,selected,claimed,done,revoked;
        MobEffectInstance own;
        Frame(Mob a,Mob t,ManasSkillInstance i,int key){this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();}
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final Map<Mob,Frame> LEASES=new WeakHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Profile{static final boolean MATCH=OfflinePackProjectileProfile.matches();}
    private static net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect(){
        return BuiltInRegistries.MOB_EFFECT.getHolder(STATUS).orElse(null);
    }
    private static TensuraMobEffectInstance info(MobEffectInstance e){return (TensuraMobEffectInstance)(Object)e;}
    private static CompoundTag marker(MobEffectInstance e){
        if(e==null)return null;var t=info(e).tensura$getTag();
        return t!=null&&t.contains(MARK,Tag.TAG_COMPOUND)?t.getCompound(MARK):null;
    }
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.mysticFixation
            &&Profile.MATCH&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==3&&i.getSkill() instanceof Woven
            &&SKILL.equals(i.getSkill().getClass().getName());
    }
    private record Config(Field owner,Field[] options){}
    private static final String[] NAMES={"fixationCost","fixationRange","fixationRangeMastery","fixationDuration",
        "fixationDurationMastered","fixationCooldown","fixationCooldownMastered"};
    private static final double[] RULE={COST,10,15,TICKS,400,COOLDOWN,15};
    private static final ClassValue<Optional<Config>> CONFIG=new ClassValue<>(){
        protected Optional<Config> computeValue(Class<?> type){
            if(!SKILL.equals(type.getName()))return Optional.empty();
            try{
                var owner=type.getDeclaredField("CONFIG");if(!owner.trySetAccessible())return Optional.empty();
                var values=new Field[NAMES.length];
                for(int k=0;k<NAMES.length;k++)values[k]=owner.getType().getField(NAMES[k]);
                return Optional.of(new Config(owner,values));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return Optional.empty();}
        }
    };
    private static boolean config(Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof TensuraSkill s)||s.getMagiculeCost(a,i,0)!=COST||s.getAuraCost(a,i,0)!=0)return false;
        try{
            var binding=CONFIG.get(i.getSkill().getClass()).orElse(null);
            if(binding==null)return false;
            var c=binding.owner().get(null);if(c==null)return false;
            for(int k=0;k<RULE.length;k++)if(!(binding.options()[k].get(c) instanceof Number n)||n.doubleValue()!=RULE[k])return false;
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }
    private static boolean qualified(Mob a,Mob t,ManasSkillInstance i){
        if(!matches(i)||effect()==null||(a.getClass()!=GoblinEntity.class&&!VerifiedLanes.fieldAddonInput(a,t,i))||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||t.isInvulnerable()||!t.isPickable()
            ||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()||a.getTarget()!=t||t.getTarget()!=a
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!a.hasLineOfSight(t)||a.distanceToSqr(t)>81D
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)
            ||SerpentLance.summoned(t)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||i.shouldRemove()||i.isMastered(a)||i.getMastery()<0
            ||!i.canInteractSkill(a)||!config(a,i)||!t.getAttributes().hasAttribute(Attributes.MOVEMENT_SPEED))return false;
        var book=SkillAPI.getSkillsFrom(a);var recipient=SkillAPI.getSkillsFrom(t);
        return book!=null&&book.getSkill(ID).orElse(null)==i&&recipient!=null&&recipient.getSkill(UniqueSkills.ANTI_SKILL.get()).isEmpty();
    }
    private static boolean budget(Mob a){
        var x=TensuraStorages.getExistenceFrom(a);double m=EnergyHelper.getMaxMagicule(a);
        return x!=null&&Double.isFinite(m)&&m>0&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getMagicule()>=COST+Math.max(1,m*.1);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!qualified(a,t,i)||!i.canActivateSkill(a,0)||i.onCoolDown(0)
            ||a.level().getGameTime()<NEXT.getOrDefault(a,0L)||t.hasEffect(effect())||t.getAttributeValue(Attributes.MOVEMENT_SPEED)<=0
            ||!budget(a))return false;
        return a.distanceToSqr(t)>=4&&loaded((ServerLevel)a.level(),a.getEyePosition(),t.getEyePosition());
    }
    private static boolean loaded(ServerLevel w,Vec3 p,Vec3 end){
        var b=new AABB(p,end).inflate(2);
        return w.getWorldBorder().isWithinBounds(b)&&DirectVoiceCannon.loaded(w,new Vec3(b.minX,b.minY,b.minZ),new Vec3(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean ray(Mob a,Mob t){
        var from=a.getEyePosition();
        return loaded((ServerLevel)a.level(),from,from.add(a.getLookAngle().scale(10D)))
            &&ObjectSelectionHelper.getTargetingEntity(a,10D,false,true)==t;
    }
    static boolean aim(Mob a,LivingEntity target,ManasSkillInstance i){
        if(!(target instanceof Mob t)||t!=a.getTarget()||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return ray(a,t);
    }
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public int mode(){return 0;}
    public double range(Mob a,ManasSkillInstance i){return 9;}
    public double priority(){return 72;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public boolean pressed(){return true;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean press(Mob a,LivingEntity target,ManasSkillInstance i,int key,BooleanSupplier nativeInput){
        if(ACTIVE.get()!=null||!(target instanceof Mob t)||!aim(a,t,i))return false;
        var f=new Frame(a,t,i,key);ACTIVE.set(f);
        try{
            boolean ok=nativeInput.getAsBoolean();
            f.done=ok&&f.paid&&f.own!=null&&t.getEffect(effect())==f.own&&marker(f.own)!=null&&!f.revoked
                &&i.getCoolDown(0)==COOLDOWN&&qualified(a,t,i);
            if(f.done)LEASES.put(t,f);
            return f.done;
        }finally{
            if(!f.done&&f.own!=null&&t.getEffect(effect())==f.own&&marker(f.own)!=null)t.removeEffect(effect());
            ACTIVE.remove();
        }
    }
    private static Frame active(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.a==a?f:null;}
    private static boolean current(Frame f){
        var slots=TensuraStorages.getAbilityFrom(f.a);
        return !f.revoked&&slots!=null&&slots.isAbilityInActivePreset(f.key,f.i.getSkill(),0)&&qualified(f.a,f.t,f.i)
            &&f.i.canActivateSkill(f.a,0)&&!f.i.onCoolDown(0)&&!f.t.hasEffect(effect());
    }
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=active(a);if(f==null)return true;
        if(f.entered||f.i!=i||f.key!=key||mode!=0||!current(f))return false;
        f.entered=true;return true;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier nativePay){
        var f=active(a);if(f==null)return nativePay.getAsBoolean();
        if(!f.entered||f.attempted||f.i!=i||mode!=0||!current(f)||!ray(f.a,f.t)||!budget(f.a))return true;
        f.attempted=true;NEXT.put(f.a,f.w.getGameTime()+100L);
        var x=TensuraStorages.getExistenceFrom(a);double mp=x.getMagicule(),ap=x.getAura();
        f.paid=!nativePay.getAsBoolean()&&x==TensuraStorages.getExistenceFrom(a)
            &&Math.abs(mp-x.getMagicule()-COST)<1e-6&&x.getAura()==ap;
        return !f.paid;
    }
    public static LivingEntity select(LivingEntity a,double range,boolean one,boolean two,Supplier<LivingEntity> original){
        var f=active(a);if(f==null)return original.get();
        if(!f.paid||f.selected||range!=10D||one||!two||!current(f))return null;
        var observed=original.get();
        f.selected=observed==f.t&&current(f);
        return f.selected?f.t:null;
    }
    public static boolean apply(LivingEntity recipient,MobEffectInstance proposed,BooleanSupplier original){
        var f=ACTIVE.get();if(f==null)return original.getAsBoolean();
        if(!f.selected||f.claimed||recipient!=f.t||!proposed.is(effect())||proposed.getDuration()!=TICKS
            ||proposed.getAmplifier()!=0||!current(f)||!ray(f.a,f.t))return false;
        f.claimed=true;
        return original.getAsBoolean();
    }
    /** Bind the exact native addEffect, not an alternate effect-writing path. */
    public static boolean install(LivingEntity recipient,MobEffectInstance proposed,BooleanSupplier original){
        var f=ACTIVE.get();if(f==null)return original.getAsBoolean();
        if(!f.claimed||f.own!=null||recipient!=f.t||!proposed.is(effect())||!current(f))return false;
        var tag=new CompoundTag();
        tag.putUUID("source",f.a.getUUID());tag.putUUID("target",f.t.getUUID());tag.putLong("until",f.w.getGameTime()+TICKS+1);
        info(proposed).tensura$getOrCreateTag().put(MARK,tag);
        f.own=proposed;
        return original.getAsBoolean();
    }
    public record Visibility(CompoundTag original,int ticks,int amp) {}
    public static Visibility beforeMerge(MobEffectInstance current){
        var tag=marker(current);
        return tag==null?null:new Visibility(tag.copy(),current.getDuration(),current.getAmplifier());
    }
    public static void afterMerge(MobEffectInstance current,MobEffectInstance added,Visibility previous){
        if(previous==null)return;
        var nativeTag=info(current).tensura$getTag();var copy=nativeTag==null?new CompoundTag():nativeTag.copy();
        boolean replaced=(added.getAmplifier()>previous.amp
            ||added.getAmplifier()==previous.amp&&(added.isInfiniteDuration()||added.getDuration()>previous.ticks))
            &&current.getAmplifier()==added.getAmplifier()&&current.getDuration()==added.getDuration();
        var incoming=marker(added);
        if(replaced){
            copy.remove(MARK);
            if(incoming!=null)copy.put(MARK,incoming.copy());
        }else copy.put(MARK,previous.original.copy());
        info(current).tensura$setTag(copy);
    }
    static void pre(EntityTickEvent.Pre e){
        if(!(e.getEntity() instanceof Zombie t)||t.getClass()!=Zombie.class||!(t.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||!net.neoforged.fml.ModList.get().isLoaded("mysticism"))return;
        var type=effect();if(type==null)return;
        var f=LEASES.get(t);
        var current=t.getEffect(type);var tag=marker(current);
        if(tag==null){if(f!=null)LEASES.remove(t);return;}
        if(!tag.hasUUID("target")||!tag.getUUID("target").equals(t.getUUID()))return;
        boolean keep=f!=null&&f.done&&f.own==current&&!f.revoked&&f.w==w&&tag.hasUUID("source")
            &&tag.getUUID("source").equals(f.a.getUUID())&&w.getGameTime()<tag.getLong("until")
            &&qualified(f.a,t,f.i);
        if(!keep){
            LEASES.remove(t);
            if(t.getEffect(effect())==current&&marker(current)!=null)t.removeEffect(effect());
        }
    }
    private static boolean changed(Frame f,LivingChangeTargetEvent e){
        return e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a;
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        var f=ACTIVE.get();if(f!=null&&changed(f,e))f.revoked=true;
        for(var x:LEASES.values())if(changed(x,e))x.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        var ent=e.getEntity();var f=ACTIVE.get();
        if(f!=null&&(ent==f.a||ent==f.t))f.revoked=true;
        LEASES.entrySet().removeIf(x->{
            var owns=x.getValue();if(ent!=owns.t&&ent!=owns.a)return false;owns.revoked=true;return true;
        });
    }
    static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        LEASES.entrySet().removeIf(x->x.getValue().w.getServer()==e.getServer());
        NEXT.keySet().removeIf(a->a.level() instanceof ServerLevel w&&w.getServer()==e.getServer());
    }
}
