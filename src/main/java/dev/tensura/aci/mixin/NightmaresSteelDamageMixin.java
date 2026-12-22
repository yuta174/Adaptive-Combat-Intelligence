package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.NightmaresQueuedFields;
import dev.tensura.aci.GrimoireBursts;
import dev.tensura.aci.ScopedChantedSteel;
import dev.tensura.aci.ScopedLumin;
import dev.tensura.aci.ScopedPaper;
import dev.tensura.aci.ScopedTime;
import dev.tensura.aci.ScopedPoisonSweeps;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.SplitMagicDamage",remap=false)
public abstract class NightmaresSteelDamageMixin {
    @WrapOperation(method="hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FFZ)Z",
        at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;hurtDouble(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$scope(Entity target,DamageSource second,float secondDamage,DamageSource first,float firstDamage,Operation<Boolean> call){
        return dev.tensura.aci.ScopedCrimsonThorns.split(target,first,second,()->dev.tensura.aci.ScopedBloodTechniques.split(target,first,second,()->GrimoireBursts.gravitySplit(target,first,second,()->ScopedPoisonSweeps.split(target,first,second,()->ScopedTime.split(target,first,second,()->ScopedPaper.split(target,first,second,()->ScopedLumin.split(target,first,second,()->ScopedChantedSteel.split(target,first,second,()->NightmaresQueuedFields.split(target,first,second,()->call.call(target,second,secondDamage,first,firstDamage))))))))));
    }
}
