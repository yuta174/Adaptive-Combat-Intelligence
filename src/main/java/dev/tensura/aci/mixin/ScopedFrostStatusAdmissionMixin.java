package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedFrostBlizzard;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(value=LivingEntity.class,remap=false)
abstract class ScopedFrostStatusAdmissionMixin {
    private static final String ACI_ADD = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z";
    private static final String GET = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;";
    private static final String PUT = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;";
    private static final String POST = "Lnet/neoforged/bus/api/IEventBus;post(Lnet/neoforged/bus/api/Event;)Lnet/neoforged/bus/api/Event;";

    @Inject(method=ACI_ADD,at=@At("HEAD"),cancellable=true,require=1)
    private void aci$guardStatusReplay(MobEffectInstance e,Entity owner,CallbackInfoReturnable<Boolean> cb){
        if(!ScopedFrostBlizzard.admitStatus((LivingEntity)(Object)this,e,owner))cb.setReturnValue(false);
    }
    @WrapOperation(method=ACI_ADD,require=1,at=@At(value="INVOKE",target=GET))
    private Object aci$readAfterApplicability(Map<?,?> map,Object key,Operation<Object> stock,
        @Local(argsOnly=true) MobEffectInstance incoming,@Share("frostAdmission") LocalRef<ScopedFrostBlizzard.StatusAdmission> plan){
        Object observed=stock.call(map,key);
        plan.set(ScopedFrostBlizzard.observedStatus((LivingEntity)(Object)this,incoming,observed));
        return observed; // Added still receives the actual previous instance.
    }
    @Inject(method=ACI_ADD,require=1,at=@At(value="INVOKE",target=POST,shift=At.Shift.AFTER))
    private void aci$routeForeignAfterAdded(MobEffectInstance e,Entity owner,CallbackInfoReturnable<Boolean> cb,
        @Local(ordinal=1) LocalRef<MobEffectInstance> previous,@Share("frostAdmission") LocalRef<ScopedFrostBlizzard.StatusAdmission> plan){
        if(plan.get()!=null&&plan.get().retireOwned())previous.set(null);
    }
    @Inject(method=ACI_ADD,require=1,at=@At(value="INVOKE",target=PUT),cancellable=true)
    private void aci$guardStatusPut(MobEffectInstance e,Entity owner,CallbackInfoReturnable<Boolean> cb,
        @Share("frostAdmission") LocalRef<ScopedFrostBlizzard.StatusAdmission> plan){
        if(!ScopedFrostBlizzard.commitStatus((LivingEntity)(Object)this,e,plan.get(),true))cb.setReturnValue(false);
    }
    @Inject(method=ACI_ADD,require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/effect/MobEffectInstance;update(Lnet/minecraft/world/effect/MobEffectInstance;)Z"),cancellable=true)
    private void aci$guardStatusUpdate(MobEffectInstance e,Entity owner,CallbackInfoReturnable<Boolean> cb,
        @Share("frostAdmission") LocalRef<ScopedFrostBlizzard.StatusAdmission> plan){
        if(!ScopedFrostBlizzard.commitStatus((LivingEntity)(Object)this,e,plan.get(),false))cb.setReturnValue(false);
    }
    @Inject(method="forceAddEffect",require=1,at=@At(value="INVOKE",target=PUT),cancellable=true)
    private void aci$guardForcedStatusPut(MobEffectInstance e,Entity owner,CallbackInfo cb){
        if(!ScopedFrostBlizzard.forceStatus((LivingEntity)(Object)this,e))cb.cancel();
    }
    @WrapOperation(method="removeEffect",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;removeEffectNoUpdate(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/effect/MobEffectInstance;"))
    private MobEffectInstance aci$guardOwnedRemoval(LivingEntity t,Holder<MobEffect> kind,Operation<MobEffectInstance> stock){
        return ScopedFrostBlizzard.canRemoveCarrier(t,kind)&&dev.tensura.aci.ScopedMysticHarden.allowRemoval(t,kind)?stock.call(t,kind):null;
    }

    @WrapOperation(method={"onEffectRemoved","onEffectUpdated"},require=2,at=@At(value="INVOKE",target="Lnet/minecraft/world/effect/MobEffect;removeAttributeModifiers(Lnet/minecraft/world/entity/ai/attributes/AttributeMap;)V"))
    private void aci$nativeOwnedModifiers(MobEffect e,AttributeMap a,Operation<Void> stock,@Local(argsOnly=true) MobEffectInstance i){
        ScopedFrostBlizzard.removeChillModifiers(i,()->stock.call(e,a));
    }
    @WrapOperation(method="addAdditionalSaveData",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeMap;save()Lnet/minecraft/nbt/ListTag;"))
    private ListTag aci$transientChillModifiers(AttributeMap a,Operation<ListTag> stock){
        return ScopedFrostBlizzard.saveAttrs((LivingEntity)(Object)this,stock.call(a));
    }
    @WrapOperation(method="addAdditionalSaveData",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/nbt/ListTag;add(Ljava/lang/Object;)Z"))
    private boolean aci$transientChillEffect(ListTag list,Object data,Operation<Boolean> stock,@Local MobEffectInstance e){
        return ScopedFrostBlizzard.saveChill(e)&&stock.call(list,data);
    }
}
