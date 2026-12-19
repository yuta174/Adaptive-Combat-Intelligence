package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.unique.DegenerateSkill;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import io.github.manasmods.tensura.data.TensuraTags;
import io.github.manasmods.tensura.entity.human.ShizuEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.WeakHashMap;
import java.util.function.*;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Admit only native Degenerate Separate's self-cleanse branch, with both original rays clear. */
public final class ShizuPoisonCleanse {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:degenerate");
    private static final ResourceLocation SHIZU=ResourceLocation.parse("tensura:shizu");
    private static final int MODE=2, MIN_TICKS=32;
    private static final double BASE_COST=100;
    private static final ThreadLocal<Input> ACTIVE=new ThreadLocal<>();
    // Native pays before removeEffect posts its vetoable event. Do not burn
    // energy on the same affliction again if another mod vetoed native removal.
    private static final WeakHashMap<Mob,MobEffectInstance> ATTEMPTED=new WeakHashMap<>();
    private static final class Input {
        final Mob actor;
        final LivingEntity target;
        final ManasSkillInstance skill;
        final MobEffectInstance affliction;
        final NativeSlot slot;
        boolean storing,dispatch,entered,entityRay,blockRay,attempted,removed;
        Input(Mob a,ManasSkillInstance i,MobEffectInstance p,NativeSlot slot){
            actor=a;target=a.getTarget();skill=i;affliction=p;this.slot=slot;
        }
    }
    private static final class Declined extends RuntimeException{
        Declined(){super(null,null,false,false);}
    }
    private ShizuPoisonCleanse(){}
    private static boolean enabled(){
        return (Settings.shizuPoisonCleanse||Settings.shizuWitherCleanse)&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters;
    }
    private static boolean qualifiedAffliction(MobEffectInstance effect){
        if(effect==null)return false;
        var holder=effect.getEffect();
        // Keep the existing Poison ceiling; Wither is admitted separately at levels I and II only.
        return holder.equals(MobEffects.POISON)&&Settings.shizuPoisonCleanse&&effect.getAmplifier()<=2
            ||holder.equals(MobEffects.WITHER)&&Settings.shizuWitherCleanse&&effect.getAmplifier()<=1;
    }
    private static boolean noSeverance(LivingEntity a){
        var effects=TensuraStorages.getEffectFrom(a);
        return effects!=null&&Float.isFinite(effects.getSeveranceAmount())&&effects.getSeveranceAmount()==0;
    }
    private static boolean base(Mob a,LivingEntity target,ManasSkillInstance i,MobEffectInstance affliction){
        if(!enabled()||a.getClass()!=ShizuEntity.class||!SHIZU.equals(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()))
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||l.getEntity(a.getUUID())!=a
            ||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()||!a.isAlive()||a.isRemoved()||a.isBaby()
            ||a.isNoAi()||a.isSleeping()||a.isVehicle()||a.isPassenger()||!a.onGround()||a.isInWaterOrBubble()
            ||a.isUsingItem()||a.isShiftKeyDown()||a.swinging||a.hasInfiniteMaterials()
            ||Combat.operatorDisabled(a)||Settings.blocked.contains(SHIZU.toString())
            ||!NativeOwnership.confirmedUnowned(a)||StockCastOwnership.blocksAci(a)||SerpentLance.summoned(a)
            ||Combat.progressionBusy(a)||ArchMagicSense.owned(a)||a.getTarget()!=target
            ||target!=null&&(!(target instanceof Mob mob)||!(mob instanceof Enemy)||!mob.isAlive()||mob.level()!=l
                ||l.getEntity(mob.getUUID())!=mob||!NativeOwnership.confirmedUnowned(mob)||StockCastOwnership.blocksAci(mob)
                ||!BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace().equals("minecraft")
                ||!a.canAttack(mob)||mob.isAlliedTo(a)||a.isAlliedTo(mob))
            ||l.players().stream().anyMatch(p->p.distanceToSqr(a)<24*24)
            ||i==null||i.getSkill().getClass()!=DegenerateSkill.class||!ID.equals(i.getSkillId())||i.getModes()!=3
            ||i.isToggled()||i.isTemporarySkill()||i.shouldRemove()||!i.canInteractSkill(a)||!i.canActivateSkill(a,MODE)
            ||i.isMastered(a)||i.onCoolDown(MODE)||!Double.isFinite(i.getMastery())||i.getMastery()<0
            ||!qualifiedAffliction(affliction)||a.getEffect(affliction.getEffect())!=affliction||affliction.getEffect().is(TensuraTags.MobEffects.SKILL_BUFF)
            ||affliction.getDuration()<MIN_TICKS||affliction.getAmplifier()<0||!noSeverance(a)
            ||a.getActiveEffects().stream().anyMatch(e->e!=affliction&&!e.getEffect().is(TensuraTags.MobEffects.SKILL_BUFF)))return false;
        var book=SkillAPI.getSkillsFrom(a);var x=TensuraStorages.getExistenceFrom(a);var abilities=TensuraStorages.getAbilityFrom(a);
        var cfg=ConfigRegistry.getConfig(UniqueSkillConfig.class).Degenerate;
        return book!=null&&book.getSkill(ID).orElse(null)==i&&book.getHeldSkills().isEmpty()&&abilities!=null
            &&x!=null&&x.getHarvestTick()<=0&&x.getHarvestGiftTick()<=0&&Double.isFinite(x.getMagicule())
            &&x.getMagicule()>=BASE_COST*(1+affliction.getAmplifier())&&Double.isFinite(x.getAura())
            &&cfg!=null&&cfg.separateCooldown==5&&((DegenerateSkill)i.getSkill()).getMagiculeCost(a,i,MODE)==BASE_COST
            &&((DegenerateSkill)i.getSkill()).getAuraCost(a,i,MODE)==0;
    }
    private static boolean miss(Level l,BlockHitResult h){
        return h!=null&&h.getType()==HitResult.Type.MISS&&l.hasChunkAt(h.getBlockPos())
            &&l.getWorldBorder().isWithinBounds(h.getBlockPos())&&l.getBlockState(h.getBlockPos()).isAir();
    }
    private static boolean emptyRays(Mob a,ServerLevel l){
        Vec3 eye=a.getEyePosition(),end=eye.add(a.getViewVector(1).scale(5.1));
        return DirectVoiceCannon.loaded(l,eye,end)&&ObjectSelectionHelper.getTargetingEntity(a,4,false)==null
            &&miss(l,ObjectSelectionHelper.getPlayerPOVHitResult(l,a,ClipContext.Fluid.NONE,5));
    }
    private static boolean ready(Input f,ManasSkillInstance i,int mode){
        if(i!=f.skill||mode!=MODE||!base(f.actor,f.target,i,f.affliction))return false;
        var a=TensuraStorages.getAbilityFrom(f.actor);
        return a.getActivePreset()==f.slot.preset()&&a.isAbilityInActivePreset(f.slot.index(),i.getSkill(),MODE);
    }
    static void tick(EntityTickEvent.Post e){
        if(!enabled()||e.getEntity().getClass()!=ShizuEntity.class||!(e.getEntity() instanceof Mob a)
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||(a.tickCount&3)!=0||ACTIVE.get()!=null)return;
        var poison=a.getEffect(MobEffects.POISON);
        var wither=a.getEffect(MobEffects.WITHER);
        var affliction=qualifiedAffliction(poison)?poison:qualifiedAffliction(wither)?wither:null;
        if(affliction==null){ATTEMPTED.remove(a);return;}
        if(ATTEMPTED.get(a)==affliction)return;
        var book=SkillAPI.getSkillsFrom(a);var i=book==null?null:book.getSkill(ID).orElse(null);
        if(!base(a,a.getTarget(),i,affliction)||!emptyRays(a,l))return;
        var abilities=TensuraStorages.getAbilityFrom(a);
        if(abilities.getAbilitySlots(abilities.getActivePreset()).stream().anyMatch(x->x.getSkill()==i.getSkill()))return;
        var slot=NativeSlot.choose(a,i,MODE,true);if(slot==null||!slot.temporary())return;
        slot.perform(a,i,MODE,()->{
            var f=new Input(a,i,affliction,slot);ACTIVE.set(f);
            try{book.startHoldSkill(i,slot.index(),MODE);return f.removed;}
            catch(Declined ignored){return false;}
            finally{
                ACTIVE.remove();
                var it=book.getHeldSkills().iterator();
                while(it.hasNext())if(it.next().matches(i.getSkill(),MODE,slot.index())){
                    it.remove();i.getSkill().removeAttributeModifiers(i,a,MODE);
                }
            }
        });
    }
    private static Input scope(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.actor==a?f:null;}
    public static boolean scoped(LivingEntity a){return scope(a)!=null;}
    public static boolean store(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier orig){
        var f=scope(a);if(f==null)return orig.getAsBoolean();
        if(f.storing||f.entered||f.slot.index()!=key||!ready(f,i,mode))return false;
        f.storing=true;try{return orig.getAsBoolean();}finally{f.storing=false;}
    }
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable orig){
        var f=scope(a);if(f==null){orig.run();return;}
        if(!f.storing||f.dispatch||f.entered||f.slot.index()!=key||!ready(f,i,mode)
            ||!emptyRays(f.actor,(ServerLevel)f.actor.level()))return;
        f.dispatch=true;try{orig.run();}finally{f.dispatch=false;}
    }
    public static boolean claim(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=scope(a);if(f==null)return true;
        if(!f.dispatch||f.entered||f.slot.index()!=key||!ready(f,i,mode))return false;
        f.entered=true;return true;
    }
    public static LivingEntity pick(LivingEntity a,double range,boolean fluids,Supplier<LivingEntity> orig){
        var f=scope(a);if(f==null)return orig.get();
        if(!f.entered||f.entityRay||range!=4||fluids||!ready(f,f.skill,MODE))throw new Declined();
        var hit=orig.get();if(hit!=null)throw new Declined();
        f.entityRay=true;return hit;
    }
    public static BlockHitResult block(Level l,Entity a,ClipContext.Fluid fluid,double range,Supplier<BlockHitResult> orig){
        var f=a instanceof LivingEntity b?scope(b):null;if(f==null)return orig.get();
        if(!f.entityRay||f.blockRay||f.actor.level()!=l||fluid!=ClipContext.Fluid.NONE||range!=5
            ||!ready(f,f.skill,MODE))throw new Declined();
        var hit=orig.get();if(!miss(l,hit))throw new Declined();
        f.blockRay=true;return hit;
    }
    public static boolean cleanse(LivingEntity receiver,Predicate<Holder<MobEffect>> predicate,double cost,
            LivingEntity actor,ManasSkillInstance i,int mode,BooleanSupplier orig){
        var f=scope(actor);if(f==null)return orig.getAsBoolean();
        if(!f.entityRay||!f.blockRay||f.attempted||receiver!=actor||cost!=BASE_COST||!ready(f,i,mode)
            ||!predicate.test(f.affliction.getEffect())||actor.getActiveEffects().stream()
                .anyMatch(e->e!=f.affliction&&predicate.test(e.getEffect())))throw new Declined();
        f.attempted=true;ATTEMPTED.put(f.actor,f.affliction);
        f.removed=orig.getAsBoolean();return f.removed;
    }
}
