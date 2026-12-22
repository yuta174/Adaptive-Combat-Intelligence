package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedFlameBurn;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=Entity.class,remap=false)
abstract class ScopedFlameBurnCounterMixin implements ScopedFlameBurn.CounterHook {
    @Inject(method="setRemainingFireTicks",at=@At("HEAD"),require=1)
    private void aci$watchFireOverwrite(int value,CallbackInfo ci) {
        ScopedFlameBurn.observeSetter((Entity)(Object)this,value);
    }

    @Inject(method="load",at=@At("HEAD"),require=1)
    private void aci$loadedFireIsForeign(CompoundTag tag,CallbackInfo ci){ScopedFlameBurn.externalLoad((Entity)(Object)this);}
    @Inject(method="baseTick",at=@At("HEAD"),require=1)
    private void aci$validateBeforeNativeBurn(CallbackInfo ci) {
        ScopedFlameBurn.beforeEntityTick((Entity)(Object)this);
    }

    // The other call site subtracts four for entities with fireImmune(), never this exact Zombie.
    @WrapOperation(method="baseTick",at=@At(value="INVOKE",ordinal=1,
        target="Lnet/minecraft/world/entity/Entity;setRemainingFireTicks(I)V"),require=1)
    private void aci$vanillaOneTickDecay(Entity target,int after,Operation<Void> stock) {
        ScopedFlameBurn.nativeDecay(target,after,()->stock.call(target,after));
    }

    @WrapOperation(method="baseTick",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=1)
    private boolean aci$vanillaOnFireDamage(Entity target,DamageSource source,float damage,Operation<Boolean> stock) {
        return ScopedFlameBurn.periodic(target,source,damage,()->stock.call(target,source,damage));
    }

    @Inject(method="saveWithoutId",at=@At("RETURN"),require=1)
    private void aci$stripOnlyOwnedCountdown(CompoundTag input,CallbackInfoReturnable<CompoundTag> cir) {
        ScopedFlameBurn.stripSave((Entity)(Object)this,cir.getReturnValue());
    }
}
