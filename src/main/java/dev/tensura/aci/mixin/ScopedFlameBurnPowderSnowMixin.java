package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedFlameBurn;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.PowderSnowBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=PowderSnowBlock.class,remap=false)
abstract class ScopedFlameBurnPowderSnowMixin {
    @WrapOperation(method="entityInside",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/Entity;isOnFire()Z"),require=1)
    private boolean aci$noOwnedBurnMelting(Entity target,Operation<Boolean> stock) {
        return ScopedFlameBurn.snowFire(target,()->stock.call(target));
    }
}
