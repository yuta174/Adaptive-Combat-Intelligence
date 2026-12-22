package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedArcaneHolyHit;
import io.github.manasmods.tensura.entity.template.TensuraTamableEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=TensuraTamableEntity.class,remap=false)
abstract class ScopedCoreHolyMeleeOwnerMixin {
    @WrapOperation(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;F)Z",require=1,
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$bindRealMelee(Entity target,DamageSource source,float amount,Operation<Boolean> stock){
        return ScopedArcaneHolyHit.melee((Mob)(Object)this,target,source,amount,()->stock.call(target,source,amount));
    }
}
