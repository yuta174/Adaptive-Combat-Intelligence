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

/** Exact paid native Mysticism counter stance and first physical response to the original opponent only. */
public enum ScopedMysticCounter implements AciApi.Adapter {
    INPUT;
    public static final String SKILL="io.github.Memoires.mysticism.ability.skill.unique.RestrictedSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("mysticism:restricted");
    private static final ResourceLocation STATUS=ResourceLocation.parse("mysticism:countering");
    private static final String MARK="tensura_aci_mystic_counter_v1";
    private static final int COST=1500,TICKS=60,COOLDOWN=15;
    public interface Woven {}
    private static final class Frame{
        final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key;
        boolean entered,attempted,paid,claimed,done,revoked;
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
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.mysticCounter
            &&Profile.MATCH&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==2&&i.getSkill() instanceof Woven
            &&SKILL.equals(i.getSkill().getClass().getName());
    }
    private record Config(Field owner,Field[] options){}
    private static final String[] NAMES={"counterStateDuration","counterStateDurationMastered","counterImbalanceDuration","counterCooldown","counterCooldownMastered"};
    private static final double[] RULE={TICKS,100,100,COOLDOWN,COOLDOWN};
    public interface Guard {}
    private static final ResourceLocation IMBALANCE=ResourceLocation.parse("mysticism:imbalanced");
    private static boolean clear(Mob t){
        var h=BuiltInRegistries.MOB_EFFECT.getHolder(IMBALANCE).orElse(null);
        return h!=null&&!t.hasEffect(h);
    }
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
        if(!(i.getSkill() instanceof io.github.manasmods.tensura.ability.skill.Skill s)||s.getMagiculeCost(a,i,1)!=0||s.getAuraCost(a,i,1)!=COST||s.nextMode(a,i,0,false)!=1)return false;
        try{
            var binding=CONFIG.get(i.getSkill().getClass()).orElse(null);
            if(binding==null)return false;
            var c=binding.owner().get(null);if(c==null)return false;
            for(int k=0;k<RULE.length;k++)if(!(binding.options()[k].get(c) instanceof Number n)||n.doubleValue()!=RULE[k])return false;
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }
    private static boolean qualified(Mob a,Mob t,ManasSkillInstance i){
        if(!matches(i)||effect()==null||!(effect().value() instanceof Guard)||(a.getClass()!=GoblinEntity.class&&!VerifiedLanes.fieldAddonInput(a,t,i))||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||t.isInvulnerable()||!t.isPickable()
            ||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()||a.getTarget()!=t||t.getTarget()!=a
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!a.hasLineOfSight(t)||a.distanceToSqr(t)>16D
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)
            ||SerpentLance.summoned(t)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||i.shouldRemove()||i.isMastered(a)||i.getMastery()<0
            ||i.getTag()!=null&&i.getTag().getBoolean("shouldRemoveWithoutCooldown")||!i.canInteractSkill(a)||!config(a,i)||!t.getAttributes().hasAttribute(Attributes.MOVEMENT_SPEED))return false;
        var book=SkillAPI.getSkillsFrom(a);var recipient=SkillAPI.getSkillsFrom(t);
        return book!=null&&book.getSkill(ID).orElse(null)==i&&recipient!=null&&recipient.getSkill(UniqueSkills.ANTI_SKILL.get()).isEmpty();
    }
    private static boolean budget(Mob a){
        var x=TensuraStorages.getExistenceFrom(a);double m=EnergyHelper.getMaxAura(a);
        return x!=null&&Double.isFinite(m)&&m>0&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getAura()>=COST+Math.max(1,m*.1);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!qualified(a,t,i)||!i.canActivateSkill(a,1)||i.onCoolDown(1)
            ||a.level().getGameTime()<NEXT.getOrDefault(a,0L)||a.hasEffect(effect())||!clear(t)||!budget(a))return false;
        var hit=a.getLastDamageSource();
        return hit!=null&&hit.getEntity()==t&&hit.getDirectEntity()==t&&a.getLastHurtByMob()==t
            &&io.github.manasmods.tensura.damage.TensuraDamageHelper.isPhysicalAttack(hit);
    }
    static boolean aim(Mob a,LivingEntity target,ManasSkillInstance i){return target==a.getTarget()&&candidate(a,i);}
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public int mode(){return 1;}
    public double range(Mob a,ManasSkillInstance i){return 4;}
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
            f.done=ok&&f.paid&&f.own!=null&&a.getEffect(effect())==f.own&&marker(f.own)!=null&&!f.revoked
                &&qualified(a,t,i);
            if(f.done)LEASES.put(a,f);
            return f.done;
        }finally{
            if(!f.done&&f.own!=null&&a.getEffect(effect())==f.own&&marker(f.own)!=null)a.removeEffect(effect());
            ACTIVE.remove();
        }
    }
    private static Frame active(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.a==a?f:null;}
    private static boolean current(Frame f){
        var slots=TensuraStorages.getAbilityFrom(f.a);
        return !f.revoked&&slots!=null&&slots.isAbilityInActivePreset(f.key,f.i.getSkill(),1)&&qualified(f.a,f.t,f.i)
            &&f.i.canActivateSkill(f.a,1)&&!f.i.onCoolDown(1)&&!f.a.hasEffect(effect())&&clear(f.t);
    }
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=active(a);if(f==null)return true;
        if(f.entered||f.i!=i||f.key!=key||mode!=1||!current(f))return false;
        f.entered=true;return true;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier nativePay){
        var f=active(a);if(f==null)return nativePay.getAsBoolean();
        if(!f.entered||f.attempted||f.i!=i||mode!=1||!current(f)||!budget(f.a))return true;
        f.attempted=true;NEXT.put(f.a,f.w.getGameTime()+100L);
        var x=TensuraStorages.getExistenceFrom(a);double mp=x.getMagicule(),ap=x.getAura();
        f.paid=!nativePay.getAsBoolean()&&x==TensuraStorages.getExistenceFrom(a)
            &&Math.abs(ap-x.getAura()-COST)<1e-6&&x.getMagicule()==mp;
        return !f.paid;
    }
    public static boolean install(LivingEntity recipient,MobEffectInstance proposed,BooleanSupplier original){
        var f=active(recipient);if(f==null)return original.getAsBoolean();
        if(!f.paid||f.own!=null||!proposed.is(effect())||proposed.getDuration()!=TICKS||proposed.getAmplifier()!=0||!current(f))return false;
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
    private static final ThreadLocal<Frame> REACTION=new ThreadLocal<>();
    public static boolean react(LivingEntity actor,net.minecraft.world.damagesource.DamageSource hit,BooleanSupplier original){
        if(!(actor instanceof Mob a)||effect()==null)return original.getAsBoolean();
        var current=a.getEffect(effect());
        if(marker(current)==null)return original.getAsBoolean();
        var f=LEASES.get(a);
        // true lets incoming damage through unchanged. Never intercept a third party.
        if(f==null||!f.done||f.own!=current||f.revoked||REACTION.get()!=null||hit.getEntity()!=f.t||hit.getDirectEntity()!=f.t
            ||f.w.getGameTime()>=marker(current).getLong("until")||!qualified(a,f.t,f.i)||!clear(f.t))return true;
        REACTION.set(f);
        try{return original.getAsBoolean()||!f.claimed;}finally{REACTION.remove();}
    }
    public static boolean apply(LivingEntity recipient,MobEffectInstance proposed,Entity source,BooleanSupplier original){
        var f=REACTION.get();if(f==null||source!=f.a)return original.getAsBoolean();
        var h=BuiltInRegistries.MOB_EFFECT.getHolder(IMBALANCE).orElse(null);
        if(f.claimed||f.revoked||h==null||recipient!=f.t||!proposed.is(h)||proposed.getDuration()!=100||proposed.getAmplifier()!=0
            ||f.a.hasEffect(effect())||!f.i.onCoolDown(1)||!qualified(f.a,f.t,f.i)||!clear(f.t))return false;
        f.claimed=true;
        return original.getAsBoolean();
    }
    static void pre(EntityTickEvent.Pre e){
        if(!(e.getEntity() instanceof Mob a)
            ||(a.getClass()!=GoblinEntity.class&&a.getClass()!=io.github.manasmods.tensura.entity.monster.OrcEntity.class
                &&a.getClass()!=io.github.manasmods.tensura.entity.monster.LizardmanEntity.class)
            ||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||!net.neoforged.fml.ModList.get().isLoaded("mysticism"))return;
        var type=effect();if(type==null)return;
        var f=LEASES.get(a);
        var current=a.getEffect(type);var tag=marker(current);
        if(tag==null){if(f!=null)LEASES.remove(a);return;}
        if(!tag.hasUUID("source")||!tag.getUUID("source").equals(a.getUUID()))return;
        boolean keep=f!=null&&f.done&&f.own==current&&!f.revoked&&f.w==w&&tag.hasUUID("target")
            &&tag.getUUID("target").equals(f.t.getUUID())&&w.getGameTime()<tag.getLong("until")&&qualified(a,f.t,f.i);
        if(!keep){
            LEASES.remove(a);
            if(a.getEffect(type)==current&&marker(current)!=null)a.removeEffect(type);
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
