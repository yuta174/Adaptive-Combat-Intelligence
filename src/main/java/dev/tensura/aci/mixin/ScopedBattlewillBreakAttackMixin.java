package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedBreakLease;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=Mob.class,remap=false)
abstract class ScopedBattlewillBreakAttackMixin {
    @Inject(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;)Z",at=@At("HEAD"),cancellable=true)
    private void aci$beforeBreakHit(Entity victim,CallbackInfoReturnable<Boolean> result){
        if(!ScopedBreakLease.beforeHit((Mob)(Object)this,victim))result.setReturnValue(false);
    }
}
