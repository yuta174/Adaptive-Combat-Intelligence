package dev.tensura.aci.mixin;
import dev.tensura.aci.ProjectileSpells;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(targets="io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile",remap=false)
public abstract class FlyingProjectileMixin {
    @Inject(method="canHitEntity",at=@At("HEAD"),cancellable=true,remap=false)
    private void aci$guardCollision(Entity target,CallbackInfoReturnable<Boolean> cir){if(!ProjectileSpells.allow((Entity)(Object)this,target))cir.setReturnValue(false);}
}
