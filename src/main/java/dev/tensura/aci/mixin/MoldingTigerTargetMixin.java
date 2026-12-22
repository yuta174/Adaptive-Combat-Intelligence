package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedLegacyIceDragon;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
abstract class MoldingTigerTargetMixin {
    @Inject(method="setTarget",at=@At("HEAD"),cancellable=true)
    private void aci$retainNativeOriginal(LivingEntity target,CallbackInfo ci){
        if(!ScopedLegacyIceDragon.targetBody((Mob)(Object)this,target))ci.cancel();
    }
}
