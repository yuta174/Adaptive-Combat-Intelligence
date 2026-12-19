package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ReflectorEchoRoutes;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The pinned native Echo has one unsplit typed hit. Check its real final recipient, not only broad-phase selection. */
@Mixin(value=TensuraProjectile.class,remap=false)
abstract class ScopedReflectorEchoDamageMixin {
    @WrapOperation(method="dealDamage(Lnet/minecraft/world/entity/Entity;FF)Z",require=1,at=@At(value="INVOKE",
      target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$ownedEchoDamage(Entity target,DamageSource source,float amount,Operation<Boolean> stock){
        return ReflectorEchoRoutes.damageWrite(target,source)&&stock.call(target,source,amount);
    }
}
