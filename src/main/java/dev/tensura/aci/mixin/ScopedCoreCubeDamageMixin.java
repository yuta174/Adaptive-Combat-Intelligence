package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCoreCube;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=TensuraProjectile.class,remap=false)
abstract class ScopedCoreCubeDamageMixin {
    @WrapOperation(method="dealDamage(Lnet/minecraft/world/entity/Entity;FF)Z",
      at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$scope(Entity victim,DamageSource s,float amount,Operation<Boolean> stock){
        return ScopedCoreCube.damage((Entity)(Object)this,victim,s,amount,()->stock.call(victim,s,amount));
    }
    @WrapOperation(method="dealDamage(Lnet/minecraft/world/entity/Entity;FF)Z",
      at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;hurtDouble(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$neverSplit(Entity victim,DamageSource one,float f,DamageSource two,float g,Operation<Boolean> stock){
        return !ScopedCoreCube.marked((Entity)(Object)this)&&stock.call(victim,one,f,two,g);
    }
}
