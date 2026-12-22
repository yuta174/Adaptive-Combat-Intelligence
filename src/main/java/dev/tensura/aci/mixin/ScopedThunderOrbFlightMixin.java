package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedThunderOrb;
import io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=TensuraFlyingProjectile.class,remap=false)
abstract class ScopedThunderOrbFlightMixin {
    @WrapOperation(method="tickHandler",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
    private BlockHitResult aci$expireBeforeNativeBlockImpact(Level w,ClipContext c,Operation<BlockHitResult> stock){
        return ScopedThunderOrb.block((TensuraFlyingProjectile)(Object)this,stock.call(w,c));
    }
}
