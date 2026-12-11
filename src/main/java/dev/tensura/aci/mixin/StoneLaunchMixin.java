package dev.tensura.aci.mixin;

import dev.tensura.aci.ProjectileSpells;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Retain the original opponent during the native delay, without changing the mob's AI target. */
@Mixin(targets = "io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile", remap = false)
abstract class StoneLaunchMixin {
    @Inject(method = "tickHandler", at = @At("HEAD"), cancellable = true)
    private void aci$cancelInvalidSingleLanceTick(CallbackInfo ci) {
        var projectile=(io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile)(Object)this;
        if (projectile.getDelayTick()>0 && ProjectileSpells.hasSingleLanceLock(projectile)
            && !ProjectileSpells.safeSingleLanceLaunch(projectile)) {
            projectile.discard();
            ci.cancel();
        }
    }

    @Inject(method = "updateShootVector", at = @At("HEAD"), cancellable = true)
    private void aci$stopInvalidLaunchAim(CallbackInfo ci) {
        var projectile = (Entity) (Object) this;
        if (!ProjectileSpells.hasSingleLanceLock(projectile) && ProjectileSpells.hasDelayedLaunchLock(projectile) && ProjectileSpells.delayedLaunchTarget(projectile) == null) {
            projectile.discard();
            ci.cancel();
        }
    }

    @Redirect(method = "updateShootVector",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;getTarget()Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$keepLaunchTarget(Mob caster) {
        var projectile = (Entity) (Object) this;
        return ProjectileSpells.hasDelayedLaunchLock(projectile) ? ProjectileSpells.delayedLaunchTarget(projectile) : caster.getTarget();
    }
}
