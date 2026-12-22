package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedNativeFrost;
import dev.tensura.aci.ScopedMysticDefenses;
import io.github.manasmods.tensura.effect.FrostEffect;
import io.github.manasmods.tensura.effect.WebbedEffect;
import io.github.manasmods.tensura.storage.effect.IEffect;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

public final class ScopedNativeFrostMixins {
    @Mixin(value=LivingEntity.class,remap=false)
    static abstract class Admission {
        private static final String ADD="addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z";
        private static final String PUT="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;";
        private static final String POST="Lnet/neoforged/bus/api/IEventBus;post(Lnet/neoforged/bus/api/Event;)Lnet/neoforged/bus/api/Event;";
        @Inject(method=ADD,at=@At("HEAD"),cancellable=true,require=1)
        private void aci$frostAdmission(MobEffectInstance e,Entity owner,CallbackInfoReturnable<Boolean> cb){
            if(!ScopedNativeFrost.admit((LivingEntity)(Object)this,e,owner))cb.setReturnValue(false);
        }
        @WrapOperation(method=ADD,require=1,at=@At(value="INVOKE",target="Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
        private Object aci$frostRead(Map<?,?> map,Object k,Operation<Object> stock,@Local(argsOnly=true) MobEffectInstance e,
                @Share("nativeFrostAdmission") LocalRef<ScopedNativeFrost.Admission> plan){
            var previous=stock.call(map,k);plan.set(ScopedNativeFrost.read((LivingEntity)(Object)this,e,previous));return previous;
        }
        @Inject(method=ADD,require=1,at=@At(value="INVOKE",target=POST,shift=At.Shift.AFTER))
        private void aci$frostForeign(MobEffectInstance e,Entity owner,CallbackInfoReturnable<Boolean> cb,
                @Local(ordinal=1) LocalRef<MobEffectInstance> previous,@Share("nativeFrostAdmission") LocalRef<ScopedNativeFrost.Admission> plan){
            if(plan.get()!=null&&plan.get().retireOwned())previous.set(null);
        }
        @Inject(method=ADD,require=1,at=@At(value="INVOKE",target=PUT),cancellable=true)
        private void aci$frostPut(MobEffectInstance e,Entity owner,CallbackInfoReturnable<Boolean> cb,
                @Share("nativeFrostAdmission") LocalRef<ScopedNativeFrost.Admission> plan){
            if(!ScopedNativeFrost.commit((LivingEntity)(Object)this,e,plan.get(),true))cb.setReturnValue(false);
        }
        @Inject(method=ADD,require=1,cancellable=true,at=@At(value="INVOKE",target=
                "Lnet/minecraft/world/effect/MobEffectInstance;update(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
        private void aci$frostRefresh(MobEffectInstance e,Entity owner,CallbackInfoReturnable<Boolean> cb,
                @Share("nativeFrostAdmission") LocalRef<ScopedNativeFrost.Admission> plan){
            if(!ScopedNativeFrost.commit((LivingEntity)(Object)this,e,plan.get(),false))cb.setReturnValue(false);
        }
        @WrapOperation(method=ADD,require=1,at=@At(value="INVOKE",target=
                "Lnet/minecraft/world/effect/MobEffectInstance;onEffectStarted(Lnet/minecraft/world/entity/LivingEntity;)V"))
        private void aci$frostStockStart(MobEffectInstance e,LivingEntity t,Operation<Void> stock){
            ScopedNativeFrost.nativeStart(t,e,()->stock.call(e,t));
        }
        @Inject(method="forceAddEffect",require=1,at=@At(value="INVOKE",target=PUT),cancellable=true)
        private void aci$frostForce(MobEffectInstance e,Entity owner,CallbackInfo cb){
            if(!ScopedNativeFrost.force((LivingEntity)(Object)this,e))cb.cancel();
        }
        @WrapOperation(method="removeEffect",require=1,at=@At(value="INVOKE",target=
                "Lnet/minecraft/world/entity/LivingEntity;removeEffectNoUpdate(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/effect/MobEffectInstance;"))
        private MobEffectInstance aci$frostExactRemove(LivingEntity t,Holder<MobEffect> k,Operation<MobEffectInstance> stock){
            return ScopedNativeFrost.allowRemove(t,k)?stock.call(t,k):null;
        }
        @WrapOperation(method={"onEffectAdded","onEffectUpdated"},require=2,at=@At(value="INVOKE",target=
                "Lnet/minecraft/world/effect/MobEffect;addAttributeModifiers(Lnet/minecraft/world/entity/ai/attributes/AttributeMap;I)V"))
        private void aci$frostOwnedAttr(MobEffect m,AttributeMap a,int amp,Operation<Void> stock,@Local(argsOnly=true) MobEffectInstance e){
            ScopedNativeFrost.attributes((LivingEntity)(Object)this,e,amp,()->stock.call(m,a,amp));
        }
        @WrapOperation(method={"onEffectRemoved","onEffectUpdated"},require=2,at=@At(value="INVOKE",target=
                "Lnet/minecraft/world/effect/MobEffect;removeAttributeModifiers(Lnet/minecraft/world/entity/ai/attributes/AttributeMap;)V"))
        private void aci$frostOwnedRetire(MobEffect m,AttributeMap a,Operation<Void> stock,@Local(argsOnly=true) MobEffectInstance e){
            ScopedNativeFrost.removeAttrs((LivingEntity)(Object)this,e,()->stock.call(m,a));
        }
        @WrapOperation(method="addAdditionalSaveData",require=1,at=@At(value="INVOKE",target=
                "Lnet/minecraft/world/entity/ai/attributes/AttributeMap;save()Lnet/minecraft/nbt/ListTag;"))
        private ListTag aci$frostOmitAttrs(AttributeMap a,Operation<ListTag> stock){
            var t=(LivingEntity)(Object)this;
            return ScopedMysticDefenses.saveArmor(t,ScopedNativeFrost.saveAttrs(t,stock.call(a)));
        }
        @WrapOperation(method="addAdditionalSaveData",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/nbt/ListTag;add(Ljava/lang/Object;)Z"))
        private boolean aci$frostOmitEffects(ListTag l,Object entry,Operation<Boolean> stock,@Local MobEffectInstance e){
            return ScopedNativeFrost.save((LivingEntity)(Object)this,e)&&stock.call(l,entry);
        }
    }
    @Mixin(value=MobEffect.class,remap=false)
    static abstract class Motor {
        @WrapOperation(method="addAttributeModifiers",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
        private boolean aci$preserveForeign(AttributeInstance a,ResourceLocation id,Operation<Boolean> stock){
            return ScopedNativeFrost.beforeAttr((MobEffect)(Object)this,a,id,()->stock.call(a,id));
        }
        @WrapOperation(method="addAttributeModifiers",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addPermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
        private void aci$recordStockMotor(AttributeInstance a,AttributeModifier m,Operation<Void> stock){
            ScopedNativeFrost.addAttr((MobEffect)(Object)this,a,m,()->stock.call(a,m));
        }
    }
    @Mixin(value=MobEffectInstance.class,remap=false)
    static abstract class Carrier {
        @WrapOperation(method="tick",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/effect/MobEffect;applyEffectTick(Lnet/minecraft/world/entity/LivingEntity;I)Z"))
        private boolean aci$frostCarrier(MobEffect m,LivingEntity t,int amp,Operation<Boolean> stock){
            return ScopedNativeFrost.nativeTick((MobEffectInstance)(Object)this,t,()->stock.call(m,t,amp));
        }
    }
    @Mixin(value=FrostEffect.class,remap=false)
    static abstract class FrostNative {
        @WrapOperation(method="onEffectStarted",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/storage/TensuraStorages;getEffectFrom(Lnet/minecraft/world/entity/LivingEntity;)Lio/github/manasmods/tensura/storage/effect/IEffect;"))
        private IEffect aci$frostLocalStart(LivingEntity target,Operation<IEffect> stock){
            return ScopedNativeFrost.startStore(target,()->stock.call(target));
        }
        @WrapOperation(method="applyEffectTick",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/effect/WebbedEffect;lockRotation(Lnet/minecraft/world/entity/LivingEntity;)V"))
        private void aci$frostNativeMotion(LivingEntity t,Operation<Void> stock){
            ScopedNativeFrost.nativeWebbed(t,()->stock.call(t));
        }
    }
    @Mixin(value=WebbedEffect.class,remap=false)
    static abstract class WebbedRead {
        @WrapOperation(method="lockRotation",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/storage/TensuraStorages;getEffectFrom(Lnet/minecraft/world/entity/LivingEntity;)Lio/github/manasmods/tensura/storage/effect/IEffect;"))
        private static IEffect aci$frostLocalRead(LivingEntity target,Operation<IEffect> stock){
            return ScopedNativeFrost.tickStore(target,()->stock.call(target));
        }
    }
    private ScopedNativeFrostMixins(){}
}
