package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNightmareHybridStatus;
import java.util.Collections;
import java.util.IdentityHashMap;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

/** Native details copy preserves genuine foreign metadata through vanilla and the pinned Tensura injection. */
@Mixin(value=MobEffectInstance.class,remap=false)
abstract class ScopedNightmareHybridStatusInstanceMixin implements ScopedNightmareHybridStatus.EffectBridge {
    @Shadow private MobEffectInstance hiddenEffect;
    @Shadow abstract void setDetailsFrom(MobEffectInstance source);
    @Shadow public abstract void copyBlendState(MobEffectInstance source);
    @Override public MobEffectInstance aci$foreignHidden(){
        return hiddenEffect;
    }
    @Override public boolean aci$nativePromoteForeign(MobEffectInstance foreign){
        if(!(foreign instanceof ScopedNightmareHybridStatus.EffectBridge))return false;
        var current=(MobEffectInstance)(Object)this;
        var first=((ScopedNightmareHybridStatus.EffectBridge)foreign).aci$foreignHidden();
        var seen=Collections.newSetFromMap(new IdentityHashMap<MobEffectInstance,Boolean>());
        for(var node=first;node!=null;node=((ScopedNightmareHybridStatus.EffectBridge)node).aci$foreignHidden())
            if(node==current||ScopedNightmareHybridStatus.ownsCarrier(node)||!seen.add(node)||seen.size()>128)return false;
        setDetailsFrom(foreign);hiddenEffect=first;copyBlendState(foreign);return true;
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/effect/MobEffect;applyEffectTick(Lnet/minecraft/world/entity/LivingEntity;I)Z"),require=1)
    private boolean aci$continueOnlyValid(MobEffect effect,LivingEntity t,int amp,Operation<Boolean> prior){
        var marker=ScopedNightmareHybridStatus.capture(t,(MobEffectInstance)(Object)this);
        return !ScopedNightmareHybridStatus.mayTick(marker,t)
            ||dev.tensura.aci.ScopedChangingStar.nativeStatusTick(t,(MobEffectInstance)(Object)this,amp,()->prior.call(effect,t,amp));
    }
}
