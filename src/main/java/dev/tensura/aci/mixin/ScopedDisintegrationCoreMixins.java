package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedAscensionDisintegration;
import dev.tensura.aci.ScopedAzraelRetribution;
import dev.tensura.aci.ScopedSarielFortitudeDrain;
import dev.tensura.aci.ScopedAstarothPhantasmal;
import dev.tensura.aci.ScopedZombieBreath;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.Map;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

public final class ScopedDisintegrationCoreMixins {
 private static final String D="Lnet/minecraft/world/damagesource/DamageSource;";
 private static final String E="Lnet/minecraft/world/entity/Entity;";
 private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
 private static final String T="Lnet/minecraft/world/effect/MobEffectInstance;";
 private static final String ADD="addEffect("+T+E+")Z";
 private static final String FORCE="forceAddEffect("+T+E+")V";
 private static final String GET="Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;";
 private static final String PUT="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;";
 private static final String ATMAP="Lnet/minecraft/world/entity/ai/attributes/AttributeMap;";
 @Mixin(value=LivingEntity.class,remap=false)
 abstract static class Status implements ScopedAscensionDisintegration.EffectAccess {
    @WrapMethod(method=FORCE)
    private void aci$nativeForceScope(MobEffectInstance e,Entity source,Operation<Void> stock){
        ScopedAscensionDisintegration.force((LivingEntity)(Object)this,e,source,()->stock.call(e,source));
    }
    @WrapOperation(method=FORCE,require=1,at=@At(value="INVOKE",target=PUT))
    private Object aci$exactNativeCarrier(Map<?,?> map,Object key,Object next,Operation<Object> stock){
        return ScopedAscensionDisintegration.forcePut((LivingEntity)(Object)this,map,key,next,()->stock.call(map,key,next));
    }
    @Inject(method=ADD,at=@At("HEAD"),cancellable=true,require=1)
    private void aci$denyReplay(MobEffectInstance e,Entity source,CallbackInfoReturnable<Boolean> cb){
        if(ScopedAscensionDisintegration.privateProposal(e))cb.setReturnValue(false);
    }
    @WrapOperation(method=ADD,require=1,at=@At(value="INVOKE",target=GET))
    private Object aci$ordinaryAddedSeesOwnOld(Map<?,?> map,Object key,Operation<Object> stock,@Local(argsOnly=true) MobEffectInstance e,
            @Share("disintegrationAdmission") LocalRef<ScopedAscensionDisintegration.Admission> plan){
        Object observed=stock.call(map,key);
        plan.set(ScopedAscensionDisintegration.foreignObserved((LivingEntity)(Object)this,e,observed));return observed;
    }
    @Inject(method=ADD,require=1,at=@At(value="INVOKE",target="Lnet/neoforged/bus/api/IEventBus;post(Lnet/neoforged/bus/api/Event;)Lnet/neoforged/bus/api/Event;",shift=At.Shift.AFTER))
    private void aci$routeMaterialForeignOnly(MobEffectInstance e,Entity source,CallbackInfoReturnable<Boolean> cb,
            @Local(ordinal=1) LocalRef<MobEffectInstance> previous,@Share("disintegrationAdmission") LocalRef<ScopedAscensionDisintegration.Admission> plan){
        if(ScopedAscensionDisintegration.foreignAfterAdded((LivingEntity)(Object)this,e,plan.get()))previous.set(null);
    }
    @Inject(method=ADD,require=1,at=@At(value="INVOKE",target=PUT),cancellable=true)
    private void aci$admitLateForeignPut(MobEffectInstance e,Entity source,CallbackInfoReturnable<Boolean> cb,
            @Share("disintegrationAdmission") LocalRef<ScopedAscensionDisintegration.Admission> plan){
        if(!ScopedAscensionDisintegration.foreignCommit((LivingEntity)(Object)this,e,plan.get(),true))cb.setReturnValue(false);
    }
    @Inject(method=ADD,require=1,at=@At(value="INVOKE",target=T+"update("+T+")Z"),cancellable=true)
    private void aci$preserveIneffectiveForeignUpdate(MobEffectInstance e,Entity source,CallbackInfoReturnable<Boolean> cb,
            @Share("disintegrationAdmission") LocalRef<ScopedAscensionDisintegration.Admission> plan){
        if(!ScopedAscensionDisintegration.foreignCommit((LivingEntity)(Object)this,e,plan.get(),false))cb.setReturnValue(false);
    }
    @WrapOperation(method="removeEffectNoUpdate",require=1,at=@At(value="INVOKE",target="Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object aci$nativeExactCure(Map<?,?> map,Object key,Operation<Object> stock){
        return ScopedAscensionDisintegration.removeKey((LivingEntity)(Object)this,map,key,()->stock.call(map,key));
    }
    @WrapOperation(method="onEffectUpdated",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/effect/MobEffect;removeAttributeModifiers("+ATMAP+")V"))
    private void aci$ownedRefresh(MobEffect type,AttributeMap map,Operation<Void> stock,@Local(argsOnly=true) MobEffectInstance e){
        ScopedAscensionDisintegration.removedAttributes((LivingEntity)(Object)this,e,type,map,false,()->stock.call(type,map));
    }
    @WrapOperation(method="onEffectRemoved",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/effect/MobEffect;removeAttributeModifiers("+ATMAP+")V"))
    private void aci$ownedExpiry(MobEffect type,AttributeMap map,Operation<Void> stock,@Local(argsOnly=true) MobEffectInstance e){
        ScopedAscensionDisintegration.removedAttributes((LivingEntity)(Object)this,e,type,map,true,()->stock.call(type,map));
    }
    @WrapOperation(method={"onEffectAdded","onEffectUpdated"},require=2,at=@At(value="INVOKE",target="Lnet/minecraft/world/effect/MobEffect;addAttributeModifiers("+ATMAP+"I)V"))
    private void aci$nativeExactAttributes(MobEffect type,AttributeMap map,int amp,Operation<Void> stock,@Local(argsOnly=true) MobEffectInstance e){
        ScopedAscensionDisintegration.addAttributes((LivingEntity)(Object)this,e,type,map,amp,()->stock.call(type,map,amp));
    }
    @WrapOperation(method="addAdditionalSaveData",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/nbt/ListTag;add(Ljava/lang/Object;)Z"))
    private boolean aci$privateParalysisNotSaved(ListTag tags,Object encoded,Operation<Boolean> stock,@Local MobEffectInstance e){
        return !ScopedAscensionDisintegration.omitSave((LivingEntity)(Object)this,e)&&stock.call(tags,encoded);
    }
 }
 @Mixin(value=MobEffect.class,remap=false)
 abstract static class Templates {
    @WrapOperation(method="addAttributeModifiers",require=1,at=@At(value="INVOKE",target=
        "Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
    private boolean aci$neverReplaceForeign(AttributeInstance a,ResourceLocation id,Operation<Boolean> stock,@Local(argsOnly=true) AttributeMap m){
        return ScopedAscensionDisintegration.removeTemplate((MobEffect)(Object)this,m,a,id,()->stock.call(a,id));
    }
    @WrapOperation(method="addAttributeModifiers",require=1,at=@At(value="INVOKE",target=
        "Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addPermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
    private void aci$nativeTransientOnly(AttributeInstance a,AttributeModifier v,Operation<Void> stock,@Local(argsOnly=true) AttributeMap m){
        ScopedAscensionDisintegration.addTemplate((MobEffect)(Object)this,m,a,v,()->stock.call(a,v));
    }
 }
 @Mixin(value=MobEffectInstance.class,remap=false)
 interface Hidden extends ScopedAscensionDisintegration.EffectState {
    @Override @Accessor("hiddenEffect") MobEffectInstance aci$disintegrationHidden();
 }


 @Mixin(value=net.neoforged.neoforge.common.CommonHooks.class,remap=false)
 abstract static class Incoming {
    @WrapOperation(method="onEntityIncomingDamage",require=1,at=@At(value="INVOKE",target=
        "Lnet/neoforged/neoforge/event/entity/living/LivingIncomingDamageEvent;isCanceled()Z"))
    private static boolean aci$preserveNativeCancellationAndOurStickyVeto(
            net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e,Operation<Boolean> stock,
            LivingEntity t,net.neoforged.neoforge.common.damagesource.DamageContainer d){
        return stock.call(e)||e.getEntity()==t&&!ScopedAscensionDisintegration.latePhysicalAllowed(t,d.getSource());
    }
 }


 @Pseudo @Mixin(targets="io.github.manasmods.tensura.handler.DamagingHandler",remap=false)
 abstract static class OgreConversion {
    @Inject(method="lambda$init$8",require=1,cancellable=true,at=@At(value="INVOKE",target=D+"tensura$setPhysicalConverted()"+D))
    private static void aci$declineOriginalDeepBeforeConvert(LivingEntity t,Entity a,float raw,Changeable<?> resist,Changeable<?> amount,
            Changeable<?> source,CallbackInfoReturnable<dev.architectury.event.EventResult> cb){
        if(ScopedAscensionDisintegration.protectedSpirit(t,a)||ScopedAzraelRetribution.protectedSpirit(t,a)||ScopedSarielFortitudeDrain.protectedSpirit(t,a)||ScopedAstarothPhantasmal.protectedSpirit(t,a)||ScopedZombieBreath.protectedSpirit(t,a))cb.setReturnValue(dev.architectury.event.EventResult.interruptFalse());
    }
 }
 @Mixin(value=io.github.manasmods.tensura.ability.skill.resist.ResistSkill.class,remap=false)
 interface ResistRead extends ScopedAscensionDisintegration.ResistRead {
    @Override @Accessor("cachedDamageRequirement") double aci$disintegrationResistanceThreshold();
 }


 @Mixin(value=TensuraDamageHelper.class,remap=false)
 abstract static class Spirit {
    private static final String DEEP="directSpiritualHurt("+L+E+D+"FF)Z";
    @WrapMethod(method=DEEP)
    private static boolean aci$oneNativeSpiritDispatch(LivingEntity t,Entity a,DamageSource raw,float amount,float roll,Operation<Boolean> stock){
        return ScopedZombieBreath.spiritBody(t,a,raw,amount,roll,
            ()->ScopedAstarothPhantasmal.spiritBody(t,a,raw,amount,roll,
                ()->ScopedSarielFortitudeDrain.spiritBody(t,a,raw,amount,roll,
                    ()->ScopedAzraelRetribution.spiritBody(t,a,raw,amount,roll,
                        ()->ScopedAscensionDisintegration.spiritBody(t,a,raw,amount,roll,()->stock.call(t,a,raw,amount,roll))))));
    }
    @WrapOperation(method=DEEP,require=1,at=@At(value="INVOKE",target=
        "Lio/github/manasmods/tensura/damage/TensuraDamageTypes;getEntityDamageSource(Lnet/minecraft/world/level/Level;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/world/damagesource/DamageSource;"))
    private static DamageSource aci$recordNativeAzraelSoulScatter(net.minecraft.world.level.Level w,
            net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> kind,Entity a,Operation<DamageSource> stock){
        return ScopedZombieBreath.spiritSource(w,kind,a,
            ()->ScopedSarielFortitudeDrain.captureSpiritSource(w,kind,a,
                ()->ScopedAzraelRetribution.captureSpiritSource(w,kind,a,()->stock.call(w,kind,a))));
    }
    @WrapOperation(method=DEEP,require=1,at=@At(value="INVOKE",target=
        "Lio/github/manasmods/tensura/storage/ep/IExistence;setSpiritualHealth(D)V"))
    private static void aci$observedActualSHPCommit(IExistence e,double after,Operation<Void> stock,
            @Local(index=8) DamageSource source,@Local(index=11) Changeable<?> finalSource,@Local(index=10) Changeable<?> finalAmount){
        ScopedZombieBreath.spiritWrite(e,after,source,finalSource,finalAmount,
            ()->ScopedAstarothPhantasmal.spiritWrite(e,after,source,finalSource,finalAmount,
                ()->ScopedSarielFortitudeDrain.spiritWrite(e,after,source,finalSource,finalAmount,
                    ()->ScopedAzraelRetribution.spiritWrite(e,after,source,finalSource,finalAmount,
                        ()->ScopedAscensionDisintegration.spiritWrite(e,after,source,finalSource,finalAmount,()->stock.call(e,after))))));
    }

    @WrapOperation(method=DEEP,require=1,at=@At(value="INVOKE",target=
        "Lio/github/manasmods/tensura/ability/skill/resist/ResistSkill;addLearnPoint(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;"+
        L+"ID)Z"))
    private static boolean aci$declineBeforeNativeLearning(io.github.manasmods.tensura.ability.skill.resist.ResistSkill skill,
            io.github.manasmods.manascore.skill.api.ManasSkillInstance learned,LivingEntity victim,int mode,double amount,Operation<Boolean> stock,
            @Local(argsOnly=true) Entity attacker){
        ScopedZombieBreath.noLearning(victim,attacker);
        ScopedAstarothPhantasmal.noLearning(victim,attacker);
        ScopedSarielFortitudeDrain.noLearning(victim,attacker);
        ScopedAzraelRetribution.noLearning(victim,attacker);
        ScopedAscensionDisintegration.beforeSpiritLearning(victim,attacker);
        return stock.call(skill,learned,victim,mode,amount);
    }


    @WrapOperation(method=DEEP,require=1,at=@At(value="INVOKE",target=
        "Lnet/minecraft/world/damagesource/CombatTracker;recordDamage("+D+"F)V"))
    private static void aci$boundedNonlethal(CombatTracker t,DamageSource source,float damage,Operation<Void> stock){
        ScopedZombieBreath.noLethal();
        ScopedAstarothPhantasmal.noLethal();
        ScopedSarielFortitudeDrain.noLethal();
        ScopedAzraelRetribution.noLethal();
        ScopedAscensionDisintegration.noLethal();stock.call(t,source,damage);
    }
 }
 private ScopedDisintegrationCoreMixins(){}
}

