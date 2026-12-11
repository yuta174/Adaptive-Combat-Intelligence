package dev.tensura.aci.mixin;

import dev.tensura.aci.ProjectileSpells;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "io.github.manasmods.tensura.entity.projectile.magic.WaterBallProjectile", remap = false)
public abstract class WaterBallProjectileMixin {
    // WaterBall's block callback would otherwise extinguish nearby entities independently of hitEntity.
    @Redirect(method = "onHitBlock", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;clearFire()V"))
    private void aci$guardBlockSplash(LivingEntity nearby) {
        if (!ProjectileSpells.marked((Entity) (Object) this)) nearby.clearFire();
    }
}
