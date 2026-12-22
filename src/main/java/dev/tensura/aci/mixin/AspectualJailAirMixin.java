package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedAspectualJails;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.magic.barrier.AirJailEntity;
import io.github.manasmods.tensura.storage.Alignment;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Preserve the actual native −5 air + ≤−20 reset + uncredited 1 damage sequence. */
@Mixin(value=AirJailEntity.class,remap=false)
abstract class AspectualJailAirMixin implements ScopedAspectualJails.AirHook {
    @WrapOperation(method="tick",at=@At(value="INVOKE",ordinal=0,
        target="Lnet/minecraft/world/entity/LivingEntity;setAirSupply(I)V"),require=1)
    private void aci$decrementNativeAir(LivingEntity t,int after,Operation<Void> stock,
            @Share("aci$jailAir") LocalRef<LivingEntity> decremented,
            @Share("aci$jailReset") LocalRef<LivingEntity> reset){
        Entity body=(Entity)(Object)this;
        if(!ScopedAspectualJails.marked(body)){stock.call(t,after);return;}
        decremented.set(null);reset.set(null);
        if(!ScopedAspectualJails.airTarget(body,t)||!Alignment.shouldConsumeAir(t)||after!=t.getAirSupply()-5)return;
        stock.call(t,after);
        if(t.getAirSupply()==after&&ScopedAspectualJails.airTarget(body,t))decremented.set(t);
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",ordinal=1,
        target="Lnet/minecraft/world/entity/LivingEntity;setAirSupply(I)V"),require=1)
    private void aci$nativeBreathThreshold(LivingEntity t,int after,Operation<Void> stock,
            @Share("aci$jailAir") LocalRef<LivingEntity> decremented,
            @Share("aci$jailReset") LocalRef<LivingEntity> reset){
        Entity body=(Entity)(Object)this;
        if(!ScopedAspectualJails.marked(body)){stock.call(t,after);return;}
        if(decremented.get()!=t||after!=0||t.getAirSupply()>-20||!ScopedAspectualJails.airTarget(body,t)
            ||!Alignment.shouldConsumeAir(t))return;
        stock.call(t,after);
        if(t.getAirSupply()==0&&ScopedAspectualJails.airTarget(body,t))reset.set(t);
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=1)
    private boolean aci$nativeSuffocation(LivingEntity t,DamageSource source,float damage,Operation<Boolean> stock,
            @Share("aci$jailReset") LocalRef<LivingEntity> reset){
        Entity body=(Entity)(Object)this;
        if(!ScopedAspectualJails.marked(body))return stock.call(t,source,damage);
        if(reset.get()!=t||t.getAirSupply()!=0||!ScopedAspectualJails.airTarget(body,t)||!Alignment.shouldConsumeAir(t)
            ||damage!=1f||!source.is(TensuraDamageTypes.SUFFOCATE)||source.getEntity()!=null||source.getDirectEntity()!=null)return false;
        reset.set(null);
        return stock.call(t,source,damage);
    }
}
