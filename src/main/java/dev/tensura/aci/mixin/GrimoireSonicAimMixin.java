package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets={"com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$Resonance",
                        "com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$ShatterNote"},remap=false)
abstract class GrimoireSonicAimMixin {
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/misc/MiscSpellTargets;aimedEnemy(Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$onlyActualNativeTarget(LivingEntity a,double reach,Operation<LivingEntity> original){
        return GrimoireBursts.sonicAim(a,reach,()->original.call(a,reach));
    }
}
