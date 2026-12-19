package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNightmareHybridStatus;
import java.util.Collection;
import java.util.Map;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=LivingEntity.class,remap=false)
abstract class ScopedNightmareHybridStatusOwnerMixin implements ScopedNightmareHybridStatus.OwnerBridge {
    @Shadow protected abstract void onEffectRemoved(MobEffectInstance effect);
    @Override public void aci$nativeEffectRemoved(MobEffectInstance effect){onEffectRemoved(effect);}

    @WrapOperation(method="addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
        at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),require=1)
    private Object aci$scopeNewNativeInsertion(Map<?,?> map,Object key,Object value,Operation<Object> stock){
        return ScopedNightmareHybridStatus.beforeNativePut((LivingEntity)(Object)this,map,key,value,()->stock.call(map,key,value));
    }
    @WrapOperation(method="addAdditionalSaveData",
        at=@At(value="INVOKE",target="Ljava/util/Map;values()Ljava/util/Collection;"),require=1)
    private Collection<MobEffectInstance> aci$neverPersistOwnedDebuff(Map<?,?> input,Operation<Collection<MobEffectInstance>> stock){
        return ScopedNightmareHybridStatus.forSave((LivingEntity)(Object)this,stock.call(input));
    }
    @WrapMethod(method="tickEffects")
    private void aci$retireBeforeAndAfterNativeTicks(Operation<Void> stock){
        ScopedNightmareHybridStatus.tick((LivingEntity)(Object)this,()->stock.call());
    }
}
