package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedPoisonSweeps;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.SplitMagicDamage",remap=false)
public abstract class ScopedPoisonFangSplitMixin {
    // Striker.pulse uses the Magic-first overload, not the DamageSource-first
    // overload already observed by NightmaresSteelDamageMixin.
    @WrapOperation(
      method="hurt(Lio/github/manasmods/tensura/ability/magic/Magic;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;ILnet/minecraft/world/entity/Entity;Lnet/minecraft/resources/ResourceKey;FF)Z",
      at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;hurtDouble(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$scopedStormSplit(Entity target,DamageSource first,float firstDamage,DamageSource second,
                                               float secondDamage,Operation<Boolean> call){
        return ScopedPoisonSweeps.split(target,first,second,()->call.call(target,first,firstDamage,second,secondDamage));
    }
}
