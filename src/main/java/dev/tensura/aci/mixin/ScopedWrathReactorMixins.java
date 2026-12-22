package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedWrathReactor;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.unique.WrathSkill;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.*;

public interface ScopedWrathReactorMixins {
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.ability.skill.unique.WrathSkill",remap=false)
    abstract class Input {
        @WrapMethod(method="onHeld")
        private boolean aci$wrathHold(ManasSkillInstance i,LivingEntity a,int n,int m,Operation<Boolean> stock){
            return ScopedWrathReactor.nativeHold(i,a,n,m,()->stock.call(i,a,n,m));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/ability/skill/unique/WrathSkill;activateBreederReactor(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;)V"))
        private void aci$wrathPulse(WrathSkill skill,ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedWrathReactor.nativePulse(a,i,()->stock.call(skill,i,a));
        }
        @WrapOperation(method="activateBreederReactor",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/storage/ep/IExistence;setMagicule(D)V"))
        private void aci$stockGain(IExistence e,double value,Operation<Void> stock){
            ScopedWrathReactor.gain(e,value,()->stock.call(e,value));
        }
        @WrapOperation(method="activateBreederReactor",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/util/RandomSource;nextFloat()F"))
        private float aci$nativeRoll(RandomSource rng,Operation<Float> stock){
            float roll=stock.call(rng);ScopedWrathReactor.rollObserved();return roll;
        }
        @WrapOperation(method="activateBreederReactor",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
        private boolean aci$stockFirstProc(LivingEntity a,MobEffectInstance e,Entity source,ManasSkill skill,int mode,Operation<Boolean> stock){
            return ScopedWrathReactor.initial(a,e,source,skill,mode,()->stock.call(a,e,source,skill,mode));
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.effect.RampageEffect",remap=false)
    abstract class Effect {
        @WrapMethod(method="onEffectStarted")
        private void aci$originalRampageModifiers(LivingEntity a,int amp,Operation<Void> stock){
            ScopedWrathReactor.startModifiers(a,amp,()->stock.call(a,amp));
        }
        @WrapMethod(method="applyEffectTick")
        private boolean aci$scopeNativeRisk(LivingEntity a,int amp,Operation<Boolean> stock){
            return ScopedWrathReactor.naturalEffectTick(a,amp,()->stock.call(a,amp));
        }
        @WrapMethod(method="targetFilter")
        private boolean aci$nativeAggroFilter(Mob a,LivingEntity t,int amp,Operation<Boolean> stock){
            return ScopedWrathReactor.nativeTarget(a,t,amp,()->stock.call(a,t,amp));
        }
        @WrapOperation(method="onDamagingEntity",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;IIZZZLjava/util/UUID;Lio/github/manasmods/tensura/storage/ability/AbilitySlot;)Z"))
        private boolean aci$nativeRampageContact(LivingEntity a,Holder<MobEffect> kind,int n,int amp,boolean ambient,boolean visible,boolean icon,
            UUID owner,AbilitySlot src,Operation<Boolean> stock,@Local(argsOnly=true,ordinal=1) LivingEntity other,@Local(argsOnly=true) DamageSource d){
            return ScopedWrathReactor.renew(a,other,d,false,kind,n,amp,ambient,visible,icon,owner,src,
                ()->stock.call(a,kind,n,amp,ambient,visible,icon,owner,src));
        }
        @WrapOperation(method="onPostBeingDamaged",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;IIZZZLjava/util/UUID;Lio/github/manasmods/tensura/storage/ability/AbilitySlot;)Z"))
        private boolean aci$nativeRampageTaken(LivingEntity a,Holder<MobEffect> kind,int n,int amp,boolean ambient,boolean visible,boolean icon,
            UUID owner,AbilitySlot src,Operation<Boolean> stock,@Local(argsOnly=true) DamageSource d){
            return ScopedWrathReactor.renew(a,d.getEntity() instanceof LivingEntity other?other:null,d,true,kind,n,amp,ambient,visible,icon,owner,src,
                ()->stock.call(a,kind,n,amp,ambient,visible,icon,owner,src));
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.effect.template.TensuraMobEffect",remap=false)
    abstract class NativeRefresh {
        @WrapOperation(method="addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Ljava/util/UUID;Lio/github/manasmods/tensura/storage/ability/AbilitySlot;)Z",
            require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
        private static boolean aci$stampActualRefresh(LivingEntity a,MobEffectInstance e,Entity source,Operation<Boolean> stock){
            return ScopedWrathReactor.captureRefresh(a,e,()->stock.call(a,e,source));
        }
    }
    @Mixin(value=MobEffect.class,remap=false)
    abstract class NativeAttributes {
        @WrapOperation(method="addAttributeModifiers",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
        private boolean aci$rampagePreserveForeign(AttributeInstance a,ResourceLocation id,Operation<Boolean> stock,@Local(argsOnly=true) AttributeMap map){
            return ScopedWrathReactor.prepModifier((MobEffect)(Object)this,map,a,id,()->stock.call(a,id));
        }
        @WrapOperation(method="addAttributeModifiers",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addPermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
        private void aci$rampageNativeTransient(AttributeInstance a,AttributeModifier m,Operation<Void> stock,@Local(argsOnly=true) AttributeMap map){
            ScopedWrathReactor.addModifier((MobEffect)(Object)this,map,a,m,()->stock.call(a,m));
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.template.TensuraTamableEntity",remap=false)
    abstract class NativeMelee {
        @Inject(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;F)Z",at=@At("HEAD"),require=1)
        private void aci$beforeWrathAttackMath(Entity t,float factor,CallbackInfoReturnable<Boolean> cb){
            ScopedWrathReactor.lateMelee((Mob)(Object)this,t);
        }
    }
    @Mixin(value=LivingEntity.class,remap=false)
    abstract class Status {
        private static final String ADD="addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z";

        @Inject(method="hurt",at=@At("HEAD"),require=1)
        private void aci$beforeWrathDefenseMath(DamageSource d,float amount,CallbackInfoReturnable<Boolean> cb){
            ScopedWrathReactor.lateHurt((LivingEntity)(Object)this,d);
        }
        @Inject(method="getDamageAfterArmorAbsorb",at=@At("HEAD"),require=1)
        private void aci$beforeWrathArmor(DamageSource d,float amount,CallbackInfoReturnable<Float> cb){
            ScopedWrathReactor.lateHurt((LivingEntity)(Object)this,d);
        }
        @Inject(method="travel",at=@At("HEAD"),require=1)
        private void aci$beforeWrathTravel(Vec3 input,CallbackInfo cb){
            ScopedWrathReactor.lateTravel((LivingEntity)(Object)this);
        }
        @Inject(method=ADD,at=@At("HEAD"),cancellable=true,require=1)
        private void aci$wrathHead(MobEffectInstance e,Entity source,CallbackInfoReturnable<Boolean> cb){
            if(!ScopedWrathReactor.head((LivingEntity)(Object)this,e,source))cb.setReturnValue(false);
        }
        @WrapOperation(method=ADD,require=1,at=@At(value="INVOKE",target="Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
        private Object aci$wrathAfterApplicability(Map<?,?> map,Object key,Operation<Object> stock,
            @Local(argsOnly=true) MobEffectInstance e,@Share("wrathAdmission") LocalRef<ScopedWrathReactor.Admission> p){
            Object prev=stock.call(map,key);p.set(ScopedWrathReactor.previous((LivingEntity)(Object)this,e,prev));return prev;
        }
        @Inject(method=ADD,require=1,at=@At(value="INVOKE",target="Lnet/neoforged/bus/api/IEventBus;post(Lnet/neoforged/bus/api/Event;)Lnet/neoforged/bus/api/Event;",shift=At.Shift.AFTER))
        private void aci$wrathResolveForeign(MobEffectInstance e,Entity source,CallbackInfoReturnable<Boolean> cb,
            @Local(ordinal=1) LocalRef<MobEffectInstance> old,@Share("wrathAdmission") LocalRef<ScopedWrathReactor.Admission> p){
            if(p.get()!=null&&p.get().replace())old.set(null);
        }
        @Inject(method=ADD,require=1,at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),cancellable=true)
        private void aci$wrathInsert(MobEffectInstance e,Entity source,CallbackInfoReturnable<Boolean> cb,
            @Share("wrathAdmission") LocalRef<ScopedWrathReactor.Admission> p){
            if(!ScopedWrathReactor.commit((LivingEntity)(Object)this,e,p.get(),true))cb.setReturnValue(false);
        }
        @Inject(method=ADD,require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/effect/MobEffectInstance;update(Lnet/minecraft/world/effect/MobEffectInstance;)Z"),cancellable=true)
        private void aci$wrathUpdate(MobEffectInstance e,Entity source,CallbackInfoReturnable<Boolean> cb,
            @Share("wrathAdmission") LocalRef<ScopedWrathReactor.Admission> p){
            if(!ScopedWrathReactor.commit((LivingEntity)(Object)this,e,p.get(),false))cb.setReturnValue(false);
        }
        @Inject(method="forceAddEffect",require=1,at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),cancellable=true)
        private void aci$wrathForce(MobEffectInstance e,Entity source,CallbackInfo cb){
            if(!ScopedWrathReactor.forced((LivingEntity)(Object)this,e))cb.cancel();
        }
        @WrapOperation(method="removeEffect",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/LivingEntity;removeEffectNoUpdate(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/effect/MobEffectInstance;"))
        private MobEffectInstance aci$onlyWrathCarrier(LivingEntity a,Holder<MobEffect> k,Operation<MobEffectInstance> stock){
            return ScopedWrathReactor.removeStatus(a,k)?stock.call(a,k):null;
        }
        @WrapOperation(method="onEffectRemoved",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/effect/MobEffect;removeAttributeModifiers(Lnet/minecraft/world/entity/ai/attributes/AttributeMap;)V"))
        private void aci$wrathExpire(MobEffect effect,AttributeMap map,Operation<Void> stock,@Local(argsOnly=true) MobEffectInstance e){
            ScopedWrathReactor.removeModifiers((LivingEntity)(Object)this,e,()->stock.call(effect,map),true);
        }
        @WrapOperation(method="onEffectUpdated",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/effect/MobEffect;removeAttributeModifiers(Lnet/minecraft/world/entity/ai/attributes/AttributeMap;)V"))
        private void aci$wrathRebuild(MobEffect effect,AttributeMap map,Operation<Void> stock,@Local(argsOnly=true) MobEffectInstance e){
            ScopedWrathReactor.removeModifiers((LivingEntity)(Object)this,e,()->stock.call(effect,map),false);
        }
        @WrapOperation(method="addAdditionalSaveData",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/nbt/ListTag;add(Ljava/lang/Object;)Z"))
        private boolean aci$noWrathLeaseSave(ListTag list,Object data,Operation<Boolean> stock,@Local MobEffectInstance e){
            return ScopedWrathReactor.saveStatus((LivingEntity)(Object)this,e)&&stock.call(list,data);
        }
    }
}
