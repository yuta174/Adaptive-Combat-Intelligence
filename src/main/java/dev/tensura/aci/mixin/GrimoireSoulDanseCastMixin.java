package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$DanseMacabre",remap=false)
abstract class GrimoireSoulDanseCastMixin {
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/grimoire/Grimoire;spendSouls(Lnet/minecraft/world/entity/LivingEntity;)D"))
    private double aci$neverSpendForeignSoulCounter(LivingEntity a,Operation<Double> original){
        return GrimoireBursts.unspentDanse(a,()->original.call(a));
    }
}
